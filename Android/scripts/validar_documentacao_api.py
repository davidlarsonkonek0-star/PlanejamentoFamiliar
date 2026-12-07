"""Auditoria estática do pacote da API; não executa código do ZIP nem chama endpoints.

Uso: python scripts/validar_documentacao_api.py --pacote caminho.zip --saida resultado.json
Dependências: scripts/requirements-revisao-api.txt. As sondagens registram limitações
do contrato original; sua reprodução não significa aprovação para produção.
"""
from __future__ import annotations

import argparse
from copy import deepcopy
from decimal import Decimal, ROUND_HALF_UP
import hashlib
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pacote", type=Path, required=True)
    parser.add_argument("--saida", type=Path, required=True)
    parser.add_argument("--dependencias", type=Path)
    args = parser.parse_args()
    if args.dependencias:
        sys.path.insert(0, str(args.dependencias.resolve()))

    import yaml
    from jsonschema import Draft202012Validator, FormatChecker
    from openapi_spec_validator import validate
    from referencing import Registry, Resource
    from referencing.jsonschema import DRAFT202012

    archive = ZipFile(args.pacote) if args.pacote.is_file() else None
    if archive:
        candidates = [n for n in archive.namelist() if n.endswith("contratos/openapi.json")]
        if len(candidates) != 1:
            raise ValueError("O ZIP precisa conter um único contratos/openapi.json")
        prefix = candidates[0][:-len("contratos/openapi.json")]

    def read(name: str) -> bytes:
        return archive.read(prefix + name) if archive else (args.pacote / name).read_bytes()

    def obj(name: str):
        return json.loads(read(name))

    spec = obj("contratos/openapi.json")
    schemas = spec["components"]["schemas"]
    base = "https://api.luminous.example/contrato"
    registry = Registry().with_resource(
        base, Resource.from_contents(spec, default_specification=DRAFT202012)
    )
    checks = []

    def check(name: str, ok: bool, detail=None):
        checks.append({"nome": name, "aprovada": bool(ok), "detalhe": detail})

    def errors(schema: str, value):
        validator = Draft202012Validator(
            {"$ref": base + "#/components/schemas/" + schema},
            registry=registry, format_checker=FormatChecker(),
        )
        return [
            {"caminho": "/" + "/".join(map(str, e.absolute_path)),
             "regra": e.validator, "mensagem": e.message}
            for e in validator.iter_errors(value)
        ]

    validate(spec)
    check("OpenAPI válido", True, spec["openapi"])
    check("YAML e JSON equivalentes", yaml.safe_load(read("contratos/openapi.yaml")) == spec)
    for name, schema in schemas.items():
        Draft202012Validator.check_schema(schema)
    check("Schemas JSON Schema estruturalmente válidos", True, len(schemas))

    def refs(value):
        if isinstance(value, dict):
            if "$ref" in value:
                yield value["$ref"]
            for item in value.values():
                yield from refs(item)
        elif isinstance(value, list):
            for item in value:
                yield from refs(item)

    references = list(refs(spec))
    for ref in set(references):
        if not ref.startswith("#/"):
            raise ValueError("Referência externa inesperada: " + ref)
        target = spec
        for key in ref[2:].split("/"):
            target = target[key.replace("~1", "/").replace("~0", "~")]
    check("Referências locais resolvidas", True, len(references))

    manifest = obj("MANIFESTO_SHA256.json")["arquivos"]
    integrity = []
    for entry in manifest:
        data = read(entry["caminho"])
        integrity.append({"arquivo": entry["caminho"],
                          "confere": len(data) == entry["bytes"] and
                          hashlib.sha256(data).hexdigest() == entry["sha256"]})
    check("Integridade SHA-256 e tamanho dos arquivos", all(e["confere"] for e in integrity), len(integrity))

    sources = obj("FONTES.json")
    provenance = []
    for group in ("documentosOriginais", "fontesVigentes"):
        for entry in sources[group]:
            path = Path(entry.get("arquivo", entry.get("caminho")))
            exists = path.is_file()
            provenance.append({"fonte": entry.get("titulo", entry.get("id")),
                               "caminho": str(path), "disponivel": exists,
                               "confere": hashlib.sha256(path.read_bytes()).hexdigest() == entry["sha256"]
                               if exists else None})
    available = [e for e in provenance if e["disponivel"]]
    check("Hashes das fontes disponíveis", all(e["confere"] for e in available),
          {"disponiveis": len(available), "referenciadas": len(provenance)})

    operations = {
        (method.upper(), path): operation
        for path, methods in spec["paths"].items()
        for method, operation in methods.items()
        if method.lower() in {"get", "post", "put", "patch", "delete", "head", "options"}
    }
    ids = [o["operationId"] for o in operations.values()]
    check("operationId únicos", len(ids) == len(set(ids)), len(ids))
    catalog = obj("contratos/catalogo-operacoes.json")
    check("Catálogo e OpenAPI têm as mesmas rotas", set(operations) ==
          {(e["metodo"], e["rota"]) for e in catalog})
    for entry in catalog:
        operation = operations[(entry["metodo"], entry["rota"])]
        request = operation.get("requestBody", {}).get("content", {}).get("application/json", {}).get("schema", {})
        ok = operation["operationId"] == entry["operacao"]
        ok &= request.get("$ref") == ("#/components/schemas/" + entry["entrada"] if entry["entrada"] else None)
        success_schemas = [v.get("content", {}).get("application/json", {}).get("schema", {}).get("$ref")
                           for status, v in operation["responses"].items() if status.startswith("2")]
        if entry["saida"]:
            ok &= "#/components/schemas/" + entry["saida"] in success_schemas
        check("Catálogo: " + entry["operacao"], ok)

    command_map = obj("contratos/mapa-comandos-sincronizacao.json")
    union = {r["$ref"] for r in schemas["ComandoEmLote"]["oneOf"]}
    check("União de comandos cobre o mapa", len(union) == len(command_map))
    for entry in command_map:
        operation = operations[(entry["metodo"], entry["rota"])]
        wrapper_name = "ComandoLote" + entry["tipo"][0].upper() + entry["tipo"][1:]
        wrapper = schemas[wrapper_name]
        path_params = set(re.findall(r"\{([^}]+)\}", entry["rota"])) - {"areaId"}
        actual_params = set(wrapper["properties"].get("parametros", {}).get("required", []))
        ok = operation["operationId"] == entry["tipo"]
        ok &= wrapper["properties"]["entrada"]["$ref"] == "#/components/schemas/" + entry["entrada"]
        ok &= wrapper["properties"]["tipo"]["const"] == entry["tipo"]
        ok &= path_params == actual_params
        ok &= "#/components/schemas/" + wrapper_name in union
        check("Lote: " + entry["tipo"], ok)

    fixtures = []
    for case in obj("exemplos/fixtures-contrato.json")["casos"]:
        found = errors(case["schema"], case["dados"])
        fixtures.append({"nome": case["nome"], "validoEsperado": case["valido"],
                         "validoObservado": not found, "erros": found})
        check("Fixture: " + case["nome"], (not found) == case["valido"])

    migration_schema = obj("contratos/manifesto-migracao.schema.json")
    Draft202012Validator.check_schema(migration_schema)
    check("Schema do manifesto de migração válido", True)
    vectors = obj("exemplos/vetores-financeiros.json")
    for vector in vectors:
        name = vector["nome"]
        if name in {"Recebimento", "Despesa efetivada"}:
            ok = int(vector["antes"]) - int(vector["operacao"]) == int(vector["depois"])
        elif name == "Transferência":
            ok = int(vector["origemAntes"]) - int(vector["valor"]) == int(vector["origemDepois"])
            ok &= int(vector["destinoAntes"]) + int(vector["valor"]) == int(vector["destinoDepois"])
        elif name == "Pagamento de fatura":
            ok = int(vector["dividaAntes"]) - int(vector["pagamento"]) == int(vector["dividaDepois"])
        elif name == "Parcelamento":
            total, count = int(vector["total"]), len(vector["parcelas"])
            expected = [total // count] * count
            expected[-1] += total % count
            ok = expected == list(map(int, vector["parcelas"]))
        elif name == "Comissão":
            commission = (Decimal(vector["brutoCentavos"]) * Decimal(vector["taxaPercentual"]) / 100)
            ok = int(commission.quantize(Decimal(1), rounding=ROUND_HALF_UP)) == int(vector["comissaoCentavos"])
        else:
            raise ValueError("Vetor não coberto: " + name)
        check("Aritmética de referência: " + name, ok)

    probes = []

    def probe(name, schema, data, explanation):
        found = errors(schema, data)
        probes.append({"nome": name, "schema": schema, "dados": data,
                       "aceitoPeloSchema": not found, "erros": found, "interpretacao": explanation})

    uuid = "00000000-0000-4000-8000-000000000001"
    goal = {"id": uuid, "nome": "Reserva fictícia", "valorAlvoCentavos": "10000",
            "prazo": None, "aportadoCentavos": "0", "versao": "0"}
    probe("Meta sem estado de arquivo", "Meta", goal, "Controle: DTO válido, sem arquivada.")
    probe("Meta arquivada não representável", "Meta", dict(goal, arquivada=True),
          "A01: estado existente no Android e na escrita é recusado no DTO de saída/migração.")
    probe("Política com taxa conhecida", "PoliticaComissao",
          {"taxaPercentual": "17", "base": "BRUTO", "arredondamento": "PROXIMO"}, "Controle válido.")
    probe("Política histórica com taxa ausente", "PoliticaComissao",
          {"taxaPercentual": None, "base": "BRUTO", "arredondamento": "EXATO"},
          "A06: Comissao.taxa nullable na origem; novas importações continuam com 17%.")
    for count in (40, 41):
        migration = {"formato": "LUMINOUS_MIGRACAO_1", "produto": "COBRANCA",
                     "instalacaoOrigemId": uuid, "schemaOrigem": 5,
                     "versaoAplicacaoOrigem": "4.1.4", "geradoEm": "2026-11-05T12:00:00-03:00",
                     "arquivos": [{"nome": "originais/" + format(i, "064x") + ".pdf",
                                   "tipo": "PDF_ORIGINAL", "quantidade": 1, "sha256": format(i, "064x")}
                                  for i in range(count)]}
        found = list(Draft202012Validator(migration_schema, format_checker=FormatChecker()).iter_errors(migration))
        probes.append({"nome": f"Manifesto com {count} arquivos", "schema": "manifesto-migracao",
                       "aceitoPeloSchema": not found, "quantidadeArquivos": count,
                       "erros": [{"regra": e.validator, "caminho": "/arquivos"} for e in found],
                       "interpretacao": "A04: sondagem só do limite estrutural; hashes fictícios, nenhum PDF real enviado."})
    for name, value in [("Int64 máximo", "9223372036854775807"),
                        ("Int64 excedido em um", "9223372036854775808"),
                        ("Número JSON", 100), ("Zero negativo", "-0")]:
        probe(name, "Centavos", value,
              "Limite Int64 exato é responsabilidade explícita do domínio; aceitar a string no schema não é aprovação financeira.")
    entry = deepcopy(next(c["dados"] for c in obj("exemplos/fixtures-contrato.json")["casos"] if c["schema"] == "RegistrarLancamento" and c["valido"]))
    entry["contaId"] = entry["cartaoId"] = None
    probe("Lançamento sem conta nem cartão", "RegistrarLancamento", entry,
          "O schema permite, mas a descrição exige origem única. O handler deve recusar com 422.")

    observations = {
        "A01_metaArquivadaNaEntrada": "arquivada" in schemas["EditarMeta"]["properties"],
        "A01_metaArquivadaNaSaida": "arquivada" in schemas["Meta"]["properties"],
        "A02_camposCriarParcelamento": list(schemas["CriarParcelamento"]["properties"]),
        "A02_camposRecibo": list(schemas["ReciboOperacao"]["properties"]),
        "A03_camposGerarPrevistos": list(schemas["GerarPrevistos"]["properties"]),
        "A04_maximoArquivosMigracao": migration_schema["properties"]["arquivos"]["maxItems"],
        "A05_rotasTransferencia": [p for p in spec["paths"] if "transferencias-escrita" in p],
        "A05_camposControleEscrita": list(schemas["ControleEscrita"]["properties"]),
        "A06_taxaComissao": schemas["PoliticaComissao"]["properties"]["taxaPercentual"],
    }
    result = {
        "escopo": "Validação documental/estática independente. Não testa servidor, Android, BFF, navegador ou layout DOCX.",
        "pacote": str(args.pacote.resolve()),
        "sha256Zip": hashlib.sha256(args.pacote.read_bytes()).hexdigest() if archive else None,
        "contagens": {"operacoes": len(operations), "schemas": len(schemas),
                      "comandosLote": len(command_map), "fixtures": len(fixtures),
                      "arquivosManifesto": len(integrity), "fontesDisponiveis": len(available)},
        "verificacoes": checks, "fixtures": fixtures, "integridade": integrity,
        "fontes": provenance, "sondagens": probes, "observacoesEstruturais": observations,
        "resumo": {"aprovadas": sum(c["aprovada"] for c in checks),
                   "falhasMecanicas": [c for c in checks if not c["aprovada"]],
                   "contratoFinalAprovado": False,
                   "motivo": "Lacunas semânticas e incompatibilidades descritas em docs/api/REVISAO_API_GERAL_v1_0.md."},
    }
    args.saida.parent.mkdir(parents=True, exist_ok=True)
    args.saida.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"contagens": result["contagens"], "resumo": result["resumo"],
                      "sondagens": [{"nome": p["nome"], "aceito": p["aceitoPeloSchema"]} for p in probes]}, ensure_ascii=True))
    if archive:
        archive.close()
    return 1 if result["resumo"]["falhasMecanicas"] else 0


if __name__ == "__main__":
    raise SystemExit(main())
