"""Produz a revisão documental 1.1 sem alterar o pacote de origem ou os apps."""
from copy import deepcopy
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import shutil
import sys
import uuid

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / 'build/revisao-api/Luminous_API_Geral_v1_0'
OUT = ROOT / 'entregas/Luminous_API_Geral_v1_1'
sys.path.insert(0, str(ROOT / 'build/revisao-api/dependencias'))
import yaml


def save(name, data):
    path = OUT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')


def text(name, data):
    path = OUT / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(data.strip() + '\n', encoding='utf-8')


def ref(name):
    return {'$ref': '#/components/schemas/' + name}


def nullable(schema):
    return {'anyOf': [deepcopy(schema), {'type': 'null'}]}


def obj(properties, required=None, description=None):
    data = {'type': 'object', 'properties': properties,
            'required': list(properties) if required is None else required, 'additionalProperties': False}
    if description:
        data['description'] = description
    return data


def enum(*values):
    return {'type': 'string', 'enum': list(values)}


UUID = {'type': 'string', 'format': 'uuid'}
DATE = {'type': 'string', 'format': 'date'}
INSTANT = {'type': 'string', 'format': 'date-time'}
NS = uuid.UUID('7e171476-5fd3-5a81-9d5b-a3a981d19536')


def derived(kind, area, parent, value):
    return str(uuid.uuid5(NS, f'wallet/{kind}/v1/{area}/{parent}/{value}'))


def update_contracts():
    spec = json.loads((SRC / 'contratos/openapi.json').read_text(encoding='utf-8'))
    spec['info']['version'] = '1.1.0'
    spec['info']['description'] += ' Revisão documental 1.1: contrato ainda não publicado; alterações incompatíveis pré-implementação descritas em ALTERACOES_v1_1.md.'
    s = spec['components']['schemas']
    s['Meta']['properties']['arquivada'] = {'type': 'boolean'}
    s['Meta']['required'].append('arquivada')
    s['GerarPrevistos']['properties']['dataBase'] = deepcopy(DATE)
    s['GerarPrevistos']['required'].append('dataBase')
    s['GerarPrevistos']['description'] = ('Intervalo fechado [dataBase, ateData], no calendário da área. '
        'Exige dataBase <= ateData <= dataBase + 12 meses, ajuste ao último dia. '
        'DataBase passada é permitida no replay offline autorizado; não substituir por hoje no servidor. '
        'Ocorrências únicas por recorrência/data; efetivados, excluídos e exceções existentes não são recriados. '
        'Novos IDs obedecem dados/IDENTIDADE_WALLET.md, política WALLET_IDS_1.')
    s['PoliticaComissao']['properties']['taxaPercentual'] = nullable({
        'type': 'string', 'pattern': r'^(?:0|[1-9][0-9]?|100)(?:\.[0-9]{1,6})?$','maxLength': 10})
    s['PoliticaComissao']['description'] += (' Taxa nula representa desconhecida em histórico de origem, nunca zero presumido. '
        'O domínio valida 0..100, no máximo seis casas; novas importações não aceitam política arbitrária e usam a política fixa.')
    for name in ('CriarParcelamento', 'RegistrarLancamento', 'CriarRecorrencia', 'EditarRecorrencia'):
        s[name]['description'] = s[name].get('description', '') + ' Recursos derivados novos usam WALLET_IDS_1; consultar dados/IDENTIDADE_WALLET.md. IDs já existentes por chave natural são preservados.'
    for name in ('CriarParcelamento', 'GerarPrevistos', 'RegistrarLancamento', 'EditarRecorrencia'):
        s[name]['properties']['politicaIds'] = {'type': 'string', 'const': 'WALLET_IDS_1'}
        s[name]['required'].append('politicaIds')
    # Evita dar um corpo aparentemente completo a operações que requerem origem única.
    for name in ('RegistrarLancamento', 'EditarLancamento', 'CriarParcelamento', 'CriarRecorrencia', 'EditarRecorrencia'):
        s[name]['oneOf'] = [
            {'properties': {'contaId': deepcopy(UUID), 'cartaoId': {'type': 'null'}}},
            {'properties': {'contaId': {'type': 'null'}, 'cartaoId': deepcopy(UUID)}}]

    s['Percentual'] = {'type': 'string', 'pattern': r'^(?:0|-?[1-9][0-9]{0,19})(?:\.[0-9]{1,6})?$', 'maxLength': 28,
        'description': 'Decimal com ponto e até seis casas; sem expoente ou símbolo %. Arredondar HALF_UP para seis casas e remover zeros fracionários finais; zero é 0.'}
    s['ResumoWallet']['properties']['taxaPoupancaPercentual'] = nullable(ref('Percentual'))
    # A consulta de controle permite descoberta após reinício sem outro canal.
    transfer_props = {
        'id': deepcopy(UUID), 'areaId': deepcopy(UUID), 'solicitanteDispositivoId': deepcopy(UUID),
        'dispositivoOrigemId': deepcopy(UUID), 'dispositivoDestinoId': deepcopy(UUID),
        'geracaoEscritaEsperada': ref('Versao'), 'versao': ref('Versao'),
        'situacao': enum('AGUARDANDO_ORIGEM', 'CONCLUIDA', 'CANCELADA'),
        'criadaEm': deepcopy(INSTANT), 'concluidaEm': nullable(INSTANT), 'canceladaEm': nullable(INSTANT)}
    s['SolicitacaoTransferenciaEscrita'] = obj(transfer_props)
    s['ControleEscrita']['properties']['transferenciaPendente'] = nullable(ref('SolicitacaoTransferenciaEscrita'))
    s['ControleEscrita']['required'].append('transferenciaPendente')
    s['TransferenciaEscrita'] = obj(dict(deepcopy(transfer_props), controle=ref('ControleEscrita')))
    s['ConfirmarTransferenciaEscrita']['properties']['versaoSolicitacaoEsperada'] = ref('Versao')
    s['ConfirmarTransferenciaEscrita']['required'].append('versaoSolicitacaoEsperada')
    s['CancelarTransferenciaEscrita'] = obj({'versaoEsperada': ref('Versao'),
        'geracaoEscritaEsperada': ref('Versao'), 'motivo': {'type': 'string', 'minLength': 1, 'maxLength': 2000}})
    control_path = '/areas/{areaId}/transferencias-escrita'
    get_transfer = deepcopy(spec['paths']['/areas/{areaId}/controle-escrita']['get'])
    get_transfer.update(operationId='consultarTransferenciaEscrita', summary='Consultar transferência por ID',
        description='Somente proprietário e participantes autorizados da mesma área. Descobrir a pendência por consultarControleEscrita; não exige canal externo.')
    get_transfer['parameters'].append({'name': 'id', 'in': 'path', 'required': True, 'schema': deepcopy(UUID)})
    get_transfer['responses']['200']['content']['application/json']['schema'] = ref('TransferenciaEscrita')
    spec['paths'][control_path + '/{id}'] = {'get': get_transfer}
    cancel = deepcopy(spec['paths'][control_path + '/{id}/confirmacao']['post'])
    cancel.update(operationId='cancelarTransferenciaEscrita', summary='Cancelar solicitação pendente de transferência',
        description='Proprietário, origem ou solicitante autorizado pode cancelar somente AGUARDANDO_ORIGEM. '
            'Conferir versão e geração sob lock; não altera concessão nem geração. Corrida com confirmação produz um único vencedor; outro recebe 409.')
    cancel['requestBody']['content']['application/json']['schema'] = ref('CancelarTransferenciaEscrita')
    cancel['responses'] = {k: v for k, v in cancel['responses'].items() if not k.startswith('2')}
    cancel['responses']['200'] = {'description': 'Solicitação cancelada ou repetição idempotente do resultado original.',
        'content': {'application/json': {'schema': ref('TransferenciaEscrita')}}}
    cancel['x-financeiro'] = False
    cancel['x-requer-controle-escrita'] = False
    spec['paths'][control_path + '/{id}/cancelamento'] = {'post': cancel}
    spec['paths'][control_path]['post']['description'] += (' Solicitação pode partir do destino ou da origem e contém destino registrado e autorizado. '
        'Uma pendência por área; não revoga escrita da origem. Solicitação e retomada detalhadas em dados/TRANSFERENCIA_ESCRITA.md.')

    def query(name, schema, description):
        return {'name': name, 'in': 'query', 'required': False, 'schema': schema, 'description': description}
    spec['paths']['/areas/{areaId}/wallet/lancamentos']['get']['parameters'] += [
        query('busca', {'type': 'string', 'minLength': 1, 'maxLength': 120}, 'Substring literal da descrição, sem distinguir caixa/acentos; trim e espaços repetidos normalizados.'),
        query('tipo', enum('RECEITA', 'DESPESA', 'TRANSFERENCIA', 'PAGAMENTO_FATURA'), 'Combina por AND com todos os outros filtros, antes da paginação.'),
        query('cartaoId', deepcopy(UUID), 'Cartão da mesma área; filtro aplicado antes da paginação.')]
    spec['paths']['/areas/{areaId}/wallet/metas']['get']['parameters'].append(
        query('incluirArquivadas', {'type': 'boolean', 'default': False}, 'Padrão false; réplica e migração sempre preservam todas, inclusive arquivadas.'))
    # Meta de sessão: a prova vem do canal autenticado, não do UUID selecionado.
    s['RegistrarDispositivo']['description'] = ('Vincular id à sessão autenticada verificada no servidor. Mesmo UUID e outra sessão não reassocia nem toma concessão: 409. '
        'Vínculo renovado deve manter identidade de sessão estável; requisitos em dados/VINCULO_SESSAO.md.')
    spec['components']['headers'] = {
        'CacheControlPrivado': {'description': 'Dados privados não armazenáveis em caches.', 'schema': {'type': 'string', 'const': 'no-store'}},
        'RevisaoFinanceira': {'description': 'Revisão da área capturada na mesma transação da resposta; em replay é a revisão original, não a atual.', 'schema': ref('Versao')},
        'GeracaoDados': {'description': 'Geração correspondente à resposta original da área.', 'schema': ref('Versao')}}
    for path, methods in spec['paths'].items():
        for method, operation in methods.items():
            if method not in ('get', 'post', 'patch', 'put', 'delete'):
                continue
            for code, response in operation['responses'].items():
                if code.startswith('2') and path != '/saude':
                    response.setdefault('headers', {})['Cache-Control'] = {'$ref': '#/components/headers/CacheControlPrivado'}
                    if '{areaId}' in path and method != 'get':
                        response['headers']['Revisao-Financeira'] = {'$ref': '#/components/headers/RevisaoFinanceira'}
                        response['headers']['Geracao-Dados'] = {'$ref': '#/components/headers/GeracaoDados'}
    save('contratos/openapi.json', spec)
    text('contratos/openapi.yaml', yaml.safe_dump(spec, allow_unicode=True, sort_keys=False, width=110))

    catalog = []
    for path, methods in spec['paths'].items():
        for method, operation in methods.items():
            if method not in ('get', 'post', 'patch', 'put', 'delete'):
                continue
            request_ref = operation.get('requestBody', {}).get('content', {}).get('application/json', {}).get('schema', {}).get('$ref')
            responses = [v for k,v in operation['responses'].items() if k.startswith('2')]
            output_ref = responses[0].get('content', {}).get('application/json', {}).get('schema', {}).get('$ref')
            catalog.append({'metodo': method.upper(), 'rota': path, 'operacao': operation['operationId'],
                'modulo': operation['tags'][0], 'entrada': request_ref.split('/')[-1] if request_ref else None,
                'saida': output_ref.split('/')[-1] if output_ref else None, 'fase': operation.get('x-fase', 'P1'),
                'financeiro': operation.get('x-financeiro',False), 'controleEscrita': operation.get('x-requer-controle-escrita',False)})
    save('contratos/catalogo-operacoes.json', catalog)
    text('contratos/CATALOGO_ROTAS.md', '# Catálogo de rotas da API 1 1\n\nGerado do OpenAPI 1.1.0. Prefixo /api/v1; contrato proposto.\n\n' +
        '| Método | Rota | Operação | Fase |\n|---|---|---|---|\n' + '\n'.join(f"| {e['metodo']} | {e['rota']} | {e['operacao']} | {e['fase']} |" for e in catalog))

    migration = json.loads((SRC/'contratos/manifesto-migracao.schema.json').read_text(encoding='utf-8'))
    migration['title'] = 'Manifesto normalizado de migração revisão documental 1.1'
    files = migration['properties']['arquivos']
    files['maxItems'] = 2040
    files['uniqueItems'] = True
    files['allOf'] = [
        {'contains': {'properties': {'tipo': {'const': 'PDF_ORIGINAL'}}, 'required': ['tipo']}, 'minContains': 0, 'maxContains': 2000},
        {'contains': {'properties': {'tipo': {'not': {'const': 'PDF_ORIGINAL'}}}, 'required': ['tipo']}, 'minContains': 0, 'maxContains': 40}]
    files['items']['allOf'] = [{'if': {'properties': {'tipo': {'const': 'PDF_ORIGINAL'}}, 'required': ['tipo']},
        'then': {'properties': {'nome': {'pattern': '^originais/[0-9a-f]{64}[.]pdf$'}, 'quantidade': {'const': 1}}},
        'else': {'properties': {'nome': {'pattern': '^registros/[A-Za-z]+[.]jsonl$'}}}}]
    save('contratos/manifesto-migracao.schema.json', migration)
    replica_types = [b['properties']['entidade']['const'] for b in s['Mudanca']['oneOf']]
    replica = obj({'formato': {'const': 'LUMINOUS_REPLICA_1'}, 'versaoContrato': {'const': '1.1.0'},
        'areaId': deepcopy(UUID), 'produto': enum('COBRANCA','WALLET'),
        'geracaoDados': ref('Versao'), 'revisaoFinanceira': ref('Versao'), 'sequenciaFronteira': ref('Versao'),
        'cursorBase': {'type': 'string','minLength': 1,'maxLength':1024}, 'capturadaEm': deepcopy(INSTANT),
        'arquivos': {'type': 'array', 'minItems': 1, 'maxItems': 40, 'items': obj({
            'nome': {'type': 'string','pattern': '^registros/[A-Za-z]+[.]jsonl$'}, 'tipo': enum(*replica_types),
            'quantidade': {'type':'integer','minimum':0,'maximum':200000}, 'sha256': ref('SHA256')})}})
    # Schema standalone, sem resolver rede ou OpenAPI externo.
    replica = json.loads(json.dumps(replica).replace('#/components/schemas/', '#/$defs/'))
    replica.update({'$schema': 'https://json-schema.org/draft/2020-12/schema',
        '$id': 'https://api.luminous.example/schemas/manifesto-replica-1.json',
        '$defs': {n: deepcopy(s[n]) for n in ('Versao','SHA256')}})
    save('contratos/manifesto-replica.schema.json', replica)
    return spec


ADDITIONS = {
'01_Introducao_e_Escopo.md': '''
## 9 Revisão documental 1 1

Esta revisão corrige seis lacunas da versão 1.0 nos contratos, na migração e na integração. A API passa a ter versão proposta 1.1.0, mantendo o prefixo /api/v1 porque ainda não há contrato publicado. Não há migração de servidor existente.

Para o piloto pessoal, a sequência recomendada começa por contas, receitas, despesas e resumo mensal do Wallet, com duas áreas independentes. Cobrança permanece como segundo fluxo. A prioridade é recomendação de planejamento, não uma confirmação retroativa de decisões do usuário sobre hospedagem ou compartilhamento.

ALTERACOES_v1_1.md identifica as mudanças incompatíveis e a validação realizada. O pacote revisado especifica o comportamento futuro; não modifica os aplicativos nem cria um serviço em execução.
''',
'02_Requisitos_e_Regras.md': '''
## 6 Regras complementares da revisão 1 1

WL RN 14 preserva Meta.arquivada em escrita, consulta, exportação, migração e réplica. Consultas comuns excluem arquivadas por padrão e aceitam incluirArquivadas; fotografia e pull mantêm todos os estados.

WL RN 15 fixa WALLET_IDS_1 para novas parcelas, ocorrências e faturas de clientes vinculados. A chave natural e o UUID devem coincidir no Android e no servidor antes do primeiro envio. O detalhamento e vetores estão em dados/IDENTIDADE_WALLET.md. IDs históricos existentes são preservados.

WL RN 16 gera previstos no intervalo inclusivo dataBase até ateData, no fuso da área, com fim limitado a dataBase mais 12 meses. Replay tardio usa a mesma âncora; não troca dataBase por hoje. Uma ocorrência já registrada, efetivada, excluída ou substituída por edição de alcance não é recriada.

CB RN 16 permite taxa histórica desconhecida como null na política fotografada. Não converter null em zero ou 17. Novas importações continuam com taxa fixa de 17%, base BRUTO e arredondamento HALF_UP por linha.

Percentuais usam decimal com ponto e até seis casas, arredondamento HALF_UP e remoção de zeros finais. Taxa de poupança é null com receita zero; o Android atual retorna 0.0 e precisa de adaptador e teste de paridade explícito. Invariantes entre campos e overflow continuam verificados pelo domínio transacional.
''',
'03_Arquitetura_e_Dados.md': '''
## 6 Persistência e metadados da revisão 1 1

Meta persiste arquivada, com o mesmo valor nas projeções e no pacote de carga. Política de comissão histórica permite taxa nula identificada; a política fixa de novos comandos não é editável pelo cliente.

O armazenamento preserva o UUID já associado à chave natural de fatura, parcela ou ocorrência. Para novas chaves após vinculação, deriva UUIDv5 pela política WALLET_IDS_1. Unicidades e FKs por área continuam necessárias; UUID determinístico não concede autorização.

A solicitação de transferência tem ID, área, origem, destino, solicitante, versão e geração esperada. No máximo uma fica pendente por área. Criação, cancelamento e confirmação usam o mesmo lock do controle; somente a confirmação muda a geração. A descoberta é recuperável por consultarControleEscrita.

Respostas de escrita da área retornam Revisao-Financeira e Geracao-Dados capturados com o resultado. O recibo preserva esses cabeçalhos originais. O BFF usa a revisão da resposta para o próximo comando, sem confundir versão de entidade e revisão financeira. Após replay, consultar o estado da área antes de criar comandos novos quando necessário.
''',
'04_Contratos_HTTP.md': '''
## 7 Alterações do contrato 1 1

Meta exige arquivada também na saída. GerarPrevistos exige dataBase e ateData. Os comandos que podem criar parcelas, ocorrências ou faturas informam politicaIds igual a WALLET_IDS_1; entradas e regras completas estão no OpenAPI e em dados/IDENTIDADE_WALLET.md. Os campos são incompatíveis com clientes gerados da proposta 1.0.

consultarControleEscrita retorna transferenciaPendente com ID, versão, origem e destino. GET /areas/{areaId}/transferencias-escrita/{id} consulta a solicitação; POST no sufixo /cancelamento cancela a pendência autorizada. A confirmação exige versaoSolicitacaoEsperada. Corrida entre cancelar e confirmar tem um vencedor e conflito 409 para o perdedor.

listarLancamentos aceita busca, tipo e cartaoId em conjunto com os filtros anteriores. Todos são aplicados por AND antes da paginação, com ordem estável por data decrescente e UUID crescente. Busca é substring literal da descrição, normalizada por caixa, acentos e espaços; não interpreta curingas. Cursor incorpora filtros, ordem e contexto da área; mudar filtros invalida o cursor. Transferência corresponde a contaId quando a conta é origem ou destino.

listarMetas usa incluirArquivadas=false por padrão. Respostas privadas usam Cache-Control no-store. Respostas de escrita da área incluem Revisao-Financeira e Geracao-Dados da transação original; repetir a chave devolve também os metadados originais, sem recalcular a resposta histórica.

Migração permite até 40 arquivos JSONL e 2.000 PDFs, máximo de 2.040 entradas, mantendo 512 MiB compactados e expandidos e o limite individual dos PDFs. Schema do manifesto de réplica e exemplos completos foram acrescentados; conferência de produto, referências, contagens e hashes é obrigatória no domínio.
''',
'05_Sincronizacao_e_Integracao.md': '''
## 8 Identidade e geração reproduzíveis

Clientes vinculados usam WALLET_IDS_1 para recursos derivados novos. A política está em dados/IDENTIDADE_WALLET.md e não depende de chave de envio, horário ou ordem do lote. Antes de criar, consultar a chave natural na réplica; se já existir um UUID histórico, reutilizá-lo. A fila nunca precisa trocar o ID de uma parcela após enviar um comando dependente.

GerarPrevistos guarda dataBase e ateData no comando imutável. A seleção de datas deve coincidir na primeira execução local e remota, mesmo com envio tardio. Edição por alcance preserva efetivados e marcas de exceção; a mesma recorrência/data não gera outra ocorrência silenciosamente.

## 9 Retomada da responsabilidade de escrita

O destino ou a origem solicita a transferência; o servidor identifica o solicitante pela sessão vinculada. A origem descobre transferenciaPendente ao consultar o controle, inclusive após reinício, e exibe destino e versão antes de confirmar. A pendência não revoga a origem e não autoriza o destino a escrever.

A origem suspende novas operações locais, confirma os envios e aplica pull. A confirmação informa versão da solicitação, geração, último número local confirmado, cursor aplicado e fila vazia. O servidor verifica os recibos e a fronteira sob lock e troca a geração atomicamente. O destino consulta a solicitação, aplica estado consistente e só então habilita a escrita.

Uma pendência pode ser cancelada por participante ou proprietário autorizado antes da conclusão. Cancelar não muda a geração nem os efeitos financeiros. Cancelamento e confirmação concorrentes não podem ambos vencer. Não há expiração nem tomada automática; perda de aparelho mantém o procedimento excepcional. Detalhes em dados/TRANSFERENCIA_ESCRITA.md.

## 10 Manifestos e limites de carga

O manifesto de fotografia é validado por contratos/manifesto-replica.schema.json. A lista contém um arquivo JSONL por tipo presente, com contagens e SHA, e o cursor pertence à mesma fronteira consistente. PDFs são obtidos separadamente. dados/PACOTE_REPLICA.md define verificação e aplicação atômica com fila preservada.

A carga inicial admite 40 JSONL e 2.000 PDFs, dentro de 512 MiB compactados e expandidos. Uma base maior exige evolução do protocolo; não se divide em várias ativações na mesma área. A primeira concessão e ativação continuam atômicas.
''',
'06_Seguranca_e_Operacao.md': '''
## 7 Vínculo verificável e retomada

O servidor associa a sessão autenticada verificada a exatamente um registro de dispositivo por cliente e usuário. UUID no corpo, geração ou cabeçalho de contexto não é prova de posse. Registrar o UUID já vinculado em outra sessão retorna conflito e não reassocia a concessão. Renovação de token preserva a identidade da sessão; logout e revogação não transferem escrita.

O provedor escolhido em P0 deve oferecer identificação de sessão verificável e revogação compatíveis com dados/VINCULO_SESSAO.md. Se não oferecer, revisar a integração antes do piloto; não improvisar token financeiro próprio. No BFF, cada sessão do navegador possui vínculo separado. Testar duas sessões do mesmo usuário, além de usuários diferentes.

Solicitação, consulta, confirmação e cancelamento de transferência conferem área, participante e sessão; nenhum ID previsível concede acesso. Uma solicitação abandonada permanece cancelável pelos participantes autorizados, sem desbloquear o destino por tempo decorrido.

O novo limite de migração não reduz os controles de ZIP, tamanho expandido, PDF individual, integridade e staging privado. Antes de ativar qualquer carga, validar produto e correspondência entre tipos, nomes, hashes e conteúdo real.
''',
'07_Dashboards_Web.md': '''
## 6 Ajustes das jornadas na revisão 1 1

A lista de lançamentos usa busca textual, tipo, cartão e os demais filtros combinados no servidor antes de paginar. A busca é literal na descrição; não buscar apenas nos itens carregados. Alterar filtros reinicia o cursor. Estado de carregamento e erro não apaga o rascunho.

Metas arquivadas mantêm estado na consulta e na réplica; a lista oferece incluir arquivadas e permite reativar com controle de versão. Poupança sem receita aparece como não definida, sem apresentar 0% como valor calculado.

Ao solicitar gestão, a sessão web mostra responsável, destino e estado da transferência. A origem Android consegue descobrir e retomar a solicitação sem copiar IDs manualmente. A página permite cancelar uma pendência autorizada e, após concluir, aguarda a atualização consistente antes de liberar o formulário.

O primeiro fluxo recomendado do piloto é Wallet com contas, receitas, despesas e resumo mensal, em duas áreas pessoais independentes. Interface Cobrança continua prevista; a escolha final da ordem permanece de planejamento e não cria compartilhamento entre o casal.
''',
'08_Implementacao_e_Testes.md': '''
## 7 Aceites adicionais da revisão 1 1

API T 31 preserva meta arquivada em REST, carga e réplica. API T 32 cria plano, efetiva parcela e paga fatura nova em sequência offline com UUIDs iguais no Android e servidor. API T 33 reproduz geração com dataBase antiga após envio tardio, incluindo dia 31 e 29 de fevereiro.

API T 34 valida manifesto com 365 PDFs pequenos e todos os tipos de registros, mais limites de quantidade e bytes. API T 35 reinicia a origem depois de uma solicitação web, descobre a pendência e testa disputa entre confirmar e cancelar. API T 36 preserva taxa histórica nula sem permitir política arbitrária em nova importação.

API T 37 combina busca e filtros antes de paginar. API T 38 valida fotografia consistente e rebase com fila preservada. API T 39 bloqueia tentativa de reassociar UUID de dispositivo em outra sessão. API T 40 confere revisão e geração da resposta original após replay e nulidade da taxa de poupança sem receita.

Os vetores e schemas são verificáveis localmente. Os 40 cenários HTTP, banco, Android e BFF continuam aceites futuros: esta documentação não os registra como executados. Para o piloto pessoal, implementar primeiro o fluxo Wallet de conta, receita, despesa e resumo; depois cartão e Cobrança, sem antecipar sincronização real.
''',
'09_Decisoes_e_Rastreabilidade.md': '''
## 8 Decisões documentais da revisão 1 1

ADR 13 especifica WALLET_IDS_1 com UUIDv5 e consulta por chave natural para filhos novos; UUIDs existentes são preservados. ADR 14 fixa dataBase explícita e intervalo inclusivo de geração. ADR 15 separa 40 JSONL e 2.000 PDFs no limite existente de bytes. São escolhas de contrato desta revisão para corrigir A02, A03 e A04, ainda sujeitas à comprovação da implementação.

ADR 16 torna a transferência descobrível pelo controle e consultável por ID, com cancelamento autorizado e versão da solicitação. A05 fica resolvido no contrato. ADR 17 preserva Meta.arquivada e taxa histórica nula nas saídas; A01 e A06 ficam resolvidos sem alterar as regras das novas movimentações.

As alterações menores incluem filtros de lançamentos, representação decimal de percentuais, schema de réplica, requisitos do vínculo autenticado e metadados de revisão nas respostas. ALTERACOES_v1_1.md rastreia correção, artefato e teste. A versão API proposta é 1.1.0; a versão OpenAPI permanece 3.1.1.

Wallet primeiro é recomendação de planejamento orientada pelo piloto pessoal descrito pelo usuário. Não substitui as decisões P0 de provedor, hospedagem, região, retenção e política final de escrita. Esta revisão foi solicitada para aplicar melhorias à documentação, sem autorização inferida para publicar serviços ou mudar aplicativos.
''',
}


def update_texts():
    # Substituições também são aplicadas aos mesmos parágrafos dos DOCX.
    replacements = {
        'A API tem versão própria 1.0.0.': 'A API tem versão própria 1.1.0.',
        'Versão documental 1.0 • 05/11/2026': 'Versão documental 1.1 • 05/11/2026',
        '30 cenários de aceite': '40 cenários de aceite',
        'Estes 30 cenários': 'Estes 40 cenários',
        'Estes 30 cenários': 'Estes 40 cenários',
        'Estes 30': 'Estes 40',
    }
    for name in ADDITIONS:
        path = OUT/'fontes'/name
        original = path.read_text(encoding='utf-8')
        for old, new in replacements.items():
            original = original.replace(old,new)
        text('fontes/'+name, original.rstrip() + '\n\n---PAGE---\n' + ADDITIONS[name])
    readme = (OUT/'README.md').read_text(encoding='utf-8')
    for old,new in replacements.items():
        readme = readme.replace(old,new)
    readme = readme.replace('_v1_0.docx','_v1_1.docx')
    readme += '''
## Revisão 1 1

Aplicadas A01 a A06 e melhorias complementares da revisão independente. Ler [alterações e compatibilidade](ALTERACOES_v1_1.md). Começar pela fundação e pelo fluxo pessoal Wallet com dados fictícios; manter Cobrança como outro módulo. Hospedagem, OIDC e política final de escrita continuam decisões de P0.

Novos apoios: [identidade Wallet](dados/IDENTIDADE_WALLET.md), [transferência de escrita](dados/TRANSFERENCIA_ESCRITA.md), [vínculo de sessão](dados/VINCULO_SESSAO.md), [fotografia de réplica](dados/PACOTE_REPLICA.md) e [schema da réplica](contratos/manifesto-replica.schema.json).
'''
    text('README.md', readme)
    migration = (OUT/'dados/PACOTE_MIGRACAO.md').read_text(encoding='utf-8')
    migration = migration.replace('ZIP limitado a 512 MiB,', 'ZIP limitado a 512 MiB compactados e expandidos, até 40 JSONL e 2.000 PDFs, total de 2.040 entradas de conteúdo,')
    migration += '''
## Correções de representação e limites

Meta.arquivada é obrigatório e preservado. Expediente.politicaComissao.taxaPercentual pode ser null quando a origem não conhece a taxa; não completar com 17 ou zero. UUIDs de todos os dados existentes são mantidos; WALLET_IDS_1 só deriva recursos novos após vinculação. Rejeitar incompatibilidade sem truncar ou inventar valor.

Há no máximo um registros/Tipo.jsonl por tipo permitido. O nome deve corresponder ao tipo. Até 2.000 PDFs são admitidos, cada qual com quantidade=1 e nome igual ao hash real. Os limites de 512 MiB compactados e expandidos continuam globais, incluindo manifesto; máximo de 2.041 entradas ZIP contando manifesto.json. Não há PIN, credenciais nem links simbólicos. O schema verifica contagens por classe; duplicação de nome, produto incorreto, hash divergente e bytes são conferidos pelo importador.

365 PDFs pequenos mais os JSONL são aceitos quando cabem nos limites. Acima dos limites, rejeitar o staging com erro identificável; não fragmentar em várias ativações de uma área. O formato continua LUMINOUS_MIGRACAO_1; validadores antigos com limite 40 precisam ser atualizados antes de consumir a revisão 1.1.
'''
    text('dados/PACOTE_MIGRACAO.md', migration)
    sync = (OUT/'dados/PROTOCOLO_SINCRONIZACAO.md').read_text(encoding='utf-8')
    sync += '''
## Complementos normativos da revisão 1 1

Recursos Wallet derivados seguem dados/IDENTIDADE_WALLET.md e politicaIds=WALLET_IDS_1. GerarPrevistos usa dataBase e ateData explícitos. Os corpos e IDs não são remapeados após envio de confirmação desconhecida. A réplica inicial preserva UUIDs históricos por chave natural antes de permitir a criação offline.

Consultar o controle descobre a solicitação pendente com ID, origem, destino e versão. GET da transferência permite acompanhar conclusão/cancelamento; POST /cancelamento trata abandono sem takeover por prazo. Aplicar dados/TRANSFERENCIA_ESCRITA.md para autorização, retomada e disputa.

O manifesto da fotografia segue contratos/manifesto-replica.schema.json e dados/PACOTE_REPLICA.md. Respostas REST de escrita da área carregam Revisao-Financeira e Geracao-Dados originais. Esses valores não autorizam avançar o cursor de pull sem aplicar as mudanças correspondentes.
'''
    text('dados/PROTOCOLO_SINCRONIZACAO.md',sync)
    dictionary = (OUT/'dados/DICIONARIO_DE_DADOS.md').read_text(encoding='utf-8')
    dictionary += '''
## Ajustes da revisão 1 1

Meta inclui arquivada em toda projeção. Política histórica permite taxa desconhecida nula. Transferência de escrita persiste solicitante, origem, destino, geração esperada, versão e datas de criação/conclusão/cancelamento; uma pendente por área. Cancelar não incrementa geração. Sessão autenticada possui vínculo único de dispositivo, não reassociável por UUID livre. Recibo preserva cabeçalhos Revisao-Financeira e Geracao-Dados do commit original.

Parcelas, ocorrências e faturas novas usam a derivação WALLET_IDS_1 descrita em IDENTIDADE_WALLET.md; as unicidades por chave natural prevalecem para registros já existentes. A migração preserva seus IDs. Estado de arquivo e exceções de recorrência não desaparecem durante rebase ou regeneração.
'''
    text('dados/DICIONARIO_DE_DADOS.md',dictionary)
    refs = (OUT/'REFERENCIAS.md').read_text(encoding='utf-8')
    text('REFERENCIAS.md',refs+'\n- UUIDv5, RFC 9562 seção 5.5: https://www.rfc-editor.org/rfc/rfc9562.html#name-uuid-version-5 — usado pela política WALLET_IDS_1 da revisão 1.1.\n')
    save('validacao/edicoes-docx.json', {'substituicoes': replacements, 'adicoes': ADDITIONS})


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    shutil.copytree(SRC, OUT, dirs_exist_ok=True)
    # Relatórios antigos não devem parecer evidência da nova revisão.
    archive = OUT/'validacao/origem_v1_0'
    archive.mkdir(exist_ok=True)
    for name in ('resultado.json','RELATORIO.md'):
        shutil.copy2(SRC/'validacao'/name,archive/name)
    spec = update_contracts()
    update_texts()
    print('Contratos e fontes revisados:',OUT,'operações',sum(len(v) for v in spec['paths'].values()))


if __name__=='__main__':
    main()
