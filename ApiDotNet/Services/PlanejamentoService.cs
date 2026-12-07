using System.Numerics;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;

namespace BackendApi.Services;

public sealed class PlanejamentoService(
    BancoDados banco,
    PlanejamentoRepository planejamento,
    CarteiraRepository carteira,
    CasaRepository casa,
    FamiliaService familiaService,
    CarteiraService carteiraService,
    ComandoService comandos,
    TimeProvider relogio)
{
    public async Task<PaginaDTO<MetaDTO>> ListarMetasAsync(Guid usuarioId, Guid? familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoLeituraAsync(fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var itens = (await planejamento.ListarMetasAsync(escopoTipo, donoId, offset, limit, ct))
            .Select(MapearMeta).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<MetaDTO>> CriarMetaAsync(Guid usuarioId, Guid? familiaId, Guid? chave, CriarMetaDTO dto, CancellationToken ct = default)
    {
        var modalidade = dto.Modalidade?.ToUpperInvariant();
        if (modalidade is not ("RESERVA_LOGICA" or "TRANSFERENCIA"))
            throw ErroApi.Validacao("modalidade", "Informe RESERVA_LOGICA ou TRANSFERENCIA.");

        var alvo = RegrasFinanceiras.CentavosPositivo(dto.AlvoCentavos, "alvoCentavos");
        var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "meta.criada", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var meta = new Meta(Guid.NewGuid(), escopoTipo, familiaId is null ? usuarioId : null, familiaId,
                nome, alvo, 0, dto.DataAlvo, modalidade, 1);
            await planejamento.InserirMetaAsync(con, tx, meta, ct);
            return (MapearMeta(meta), meta.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<AporteMetaDTO>> AportarMetaAsync(Guid usuarioId, Guid? familiaId, Guid metaId, Guid? chave, AporteMetaInputDTO dto, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "meta.aporte", new { metaId, dto }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var meta = await planejamento.BuscarMetaAsync(con, tx, escopoTipo, donoId, metaId, ct)
                ?? throw ErroApi.NaoEncontrado("Meta não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, meta.Revisao);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            Guid? transfId = null;

            if (meta.Modalidade == "TRANSFERENCIA")
            {
                if (dto.OrigemId is not { } orig || dto.DestinoId is not { } dest)
                    throw ErroApi.Validacao("destinoId", "Informe origemId e destinoId para meta por transferência.");

                var (transf, _) = await carteiraService.AplicarTransferenciaInternaAsync(
                    con, tx, escopoTipo, donoId, usuarioId, familiaId,
                    new ExecutarTransferenciaDTO(orig, dest, dto.ValorCentavos, null, data, dto.OrigemRevision, dto.DestinoRevision), ct);
                transfId = transf.Id;
            }
            else if (dto.OrigemId is not null || dto.DestinoId is not null)
            {
                throw ErroApi.Validacao("origemId", "Reserva lógica não movimenta contas.");
            }

            var atualizada = meta with { GuardadoCentavos = RegrasFinanceiras.SomarSeguro(meta.GuardadoCentavos, valor), Revisao = meta.Revisao + 1 };
            await planejamento.AtualizarMetaAsync(con, tx, atualizada, ct);
            var aporte = new AporteMeta(Guid.NewGuid(), meta.Id, valor, data, transfId);
            await planejamento.InserirAporteAsync(con, tx, aporte, ct);

            return (new AporteMetaDTO(aporte.Id, data, RegrasFinanceiras.FormatarCentavos(valor), transfId, MapearMeta(atualizada)), atualizada.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<MetaDTO>> EstornarAporteAsync(Guid usuarioId, Guid? familiaId,
        Guid metaId, Guid aporteId, Guid? chave, long? revisao, CancellationToken ct)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "meta.aporte.estornado",
            new { metaId, aporteId, revisao }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);
            var meta = await planejamento.BuscarMetaAsync(con, tx, escopoTipo, donoId, metaId, ct)
                ?? throw ErroApi.NaoEncontrado("Meta não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(revisao, meta.Revisao);
            var agora = relogio.GetUtcNow();
            var aporte = await planejamento.MarcarAporteEstornadoAsync(con, tx, metaId, aporteId, agora, ct)
                ?? throw ErroApi.Conflito("APORTE_INDISPONIVEL", "Aporte indisponível para estorno.");

            if (aporte.TransferenciaId is { } operacao)
            {
                var movimentos = await carteira.ListarLancamentosPeriodoAsync(con, tx, escopoTipo, donoId, ct);
                var saida = movimentos.SingleOrDefault(l => l.VinculoOperacaoId == operacao && l.Natureza == "TRANSFERENCIA_SAIDA");
                var entrada = movimentos.SingleOrDefault(l => l.VinculoOperacaoId == operacao && l.Natureza == "TRANSFERENCIA_ENTRADA");
                if (saida is null || entrada is null)
                    throw ErroApi.Conflito("TRANSFERENCIA_INDISPONIVEL", "A transferência original do aporte está indisponível.");
                await carteiraService.AplicarTransferenciaInternaAsync(con, tx, escopoTipo, donoId, usuarioId, familiaId,
                    new ExecutarTransferenciaDTO(entrada.ContaId, saida.ContaId, RegrasFinanceiras.FormatarCentavos(aporte.ValorCentavos),
                        null, DateOnly.FromDateTime(agora.UtcDateTime), null, null), ct);
            }

            var atualizada = meta with { GuardadoCentavos = meta.GuardadoCentavos - aporte.ValorCentavos, Revisao = meta.Revisao + 1 };
            await planejamento.AtualizarMetaAsync(con, tx, atualizada, ct);
            return (MapearMeta(atualizada), atualizada.Revisao);
        }, ct);
    }

    public async Task<PaginaDTO<OrcamentoDTO>> ListarOrcamentosAsync(Guid usuarioId, Guid? familiaId, DateOnly mes, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var primeiroDia = ValidarMes(mes);
        await using var con = await banco.AbrirConexaoAsync(ct);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoAsync(con, null, fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var cats = (await carteira.ListarCategoriasAsync(escopoTipo, donoId, 0, 100, ct)).ToDictionary(c => c.Id);
        var movs = await carteira.ListarLancamentosPeriodoAsync(con, null, escopoTipo, donoId, ct);
        var gastosPorCat = movs
            .Where(m => m.Natureza == "DESPESA" && m.Efetivacao is not null && m.CategoriaId is not null
                && m.Competencia.Year == primeiroDia.Year && m.Competencia.Month == primeiroDia.Month)
            .GroupBy(m => m.CategoriaId!.Value)
            .ToDictionary(g => g.Key, g => g.Aggregate(BigInteger.Zero, (s, x) => s + x.ValorCentavos));

        var orcs = await planejamento.ListarOrcamentosAsync(con, null, escopoTipo, donoId, primeiroDia, ct);
        var dtos = orcs.Select(o =>
        {
            var gasto = gastosPorCat.GetValueOrDefault(o.CategoriaId);
            var nomeCat = cats.GetValueOrDefault(o.CategoriaId)?.Nome ?? "Categoria";
            var alerta = gasto * 100 >= (BigInteger)o.LimiteCentavos * o.AlertaPercentual;
            return new OrcamentoDTO(o.CategoriaId, nomeCat, o.Mes, RegrasFinanceiras.FormatarCentavos(o.LimiteCentavos),
                gasto.ToString(), o.AlertaPercentual, alerta, o.Revisao);
        }).OrderBy(x => x.Categoria).Skip(offset).Take(limit + 1).ToArray();

        return AuditoriaRepository.Paginar(dtos, offset, limit);
    }

    public Task<ResultadoComandoDTO<OrcamentoDTO>> SalvarOrcamentoAsync(Guid usuarioId, Guid? familiaId, Guid? chave, SalvarOrcamentoDTO dto, CancellationToken ct = default)
    {
        var mes = ValidarMes(dto.Mes);
        if (dto.AlertaPercentual is < 1 or > 100)
            throw ErroApi.Validacao("alertaPercentual", "Informe um percentual entre 1 e 100.");
        var limite = RegrasFinanceiras.CentavosPositivo(dto.LimiteCentavos, "limiteCentavos");

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "orcamento.salvo", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var cat = await carteira.BuscarCategoriaAsync(con, tx, escopoTipo, donoId, dto.CategoriaId, ct)
                ?? throw ErroApi.NaoEncontrado("Categoria não encontrada.");
            if (cat.Arquivada || cat.Natureza != "DESPESA")
                throw ErroApi.Validacao("categoriaId", "Escolha uma categoria ativa de DESPESA.");

            var antigo = await planejamento.BuscarOrcamentoAsync(con, tx, escopoTipo, donoId, dto.CategoriaId, mes, ct);
            if (antigo is not null)
                RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, antigo.Revisao);

            var novo = new Orcamento(antigo?.Id ?? Guid.NewGuid(), escopoTipo, familiaId is null ? usuarioId : null, familiaId,
                dto.CategoriaId, mes, limite, dto.AlertaPercentual, (antigo?.Revisao ?? 0) + 1);
            await planejamento.SalvarOrcamentoAsync(con, tx, novo, inserir: antigo is null, ct);

            var movs = await carteira.ListarLancamentosPeriodoAsync(con, tx, escopoTipo, donoId, ct);
            var gasto = movs
                .Where(m => m.Natureza == "DESPESA" && m.Efetivacao is not null && m.CategoriaId == dto.CategoriaId
                    && m.Competencia.Year == mes.Year && m.Competencia.Month == mes.Month)
                .Aggregate(BigInteger.Zero, (s, x) => s + x.ValorCentavos);

            var alerta = gasto * 100 >= (BigInteger)limite * dto.AlertaPercentual;
            var view = new OrcamentoDTO(dto.CategoriaId, cat.Nome, mes, RegrasFinanceiras.FormatarCentavos(limite),
                gasto.ToString(), dto.AlertaPercentual, alerta, novo.Revisao);
            return (view, novo.Revisao);
        }, ct);
    }

    public async Task<ProjecaoDTO> ProjetarAsync(Guid usuarioId, Guid? familiaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoAsync(con, null, fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var contas = await carteira.ListarTodasContasAsync(con, null, escopoTipo, donoId, ct);
        var saldoAtual = contas.Where(c => !c.Arquivada).Sum(c => c.SaldoCentavos);

        var movs = await carteira.ListarLancamentosPeriodoAsync(con, null, escopoTipo, donoId, ct);
        var compromissos = familiaId is { } famId
            ? await casa.ListarCompromissosAsync(con, null, famId, ct)
            : [];

        var hoje = DateOnly.FromDateTime(relogio.GetUtcNow().UtcDateTime);
        var horizontes = new[] { 30, 60, 90 }.Select(dias =>
        {
            var limiteData = hoje.AddDays(dias);
            var receitasPrev = movs
                .Where(m => m.Efetivacao is null && m.Natureza == "RECEITA" && m.Competencia >= hoje && m.Competencia <= limiteData)
                .Sum(m => m.ValorCentavos);
            var despesasPrev = movs
                .Where(m => m.Efetivacao is null && m.Natureza == "DESPESA" && m.Competencia >= hoje && m.Competencia <= limiteData)
                .Sum(m => m.ValorCentavos);
            var compAberto = compromissos
                .Where(c => c.Vencimento <= limiteData)
                .Sum(CasaService.AbertoCompromisso);

            var saldoSeguro = saldoAtual - despesasPrev - compAberto;
            var saldoProjetado = saldoSeguro + receitasPrev;
            return new ProjecaoDiaDTO(
                dias,
                RegrasFinanceiras.FormatarCentavos(saldoProjetado),
                RegrasFinanceiras.FormatarCentavos(Math.Max(0, saldoSeguro)),
                RegrasFinanceiras.FormatarCentavos(receitasPrev),
                RegrasFinanceiras.FormatarCentavos(compAberto));
        }).ToArray();

        return new ProjecaoDTO(RegrasFinanceiras.FormatarCentavos(saldoAtual), horizontes);
    }

    private static DateOnly ValidarMes(DateOnly mes) =>
        mes != default && mes.Day == 1 ? mes : throw ErroApi.Validacao("mes", "Informe o primeiro dia do mês (ex: 2026-11-01).");

    private static (string EscopoTipo, Guid DonoId) Escopo(Guid usuarioId, Guid? familiaId) =>
        familiaId is { } fid ? ("CASA", fid) : ("PESSOAL", usuarioId);

    private static string EscopoAuditoria(Guid usuarioId, Guid? familiaId) =>
        familiaId is { } fid ? $"familia:{fid}" : $"pessoal:{usuarioId}";

    private static MetaDTO MapearMeta(Meta m) => new(
        m.Id, m.Nome,
        RegrasFinanceiras.FormatarCentavos(m.AlvoCentavos),
        RegrasFinanceiras.FormatarCentavos(m.GuardadoCentavos),
        m.DataAlvo, m.Modalidade, m.Revisao);
}
