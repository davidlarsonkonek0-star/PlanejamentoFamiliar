using System.Numerics;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using Npgsql;

namespace BackendApi.Services;

public sealed class CarteiraService(
    BancoDados banco,
    CarteiraRepository carteira,
    CartaoRepository cartoes,
    AuditoriaRepository auditoria,
    FamiliaService familiaService,
    ComandoService comandos,
    TimeProvider relogio)
{
    public async Task<PaginaDTO<ContaDTO>> ListarContasAsync(Guid usuarioId, Guid? familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoLeituraAsync(fid, usuarioId, apenasAdmin: false, ct);

        var (tipo, dono) = Escopo(usuarioId, familiaId);
        var itens = (await carteira.ListarContasAsync(tipo, dono, offset, limit, ct)).Select(MapearConta).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<ContaDTO>> CriarContaAsync(Guid usuarioId, Guid? familiaId, Guid? chave, CriarContaDTO dto, CancellationToken ct = default)
    {
        var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");
        var tipoConta = dto.Tipo?.ToUpperInvariant();
        if (tipoConta is not ("CORRENTE" or "POUPANCA" or "CARTEIRA"))
            throw ErroApi.Validacao("tipo", "Informe CORRENTE, POUPANCA ou CARTEIRA.");

        var saldoInicial = string.IsNullOrWhiteSpace(dto.SaldoInicialCentavos)
            ? 0L
            : RegrasFinanceiras.Centavos(dto.SaldoInicialCentavos, "saldoInicialCentavos");

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "conta.criada", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var conta = new Conta(Guid.NewGuid(), escopoTipo, familiaId is null ? usuarioId : null, familiaId,
                nome, tipoConta, "BRL", saldoInicial, saldoInicial, false, 1);
            await carteira.InserirContaAsync(con, tx, conta, ct);
            return (MapearConta(conta), conta.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ContaDTO>> EditarContaAsync(Guid usuarioId, Guid? familiaId, Guid contaId, Guid? chave, AtualizarContaDTO dto, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "conta.editada", new { contaId, dto }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var atual = await carteira.BuscarContaAsync(con, tx, escopoTipo, donoId, contaId, ct)
                ?? throw ErroApi.NaoEncontrado("Conta não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            var atualizada = atual with
            {
                Nome = dto.Nome is null ? atual.Nome : RegrasFinanceiras.Texto(dto.Nome, "nome"),
                Arquivada = dto.Arquivada ?? atual.Arquivada,
                Revisao = atual.Revisao + 1
            };
            await carteira.AtualizarContaAsync(con, tx, atualizada, ct);
            return (MapearConta(atualizada), atualizada.Revisao);
        }, ct);
    }

    public async Task<PaginaDTO<LancamentoDTO>> ListarLancamentosAsync(Guid usuarioId, Guid? familiaId, FiltroLancamentoDTO filtro, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(filtro.Offset, filtro.Limit);
        if (filtro.De > filtro.Ate)
            throw ErroApi.Validacao("ate", "A data final deve ser igual ou posterior à inicial.");

        if (familiaId is { } fid)
            await familiaService.ExigirVinculoLeituraAsync(fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var itens = (await carteira.ListarLancamentosAsync(escopoTipo, donoId, filtro, ct))
            .Select(MapearLancamento).ToArray();
        return AuditoriaRepository.Paginar(itens, filtro.Offset, filtro.Limit);
    }

    public async Task<LancamentoDTO> DetalharLancamentoAsync(Guid usuarioId, Guid lancamentoId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var lanc = await carteira.BuscarLancamentoAsync(con, null, "PESSOAL", usuarioId, lancamentoId, ct)
            ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
        return MapearLancamento(lanc);
    }

    public Task<ResultadoComandoDTO<LancamentoDTO>> CriarLancamentoAsync(Guid usuarioId, Guid? familiaId, Guid? chave, CriarLancamentoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "lancamento.criado", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var lanc = await RegistrarLancamentoAsync(con, tx, usuarioId, familiaId, dto, ct);
            return (MapearLancamento(lanc), lanc.Revisao);
        }, ct);
    }

    internal async Task<Lancamento> RegistrarLancamentoAsync(NpgsqlConnection con, NpgsqlTransaction tx,
        Guid usuarioId, Guid? familiaId, CriarLancamentoDTO dto, CancellationToken ct)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var conta = await ExigirContaAtivaAsync(con, tx, escopoTipo, donoId, dto.ContaId, ct);
        RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, conta.Revisao);

        var natureza = dto.Natureza?.ToUpperInvariant() ?? "";
        var valor = ValidarValorNatureza(natureza, dto.ValorCentavos, dto.Motivo, dto.Efetivacao);

        if (dto.CategoriaId is { } catId)
        {
            var cat = await carteira.BuscarCategoriaAsync(con, tx, escopoTipo, donoId, catId, ct)
                ?? throw ErroApi.NaoEncontrado("Categoria não encontrada.");
            if (cat.Arquivada || cat.Natureza != natureza)
                throw ErroApi.Validacao("categoriaId", "A categoria deve estar ativa e ter a mesma natureza.");
        }

        var lanc = new Lancamento(
            Guid.NewGuid(), escopoTipo, familiaId is null ? usuarioId : null, familiaId,
            conta.Id, dto.CategoriaId, natureza, valor,
            RegrasFinanceiras.DataObrigatoria(dto.Competencia, "competencia"),
            dto.Efetivacao,
            RegrasFinanceiras.Observacao(dto.Observacao),
            RegrasFinanceiras.Observacao(dto.Motivo, "motivo"),
            usuarioId, null, false, 1);

        await PostarMovimentoAsync(con, tx, conta, lanc, ct);
        return lanc;
    }

    public Task<ResultadoComandoDTO<LancamentoDTO>> EditarLancamentoAsync(Guid usuarioId, Guid? familiaId, Guid id, Guid? chave, AtualizarLancamentoDTO dto, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "lancamento.editado", new { id, dto }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var atual = await carteira.BuscarLancamentoAsync(con, tx, escopoTipo, donoId, id, ct)
                ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
            if (atual.Excluido)
                throw ErroApi.Validacao("lancamento", "Restaure o lançamento antes de editar.");

            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            if (dto.TornarPrevisto && dto.Efetivacao is not null)
                throw ErroApi.Validacao("efetivacao", "Informe data de efetivação ou marque como previsto.");

            var novaEfetivacao = dto.TornarPrevisto ? null : (dto.Efetivacao ?? atual.Efetivacao);
            var novoValor = dto.ValorCentavos is null
                ? atual.ValorCentavos
                : ValidarValorNatureza(atual.Natureza, dto.ValorCentavos, atual.Motivo, novaEfetivacao);

            if (atual.VinculoOperacaoId is not null &&
                (novoValor != atual.ValorCentavos || (dto.Competencia is { } c && c != atual.Competencia) || novaEfetivacao != atual.Efetivacao))
            {
                throw ErroApi.Validacao("lancamento", "Altere valores ou datas pela operação de origem.");
            }

            var revisado = atual with
            {
                ValorCentavos = novoValor,
                Competencia = dto.Competencia ?? atual.Competencia,
                Efetivacao = novaEfetivacao,
                Observacao = dto.Observacao is null ? atual.Observacao : RegrasFinanceiras.Observacao(dto.Observacao),
                Revisao = atual.Revisao + 1
            };

            var delta = DeltaLancamento(revisado) - DeltaLancamento(atual);
            if (delta != 0)
            {
                var conta = await carteira.BuscarContaAsync(con, tx, escopoTipo, donoId, atual.ContaId, ct) ?? throw ErroApi.NaoEncontrado();
                var contaAtualizada = AplicarDeltaConta(conta, delta);
                await carteira.AtualizarContaAsync(con, tx, contaAtualizada, ct);
            }

            await carteira.AtualizarLancamentoAsync(con, tx, revisado, ct);
            return (MapearLancamento(revisado), revisado.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<LancamentoDTO>> AlterarLixeiraAsync(
        Guid usuarioId, Guid? familiaId, Guid id, Guid? chave, StatusLancamentoDTO dto, bool restaurar, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var acao = restaurar ? "lancamento.restaurado" : "lancamento.excluido";
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, acao, new { id, dto }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var atual = await carteira.BuscarLancamentoAsync(con, tx, escopoTipo, donoId, id, ct)
                ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);
            if (atual.VinculoOperacaoId is not null)
                throw ErroApi.Validacao("lancamento", "Lançamentos vinculados a outra operação não podem ir para a lixeira diretamente.");
            if (atual.Excluido == !restaurar)
                throw ErroApi.Validacao("lancamento", restaurar ? "O lançamento não está na lixeira." : "O lançamento já está na lixeira.");

            var motivo = RegrasFinanceiras.Texto(dto.Motivo, "motivo", 2000);
            var revisado = atual with { Excluido = !restaurar, Motivo = motivo, Revisao = atual.Revisao + 1 };

            var delta = DeltaLancamento(revisado) - DeltaLancamento(atual);
            if (delta != 0)
            {
                var conta = await carteira.BuscarContaAsync(con, tx, escopoTipo, donoId, atual.ContaId, ct) ?? throw ErroApi.NaoEncontrado();
                await carteira.AtualizarContaAsync(con, tx, AplicarDeltaConta(conta, delta), ct);
            }

            await carteira.AtualizarLancamentoAsync(con, tx, revisado, ct);
            return (MapearLancamento(revisado), revisado.Revisao);
        }, ct);
    }

    public async Task<PreviaTransferenciaDTO> PreviaTransferenciaAsync(Guid usuarioId, Guid? familiaId, PreviaTransferenciaInputDTO dto, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoAsync(con, null, fid, usuarioId, apenasAdmin: true, ct);

        if (dto.OrigemId == dto.DestinoId)
            throw ErroApi.Validacao("destinoId", "A conta de destino deve ser diferente da origem.");

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var origem = await ExigirContaAtivaAsync(con, null, escopoTipo, donoId, dto.OrigemId, ct);
        var destino = await ExigirContaAtivaAsync(con, null, escopoTipo, donoId, dto.DestinoId, ct);

        var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
        var taxa = string.IsNullOrWhiteSpace(dto.TaxaCentavos) ? 0L : RegrasFinanceiras.Centavos(dto.TaxaCentavos, "taxaCentavos");
        if (taxa < 0)
            throw ErroApi.Validacao("taxaCentavos", "A taxa não pode ser negativa.");

        var debito = RegrasFinanceiras.SomarSeguro(valor, taxa);
        return new PreviaTransferenciaDTO(
            RegrasFinanceiras.FormatarCentavos(valor),
            RegrasFinanceiras.FormatarCentavos(taxa),
            RegrasFinanceiras.FormatarCentavos(debito),
            origem.Revisao,
            destino.Revisao);
    }

    public Task<ResultadoComandoDTO<TransferenciaDTO>> TransferirAsync(Guid usuarioId, Guid? familiaId, Guid? chave, ExecutarTransferenciaDTO dto, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "transferencia.executada", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            return await AplicarTransferenciaInternaAsync(con, tx, escopoTipo, donoId, usuarioId, familiaId, dto, ct);
        }, ct);
    }

    public async Task<(TransferenciaDTO Transferencia, long Versao)> AplicarTransferenciaInternaAsync(
        NpgsqlConnection con, NpgsqlTransaction tx, string escopoTipo, Guid donoId, Guid usuarioId, Guid? familiaId, ExecutarTransferenciaDTO dto, CancellationToken ct)
    {
        if (dto.OrigemId == dto.DestinoId)
            throw ErroApi.Validacao("destinoId", "A conta de destino deve ser diferente da origem.");

        var origem = await ExigirContaAtivaAsync(con, tx, escopoTipo, donoId, dto.OrigemId, ct);
        var destino = await ExigirContaAtivaAsync(con, tx, escopoTipo, donoId, dto.DestinoId, ct);
        RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, origem.Revisao);
        RegrasFinanceiras.VerificarRevisaoOpcional(dto.DestinoRevision, destino.Revisao);

        var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
        var taxa = string.IsNullOrWhiteSpace(dto.TaxaCentavos) ? 0L : RegrasFinanceiras.Centavos(dto.TaxaCentavos, "taxaCentavos");
        if (taxa < 0)
            throw ErroApi.Validacao("taxaCentavos", "A taxa não pode ser negativa.");

        var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
        var opId = Guid.NewGuid();
        var uid = familiaId is null ? usuarioId : (Guid?)null;

        var lancs = new List<Lancamento>
        {
            new(Guid.NewGuid(), escopoTipo, uid, familiaId, origem.Id, null, "TRANSFERENCIA_SAIDA", valor, data, data, null, null, usuarioId, opId, false, 1),
            new(Guid.NewGuid(), escopoTipo, uid, familiaId, destino.Id, null, "TRANSFERENCIA_ENTRADA", valor, data, data, null, null, usuarioId, opId, false, 1)
        };
        if (taxa > 0)
            lancs.Add(new(Guid.NewGuid(), escopoTipo, uid, familiaId, origem.Id, null, "TAXA_TRANSFERENCIA", taxa, data, data, null, null, usuarioId, opId, false, 1));

        var debitoOrigem = RegrasFinanceiras.SomarSeguro(valor, taxa);
        var novaOrigem = AplicarDeltaConta(origem, RegrasFinanceiras.NegarSeguro(debitoOrigem));
        var novoDestino = AplicarDeltaConta(destino, valor);

        await carteira.AtualizarContaAsync(con, tx, novaOrigem, ct);
        await carteira.AtualizarContaAsync(con, tx, novoDestino, ct);
        foreach (var l in lancs)
            await carteira.InserirLancamentoAsync(con, tx, l, ct);

        var previa = new PreviaTransferenciaDTO(
            RegrasFinanceiras.FormatarCentavos(valor),
            RegrasFinanceiras.FormatarCentavos(taxa),
            RegrasFinanceiras.FormatarCentavos(debitoOrigem),
            novaOrigem.Revisao,
            novoDestino.Revisao);

        return (new TransferenciaDTO(opId, previa, lancs.Select(MapearLancamento).ToArray()), novaOrigem.Revisao);
    }

    // --- Categorias ---
    public async Task<PaginaDTO<CategoriaDTO>> ListarCategoriasAsync(Guid usuarioId, Guid? familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoLeituraAsync(fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var itens = (await carteira.ListarCategoriasAsync(escopoTipo, donoId, offset, limit, ct))
            .Select(c => new CategoriaDTO(c.Id, c.Nome, c.Natureza, c.Arquivada, c.Revisao)).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<CategoriaDTO>> CriarCategoriaAsync(Guid usuarioId, Guid? familiaId, Guid? chave, CriarCategoriaDTO dto, CancellationToken ct = default)
    {
        var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");
        var natureza = dto.Natureza?.ToUpperInvariant();
        if (natureza is not ("RECEITA" or "DESPESA"))
            throw ErroApi.Validacao("natureza", "Informe RECEITA ou DESPESA.");

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "categoria.criada", dto, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var cat = new Categoria(Guid.NewGuid(), escopoTipo, familiaId is null ? usuarioId : null, familiaId, nome, natureza, false, 1);
            await carteira.InserirCategoriaAsync(con, tx, cat, ct);
            return (new CategoriaDTO(cat.Id, cat.Nome, cat.Natureza, cat.Arquivada, cat.Revisao), cat.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<CategoriaDTO>> EditarCategoriaAsync(Guid usuarioId, Guid? familiaId, Guid categoriaId, Guid? chave, AtualizarCategoriaDTO dto, CancellationToken ct = default)
    {
        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        return comandos.ExecutarAsync(usuarioId, EscopoAuditoria(usuarioId, familiaId), chave, "categoria.editada", new { categoriaId, dto }, async (con, tx) =>
        {
            if (familiaId is { } fid)
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: true, ct);

            var atual = await carteira.BuscarCategoriaAsync(con, tx, escopoTipo, donoId, categoriaId, ct)
                ?? throw ErroApi.NaoEncontrado("Categoria não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            var atualizada = atual with
            {
                Nome = dto.Nome is null ? atual.Nome : RegrasFinanceiras.Texto(dto.Nome, "nome"),
                Arquivada = dto.Arquivada ?? atual.Arquivada,
                Revisao = atual.Revisao + 1
            };
            await carteira.AtualizarCategoriaAsync(con, tx, atualizada, ct);
            return (new CategoriaDTO(atualizada.Id, atualizada.Nome, atualizada.Natureza, atualizada.Arquivada, atualizada.Revisao), atualizada.Revisao);
        }, ct);
    }

    // --- Comentarios ---
    public async Task<PaginaDTO<ComentarioDTO>> ListarComentariosAsync(Guid usuarioId, Guid lancamentoId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        var lanc = await carteira.BuscarLancamentoPorIdAsync(con, null, lancamentoId, ct)
            ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
        await AutorizarAcessoLancamentoAsync(con, null, usuarioId, lanc, ct);

        var itens = (await carteira.ListarComentariosAsync(lancamentoId, offset, limit, ct))
            .Select(c => new ComentarioDTO(c.Id, c.LancamentoId, c.AutorId, c.Instante, c.Texto, c.EditadoEm)).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<ComentarioDTO>> ComentarAsync(Guid usuarioId, Guid lancamentoId, Guid? chave, CriarComentarioDTO dto, CancellationToken ct = default)
    {
        var texto = RegrasFinanceiras.Texto(dto.Texto, "texto", 2000);
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "lancamento.comentario", new { lancamentoId, texto }, async (con, tx) =>
        {
            var lanc = await carteira.BuscarLancamentoPorIdAsync(con, tx, lancamentoId, ct)
                ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
            await AutorizarAcessoLancamentoAsync(con, tx, usuarioId, lanc, ct);

            var comentario = new ComentarioLancamento(Guid.NewGuid(), lancamentoId, usuarioId, texto, relogio.GetUtcNow());
            await carteira.InserirComentarioAsync(con, tx, comentario, ct);
            return (new ComentarioDTO(comentario.Id, comentario.LancamentoId, comentario.AutorId, comentario.Instante, comentario.Texto), 1L);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ComentarioDTO>> EditarComentarioAsync(Guid usuarioId, Guid lancamentoId,
        Guid comentarioId, Guid? chave, CriarComentarioDTO dto, CancellationToken ct)
    {
        var texto = RegrasFinanceiras.Texto(dto.Texto, "texto", 2000);
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "comentario.editado", new { lancamentoId, comentarioId, texto }, async (con, tx) =>
        {
            var lanc = await carteira.BuscarLancamentoPorIdAsync(con, tx, lancamentoId, ct)
                ?? throw ErroApi.NaoEncontrado("Lançamento não encontrado.");
            await AutorizarAcessoLancamentoAsync(con, tx, usuarioId, lanc, ct);
            var agora = relogio.GetUtcNow();
            var instante = await carteira.EditarComentarioAsync(con, tx, lancamentoId, comentarioId, usuarioId, texto, agora, ct)
                ?? throw ErroApi.NaoEncontrado("Comentário do usuário não encontrado.");
            return (new ComentarioDTO(comentarioId, lancamentoId, usuarioId, instante, texto, agora), 1L);
        }, ct);
    }

    // --- Relatorio e Auditoria ---
    public async Task<RelatorioDTO> GerarRelatorioAsync(Guid usuarioId, Guid? familiaId, string criterio, DateOnly de, DateOnly ate, CancellationToken ct = default)
    {
        var crit = criterio?.ToUpperInvariant();
        if (crit is not ("COMPETENCIA" or "CAIXA"))
            throw ErroApi.Validacao("criterio", "Informe COMPETENCIA ou CAIXA.");
        if (de == default || ate == default || de > ate)
            throw ErroApi.Validacao("ate", "Informe um intervalo de datas válido.");

        await using var con = await banco.AbrirConexaoAsync(ct);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoAsync(con, null, fid, usuarioId, apenasAdmin: false, ct);

        var (escopoTipo, donoId) = Escopo(usuarioId, familiaId);
        var movs = await carteira.ListarLancamentosPeriodoAsync(con, null, escopoTipo, donoId, ct);

        BigInteger receitas = 0, despesas = 0, taxas = 0, ajustes = 0, reembRec = 0, reembPagos = 0, fatPrin = 0, fatEnc = 0;

        foreach (var m in movs)
        {
            var dataRef = crit == "CAIXA" ? m.Efetivacao : m.Competencia;
            if (dataRef is null || dataRef < de || dataRef > ate)
                continue;

            switch (m.Natureza)
            {
                case "RECEITA": receitas += m.ValorCentavos; break;
                case "DESPESA":
                case "PAGAMENTO_CASA": despesas += m.ValorCentavos; break;
                case "TAXA_TRANSFERENCIA": taxas += m.ValorCentavos; break;
                case "AJUSTE": ajustes += m.ValorCentavos; break;
                case "REEMBOLSO_ENTRADA": reembRec += m.ValorCentavos; break;
                case "REEMBOLSO_SAIDA": reembPagos += m.ValorCentavos; break;
                case "FATURA_PRINCIPAL": fatPrin += m.ValorCentavos; break;
                case "FATURA_ENCARGOS": fatEnc += m.ValorCentavos; break;
            }
        }

        if (familiaId is null && crit == "COMPETENCIA")
        {
            var compras = await cartoes.ListarComprasPorUsuarioAsync(con, null, usuarioId, ct);
            foreach (var c in compras.Where(c => c.DataCompra >= de && c.DataCompra <= ate))
                despesas += c.PrincipalCentavos;

            var eventos = await cartoes.ListarEventosPorUsuarioAsync(con, null, usuarioId, ct);
            foreach (var e in eventos.Where(e => e.DataEvento >= de && e.DataEvento <= ate))
            {
                if (e.Tipo == "ESTORNO") despesas -= e.PrincipalCentavos;
                if (e.Tipo == "ENCARGO") fatEnc += e.EncargosCentavos;
            }
        }

        var saidaCaixa = despesas + taxas + fatPrin + fatEnc - reembRec;
        decimal? poupanca = receitas > 0
            ? Math.Round((decimal)(receitas - saidaCaixa) * 100m / (decimal)receitas, 2, MidpointRounding.AwayFromZero)
            : null;

        return new RelatorioDTO(
            crit, de, ate,
            receitas.ToString(), despesas.ToString(), taxas.ToString(), ajustes.ToString(),
            reembRec.ToString(), reembPagos.ToString(), fatPrin.ToString(), fatEnc.ToString(), poupanca);
    }

    public async Task<PaginaDTO<AuditoriaDTO>> ListarAuditoriaAsync(Guid usuarioId, Guid? familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        if (familiaId is { } fid)
            await familiaService.ExigirVinculoLeituraAsync(fid, usuarioId, apenasAdmin: true, ct);

        var escopo = EscopoAuditoria(usuarioId, familiaId);
        var itens = (await auditoria.ListarPorEscopoAsync(escopo, offset, limit, ct))
            .Select(a => new AuditoriaDTO(a.Id, a.Escopo, a.UsuarioId, a.Acao, a.DetalhesJson, a.OcorridoEm)).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    // --- Helpers compartilhados ---
    public async Task<Conta> ExigirContaAtivaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, Guid contaId, CancellationToken ct)
    {
        var conta = await carteira.BuscarContaAsync(con, tx, escopoTipo, donoId, contaId, ct)
            ?? throw ErroApi.NaoEncontrado("Conta não encontrada.");
        if (conta.Arquivada)
            throw ErroApi.Validacao("contaId", "Esta conta está arquivada.");
        return conta;
    }

    public async Task<Conta> PostarMovimentoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Conta conta, Lancamento lanc, CancellationToken ct)
    {
        var delta = DeltaLancamento(lanc);
        var atualizada = AplicarDeltaConta(conta, delta);
        await carteira.AtualizarContaAsync(con, tx, atualizada, ct);
        await carteira.InserirLancamentoAsync(con, tx, lanc, ct);
        return atualizada;
    }

    public static Conta AplicarDeltaConta(Conta conta, long delta)
    {
        if (delta == 0) return conta;
        var novoSaldo = RegrasFinanceiras.SomarSeguro(conta.SaldoCentavos, delta);
        return conta with { SaldoCentavos = novoSaldo, Revisao = conta.Revisao + 1 };
    }

    public static long DeltaLancamento(Lancamento l)
    {
        if (l.Excluido || l.Efetivacao is null) return 0;
        return l.Natureza switch
        {
            "RECEITA" or "TRANSFERENCIA_ENTRADA" or "REEMBOLSO_ENTRADA" or "AJUSTE" => l.ValorCentavos,
            _ => RegrasFinanceiras.NegarSeguro(l.ValorCentavos)
        };
    }

    public static ContaDTO MapearConta(Conta c) => new(
        c.Id, c.Nome, c.Tipo, c.Moeda,
        RegrasFinanceiras.FormatarCentavos(c.SaldoInicialCentavos),
        RegrasFinanceiras.FormatarCentavos(c.SaldoCentavos),
        c.SaldoCentavos < 0, c.Arquivada, c.Revisao);

    public static LancamentoDTO MapearLancamento(Lancamento l) => new(
        l.Id, l.ContaId, l.Natureza, RegrasFinanceiras.FormatarCentavos(l.ValorCentavos),
        l.Competencia, l.Efetivacao, l.CategoriaId, l.Observacao, l.Motivo,
        l.AutorId, l.VinculoOperacaoId, l.Excluido, l.Revisao);

    private static (string EscopoTipo, Guid DonoId) Escopo(Guid usuarioId, Guid? familiaId) =>
        familiaId is { } fid ? ("CASA", fid) : ("PESSOAL", usuarioId);

    private static string EscopoAuditoria(Guid usuarioId, Guid? familiaId) =>
        familiaId is { } fid ? $"familia:{fid}" : $"pessoal:{usuarioId}";

    private static long ValidarValorNatureza(string natureza, string valorTexto, string? motivo, DateOnly? efetivacao)
    {
        if (natureza == "AJUSTE")
        {
            if (efetivacao is null)
                throw ErroApi.Validacao("efetivacao", "Ajustes exigem data de efetivação.");
            _ = RegrasFinanceiras.Texto(motivo, "motivo", 2000);
            var delta = RegrasFinanceiras.Centavos(valorTexto, "valorCentavos");
            if (delta == 0)
                throw ErroApi.Validacao("valorCentavos", "O ajuste não pode ser zero.");
            return delta;
        }

        if (natureza is not ("RECEITA" or "DESPESA"))
            throw ErroApi.Validacao("natureza", "Informe RECEITA, DESPESA ou AJUSTE.");
        return RegrasFinanceiras.CentavosPositivo(valorTexto, "valorCentavos");
    }

    private async Task AutorizarAcessoLancamentoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, Lancamento lanc, CancellationToken ct)
    {
        if (lanc.EscopoTipo == "PESSOAL")
        {
            if (lanc.UsuarioId != usuarioId)
                throw ErroApi.SemPermissao();
        }
        else if (lanc.FamiliaId is { } fid)
        {
            await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: false, ct);
        }
    }
}
