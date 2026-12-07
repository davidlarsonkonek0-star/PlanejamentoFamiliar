using System.Text.Json;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using Npgsql;

namespace BackendApi.Services;

public sealed class CartaoService(
    BancoDados banco,
    CartaoRepository cartoes,
    CarteiraRepository carteira,
    FamiliaService familiaService,
    ComandoService comandos,
    TimeProvider relogio,
    IConfiguration configuracao)
{
    private readonly TimeZoneInfo fuso = TimeZoneInfo.FindSystemTimeZoneById(
        configuracao["Carteira:FusoHorarioPadrao"] ?? "America/Sao_Paulo");

    public async Task<PaginaDTO<CartaoDTO>> ListarCartoesAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var itens = (await cartoes.ListarCartoesAsync(usuarioId, offset, limit, ct)).Select(MapearCartao).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<CartaoDTO>> CriarCartaoAsync(Guid usuarioId, Guid? chave, CriarCartaoDTO dto, CancellationToken ct = default)
    {
        if (dto.DiaFechamento is < 1 or > 31 || dto.DiaVencimento is < 1 or > 31)
            throw ErroApi.Validacao("ciclo", "Informe dias de fechamento e vencimento entre 1 e 31.");

        var limite = RegrasFinanceiras.CentavosPositivo(dto.LimiteCentavos, "limiteCentavos");
        var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");

        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "cartao.criado", dto, async (con, tx) =>
        {
            var cartao = new Cartao(Guid.NewGuid(), usuarioId, nome, limite, 0, dto.DiaFechamento, dto.DiaVencimento, 1);
            await cartoes.InserirCartaoAsync(con, tx, cartao, ct);
            return (MapearCartao(cartao), cartao.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<CartaoDTO>> ArquivarAsync(Guid usuarioId, Guid cartaoId, Guid? chave, long? revisao, CancellationToken ct)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "cartao.arquivado", new { cartaoId, revisao }, async (con, tx) =>
        {
            var cartao = await cartoes.BuscarCartaoAsync(con, tx, usuarioId, cartaoId, ct)
                ?? throw ErroApi.NaoEncontrado("Cartão não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(revisao, cartao.Revisao);
            if (cartao.Arquivado) return (MapearCartao(cartao), cartao.Revisao);
            var atualizado = cartao with { Arquivado = true, Revisao = cartao.Revisao + 1 };
            await cartoes.AtualizarCartaoAsync(con, tx, atualizado, ct);
            return (MapearCartao(atualizado), atualizado.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ResultadoCompraCartaoDTO>> ComprarAsync(Guid usuarioId, Guid cartaoId, Guid? chave, CompraCartaoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "cartao.compra", new { cartaoId, dto }, async (con, tx) =>
        {
            var cartao = await cartoes.BuscarCartaoAsync(con, tx, usuarioId, cartaoId, ct)
                ?? throw ErroApi.NaoEncontrado("Cartão não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, cartao.Revisao);
            if (cartao.Arquivado) throw ErroApi.Conflito("CARTAO_ARQUIVADO", "O cartão está arquivado.");

            var total = RegrasFinanceiras.CentavosPositivo(dto.PrincipalCentavos, "principalCentavos");
            if (total > cartao.LimiteCentavos - cartao.EmAbertoCentavos)
                throw ErroApi.Validacao("principalCentavos", "A compra excede o limite disponível do cartão.");
            if (dto.Parcelas is < 1 or > 48 || total < dto.Parcelas)
                throw ErroApi.Validacao("parcelas", "Informe entre 1 e 48 parcelas com pelo menos 1 centavo cada.");

            if (dto.FamiliaId is { } fid)
            {
                await familiaService.ExigirVinculoAsync(con, tx, fid, usuarioId, apenasAdmin: false, ct);
                if (dto.ClassificacaoCasa is not ("CONTRIBUICAO" or "REEMBOLSAVEL"))
                    throw ErroApi.Validacao("classificacaoCasa", "Informe CONTRIBUICAO ou REEMBOLSAVEL.");
            }

            var dataCompra = RegrasFinanceiras.DataObrigatoria(dto.DataCompra, "dataCompra");
            var descricao = RegrasFinanceiras.Texto(dto.Descricao, "descricao");
            var compra = new CompraCartao(Guid.NewGuid(), cartao.Id, usuarioId, descricao, total, dataCompra, dto.Parcelas, dto.FamiliaId, dto.ClassificacaoCasa);
            await cartoes.InserirCompraAsync(con, tx, compra, ct);

            var mes = new DateOnly(dataCompra.Year, dataCompra.Month, 1);
            if (dataCompra >= NoDia(mes, cartao.DiaFechamento))
                mes = mes.AddMonths(1);

            var parcelas = new List<ParcelaCompraDTO>();
            for (var i = 0; i < dto.Parcelas; i++)
            {
                var mesCiclo = mes.AddMonths(i);
                var fech = NoDia(mesCiclo, cartao.DiaFechamento);
                var venc = NoDia(mesCiclo, cartao.DiaVencimento);
                if (venc <= fech)
                    venc = NoDia(mesCiclo.AddMonths(1), cartao.DiaVencimento);

                var fatura = await ObterOuCriarFaturaAsync(con, tx, cartao.Id, fech, venc, ct);
                if (fatura.SnapshotJson is not null)
                    throw ErroApi.Validacao("dataCompra", "A compra cai em uma fatura já fechada.");

                var valorParcela = total / dto.Parcelas + (i == dto.Parcelas - 1 ? total % dto.Parcelas : 0);
                var parcela = new ParcelaFatura(Guid.NewGuid(), fatura.Id, compra.Id, i + 1, descricao, valorParcela, 0, 0);
                await cartoes.InserirParcelaAsync(con, tx, parcela, ct);
                await cartoes.AtualizarFaturaAsync(con, tx, fatura with { Revisao = fatura.Revisao + 1 }, ct);

                parcelas.Add(new ParcelaCompraDTO(parcela.Id, fatura.Id, parcela.Numero, RegrasFinanceiras.FormatarCentavos(valorParcela), venc));
            }

            var cartaoAtualizado = cartao with { EmAbertoCentavos = cartao.EmAbertoCentavos + total, Revisao = cartao.Revisao + 1 };
            await cartoes.AtualizarCartaoAsync(con, tx, cartaoAtualizado, ct);

            var res = new ResultadoCompraCartaoDTO(compra.Id, cartao.Id, descricao, dataCompra, RegrasFinanceiras.FormatarCentavos(total), parcelas);
            return (res, cartaoAtualizado.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<IReadOnlyList<FaturaDTO>>> AlterarParcelasAsync(
        Guid usuarioId, Guid cartaoId, Guid compraId, Guid? chave, int primeira, string? valorNovo,
        string? motivo, long? revisao, bool cancelar, CancellationToken ct)
    {
        if (primeira < 1) throw ErroApi.Validacao("aPartirDaParcela", "Informe um número de parcela positivo.");
        var novoPrincipal = cancelar ? 0 : RegrasFinanceiras.CentavosPositivo(valorNovo ?? "", "valorPorParcelaCentavos");
        var descricao = cancelar ? RegrasFinanceiras.Texto(motivo, "motivo", 120) : null;
        var acao = cancelar ? "cartao.parcelas.canceladas" : "cartao.parcelas.editadas";
        return comandos.ExecutarAsync<IReadOnlyList<FaturaDTO>>(usuarioId, $"pessoal:{usuarioId}", chave, acao,
            new { cartaoId, compraId, primeira, novoPrincipal, descricao, revisao }, async (con, tx) =>
        {
            var cartao = await cartoes.BuscarCartaoAsync(con, tx, usuarioId, cartaoId, ct)
                ?? throw ErroApi.NaoEncontrado("Cartão não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(revisao, cartao.Revisao);
            var parcelas = await cartoes.ListarParcelasCompraAsync(con, tx, cartaoId, compraId, primeira, ct);
            if (parcelas.Count == 0) throw ErroApi.NaoEncontrado("Parcelas da compra não encontradas.");

            var faturas = new Dictionary<Guid, Fatura>();
            var hoje = DateOnly.FromDateTime(relogio.GetUtcNow().UtcDateTime);
            long delta = 0;
            foreach (var parcela in parcelas)
            {
                var saldo = parcela.PrincipalCentavos - parcela.PagoCentavos - parcela.EstornadoCentavos;
                if (saldo <= 0 && cancelar) continue;
                if (!faturas.TryGetValue(parcela.FaturaId, out var fatura))
                {
                    fatura = await cartoes.BuscarFaturaDoUsuarioAsync(con, tx, usuarioId, parcela.FaturaId, ct)
                        ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
                }

                if (!cancelar && (fatura.SnapshotJson is not null || fatura.Fechamento < hoje ||
                    parcela.PagoCentavos != 0 || parcela.EstornadoCentavos != 0))
                    throw ErroApi.Conflito("PARCELA_INALTERAVEL", "Escolha apenas parcelas futuras em faturas abertas e sem eventos.");

                if (cancelar)
                {
                    await cartoes.AtualizarParcelaAsync(con, tx, parcela with { EstornadoCentavos = parcela.EstornadoCentavos + saldo }, ct);
                    var evento = new EventoFatura(Guid.NewGuid(), fatura.Id, parcela.Id, "ESTORNO", descricao, saldo, 0, hoje, null);
                    await cartoes.InserirEventoFaturaAsync(con, tx, evento, ct);
                    delta = RegrasFinanceiras.SomarSeguro(delta, -saldo);
                }
                else
                {
                    delta = RegrasFinanceiras.SomarSeguro(delta, novoPrincipal - parcela.PrincipalCentavos);
                    await cartoes.AtualizarParcelaAsync(con, tx, parcela with { PrincipalCentavos = novoPrincipal }, ct);
                }
                faturas[fatura.Id] = fatura;
            }

            if (faturas.Count == 0)
                throw ErroApi.Conflito("SEM_SALDO_PARCELAS", "As parcelas selecionadas não possuem saldo em aberto.");
            var novoAberto = RegrasFinanceiras.SomarSeguro(cartao.EmAbertoCentavos, delta);
            if (novoAberto < 0 || novoAberto > cartao.LimiteCentavos)
                throw ErroApi.Validacao("valorPorParcelaCentavos", "O ajuste excede o limite ou o saldo aberto do cartão.");

            var atualizado = cartao with { Revisao = cartao.Revisao + 1, EmAbertoCentavos = novoAberto };
            await cartoes.AtualizarCartaoAsync(con, tx, atualizado, ct);
            var resposta = new List<FaturaDTO>();
            foreach (var fatura in faturas.Values)
            {
                var nova = fatura with { Revisao = fatura.Revisao + 1 };
                await cartoes.AtualizarFaturaAsync(con, tx, nova, ct);
                resposta.Add(await MontarFaturaDTOAsync(con, tx, nova, ct));
            }
            return (resposta, atualizado.Revisao);
        }, ct);
    }

    public async Task<PaginaDTO<FaturaDTO>> ListarFaturasAsync(Guid usuarioId, Guid cartaoId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        _ = await cartoes.BuscarCartaoAsync(con, null, usuarioId, cartaoId, ct) ?? throw ErroApi.NaoEncontrado("Cartão não encontrado.");

        var faturas = await cartoes.ListarFaturasCartaoAsync(cartaoId, offset, limit, ct);
        var views = new List<FaturaDTO>(faturas.Count);
        foreach (var f in faturas)
            views.Add(await MontarFaturaDTOAsync(con, null, f, ct));

        return AuditoriaRepository.Paginar(views, offset, limit);
    }

    public async Task<FaturaDTO> DetalharFaturaAsync(Guid usuarioId, Guid faturaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var f = await cartoes.BuscarFaturaDoUsuarioAsync(con, null, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
        return await MontarFaturaDTOAsync(con, null, f, ct);
    }

    public async Task<PaginaDTO<EventoFaturaDTO>> ListarEventosFaturaAsync(Guid usuarioId, Guid faturaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        _ = await cartoes.BuscarFaturaDoUsuarioAsync(con, null, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");

        var eventos = await cartoes.ListarEventosFaturaAsync(faturaId, offset, limit, ct);
        var views = eventos.Select(MapearEvento).ToArray();
        return AuditoriaRepository.Paginar(views, offset, limit);
    }

    public Task<ResultadoComandoDTO<FaturaDTO>> FecharFaturaAsync(Guid usuarioId, Guid faturaId, Guid? chave, FecharFaturaDTO? dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "fatura.fechada", new { faturaId }, async (con, tx) =>
        {
            var fatura = await cartoes.BuscarFaturaDoUsuarioAsync(con, tx, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto?.ExpectedRevision, fatura.Revisao);

            var hoje = DateOnly.FromDateTime(TimeZoneInfo.ConvertTime(relogio.GetUtcNow(), fuso).DateTime);
            if (fatura.SnapshotJson is not null || fatura.Fechamento > hoje)
                throw ErroApi.Validacao("fatura", "Só é possível fechar uma fatura aberta cujo fechamento já foi alcançado.");

            var parcelas = await cartoes.ListarParcelasFaturaAsync(con, tx, faturaId, ct);
            var principalAberto = parcelas.Sum(p => Math.Max(0, p.PrincipalCentavos - p.PagoCentavos - p.EstornadoCentavos));
            var encargosAberto = Math.Max(0, fatura.EncargosCentavos - fatura.EncargosPagosCentavos);

            var snapshot = new SnapshotFaturaDTO(
                fatura.Id, fatura.Fechamento, fatura.Vencimento,
                RegrasFinanceiras.FormatarCentavos(principalAberto),
                RegrasFinanceiras.FormatarCentavos(encargosAberto),
                parcelas.Select(MapearItem).ToArray());

            var snapJson = JsonSerializer.Serialize(snapshot, RegrasFinanceiras.OpcoesJson);
            var atualizada = fatura with
            {
                SnapshotJson = snapJson,
                SnapshotHash = RegrasFinanceiras.GerarHashSha256(snapJson),
                Revisao = fatura.Revisao + 1
            };
            await cartoes.AtualizarFaturaAsync(con, tx, atualizada, ct);
            return (await MontarFaturaDTOAsync(con, tx, atualizada, ct), atualizada.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ResultadoEventoFaturaDTO>> LancarEncargoAsync(Guid usuarioId, Guid faturaId, Guid? chave, EncargoFaturaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "fatura.encargo", new { faturaId, dto }, async (con, tx) =>
        {
            var fatura = await cartoes.BuscarFaturaDoUsuarioAsync(con, tx, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fatura.Revisao);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            var evento = new EventoFatura(Guid.NewGuid(), fatura.Id, null, "ENCARGO", RegrasFinanceiras.Texto(dto.Descricao, "descricao"), 0, valor, data, null);
            await cartoes.InserirEventoFaturaAsync(con, tx, evento, ct);

            var atualizada = fatura with { EncargosCentavos = RegrasFinanceiras.SomarSeguro(fatura.EncargosCentavos, valor), Revisao = fatura.Revisao + 1 };
            await cartoes.AtualizarFaturaAsync(con, tx, atualizada, ct);

            var faturaView = await MontarFaturaDTOAsync(con, tx, atualizada, ct);
            return (new ResultadoEventoFaturaDTO(MapearEvento(evento), faturaView), atualizada.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ResultadoEventoFaturaDTO>> EstornarParcelaAsync(Guid usuarioId, Guid faturaId, Guid? chave, EstornoFaturaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "fatura.estorno", new { faturaId, dto }, async (con, tx) =>
        {
            var fatura = await cartoes.BuscarFaturaDoUsuarioAsync(con, tx, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fatura.Revisao);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var parcelas = await cartoes.ListarParcelasFaturaAsync(con, tx, fatura.Id, ct);
            var parcela = parcelas.FirstOrDefault(p => p.Id == dto.ParcelaId) ?? throw ErroApi.NaoEncontrado("Parcela não encontrada na fatura.");
            var abertoParcela = parcela.PrincipalCentavos - parcela.PagoCentavos - parcela.EstornadoCentavos;
            if (valor > abertoParcela)
                throw ErroApi.Validacao("valorCentavos", "O estorno excede o principal em aberto da parcela.");

            var parcelaAtualizada = parcela with { EstornadoCentavos = parcela.EstornadoCentavos + valor };
            await cartoes.AtualizarParcelaAsync(con, tx, parcelaAtualizada, ct);

            var cartao = await cartoes.BuscarCartaoAsync(con, tx, usuarioId, fatura.CartaoId, ct) ?? throw ErroApi.NaoEncontrado();
            await cartoes.AtualizarCartaoAsync(con, tx, cartao with { EmAbertoCentavos = Math.Max(0, cartao.EmAbertoCentavos - valor), Revisao = cartao.Revisao + 1 }, ct);

            var motivo = RegrasFinanceiras.Texto(dto.Motivo, "motivo", 2000);
            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            var evento = new EventoFatura(Guid.NewGuid(), fatura.Id, parcela.Id, "ESTORNO", motivo, valor, 0, data, null);
            await cartoes.InserirEventoFaturaAsync(con, tx, evento, ct);

            var atualizada = fatura with { Revisao = fatura.Revisao + 1 };
            await cartoes.AtualizarFaturaAsync(con, tx, atualizada, ct);

            return (new ResultadoEventoFaturaDTO(MapearEvento(evento), await MontarFaturaDTOAsync(con, tx, atualizada, ct)), atualizada.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ResultadoEventoFaturaDTO>> PagarFaturaAsync(Guid usuarioId, Guid faturaId, Guid? chave, PagarFaturaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "fatura.pagamento", new { faturaId, dto }, async (con, tx) =>
        {
            var fatura = await cartoes.BuscarFaturaDoUsuarioAsync(con, tx, usuarioId, faturaId, ct) ?? throw ErroApi.NaoEncontrado("Fatura não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fatura.Revisao);

            var conta = await carteira.BuscarContaAsync(con, tx, "PESSOAL", usuarioId, dto.ContaId, ct) ?? throw ErroApi.NaoEncontrado("Conta não encontrada.");
            if (conta.Arquivada) throw ErroApi.Validacao("contaId", "Conta arquivada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ContaRevision, conta.Revisao);

            var principal = RegrasFinanceiras.Centavos(dto.PrincipalCentavos, "principalCentavos");
            var encargos = string.IsNullOrWhiteSpace(dto.EncargosCentavos) ? 0L : RegrasFinanceiras.Centavos(dto.EncargosCentavos, "encargosCentavos");
            if (principal < 0 || encargos < 0 || (principal == 0 && encargos == 0))
                throw ErroApi.Validacao("principalCentavos", "Informe valores positivos para principal e/ou encargos.");

            var parcelas = (await cartoes.ListarParcelasFaturaAsync(con, tx, fatura.Id, ct)).ToList();
            var principalAberto = parcelas.Sum(p => Math.Max(0, p.PrincipalCentavos - p.PagoCentavos - p.EstornadoCentavos));
            var encargosAberto = Math.Max(0, fatura.EncargosCentavos - fatura.EncargosPagosCentavos);

            if (principal > principalAberto)
                throw ErroApi.Validacao("principalCentavos", "O principal pago excede o principal em aberto da fatura.");
            if (encargos > encargosAberto)
                throw ErroApi.Validacao("encargosCentavos", "Os encargos pagos excedem os encargos em aberto da fatura.");

            var alocacoes = DistribuirPagamentoParcelas(parcelas, principal, dto.Alocacoes);
            foreach (var aloc in alocacoes)
            {
                var idx = parcelas.FindIndex(p => p.Id == aloc.ParcelaId);
                var p = parcelas[idx];
                var q = RegrasFinanceiras.CentavosPositivo(aloc.PrincipalCentavos, "alocacoes");
                parcelas[idx] = p with { PagoCentavos = p.PagoCentavos + q };
                await cartoes.AtualizarParcelaAsync(con, tx, parcelas[idx], ct);
            }

            if (principal > 0)
            {
                var cartao = await cartoes.BuscarCartaoAsync(con, tx, usuarioId, fatura.CartaoId, ct) ?? throw ErroApi.NaoEncontrado();
                await cartoes.AtualizarCartaoAsync(con, tx, cartao with { EmAbertoCentavos = Math.Max(0, cartao.EmAbertoCentavos - principal), Revisao = cartao.Revisao + 1 }, ct);
            }

            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            var opId = Guid.NewGuid();
            var contaAtualizada = conta;

            if (principal > 0)
            {
                var lancPrin = new Lancamento(Guid.NewGuid(), "PESSOAL", usuarioId, null, conta.Id, null, "FATURA_PRINCIPAL", principal, data, data, $"Pagamento principal fatura {fatura.Fechamento:MM/yyyy}", null, usuarioId, opId, false, 1);
                contaAtualizada = CarteiraService.AplicarDeltaConta(contaAtualizada, RegrasFinanceiras.NegarSeguro(principal));
                await carteira.InserirLancamentoAsync(con, tx, lancPrin, ct);
            }
            if (encargos > 0)
            {
                var lancEnc = new Lancamento(Guid.NewGuid(), "PESSOAL", usuarioId, null, conta.Id, null, "FATURA_ENCARGOS", encargos, data, data, $"Encargos fatura {fatura.Fechamento:MM/yyyy}", null, usuarioId, opId, false, 1);
                contaAtualizada = CarteiraService.AplicarDeltaConta(contaAtualizada, RegrasFinanceiras.NegarSeguro(encargos));
                await carteira.InserirLancamentoAsync(con, tx, lancEnc, ct);
            }
            await carteira.AtualizarContaAsync(con, tx, contaAtualizada, ct);

            var alocJson = alocacoes.Count > 0 ? JsonSerializer.Serialize(alocacoes, RegrasFinanceiras.OpcoesJson) : null;
            var evento = new EventoFatura(opId, fatura.Id, null, "PAGAMENTO", "Pagamento de fatura", principal, encargos, data, alocJson);
            await cartoes.InserirEventoFaturaAsync(con, tx, evento, ct);

            var faturaAtualizada = fatura with { EncargosPagosCentavos = fatura.EncargosPagosCentavos + encargos, Revisao = fatura.Revisao + 1 };
            await cartoes.AtualizarFaturaAsync(con, tx, faturaAtualizada, ct);

            return (new ResultadoEventoFaturaDTO(MapearEvento(evento), await MontarFaturaDTOAsync(con, tx, faturaAtualizada, ct)), faturaAtualizada.Revisao);
        }, ct);
    }

    private async Task<Fatura> ObterOuCriarFaturaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid cartaoId, DateOnly fechamento, DateOnly vencimento, CancellationToken ct)
    {
        var existente = await cartoes.BuscarFaturaPorCicloAsync(con, tx, cartaoId, fechamento, ct);
        if (existente is not null) return existente;

        var nova = new Fatura(Guid.NewGuid(), cartaoId, fechamento, vencimento, 0, 0, null, null, 1);
        await cartoes.InserirFaturaAsync(con, tx, nova, ct);
        return nova;
    }

    private async Task<FaturaDTO> MontarFaturaDTOAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Fatura f, CancellationToken ct)
    {
        var parcelas = await cartoes.ListarParcelasFaturaAsync(con, tx, f.Id, ct);
        var principalAberto = parcelas.Sum(p => Math.Max(0, p.PrincipalCentavos - p.PagoCentavos - p.EstornadoCentavos));
        var encargosAberto = Math.Max(0, f.EncargosCentavos - f.EncargosPagosCentavos);

        var situacao = (principalAberto + encargosAberto) == 0 && (parcelas.Count > 0 || f.EncargosCentavos > 0)
            ? "QUITADA"
            : f.SnapshotJson is not null
                ? (parcelas.Sum(p => p.PagoCentavos) + f.EncargosPagosCentavos > 0 ? "PARCIALMENTE_PAGA" : "FECHADA")
                : "ABERTA";

        SnapshotFaturaDTO? snap = string.IsNullOrEmpty(f.SnapshotJson)
            ? null
            : JsonSerializer.Deserialize<SnapshotFaturaDTO>(f.SnapshotJson, RegrasFinanceiras.OpcoesJson);

        return new FaturaDTO(
            f.Id, f.CartaoId, f.Fechamento, f.Vencimento, situacao,
            RegrasFinanceiras.FormatarCentavos(principalAberto),
            RegrasFinanceiras.FormatarCentavos(encargosAberto),
            parcelas.Select(MapearItem).ToArray(),
            snap, f.SnapshotHash, f.Revisao);
    }

    private static List<AlocacaoFaturaDTO> DistribuirPagamentoParcelas(List<ParcelaFatura> parcelas, long principal, IReadOnlyList<AlocacaoFaturaDTO>? informadas)
    {
        var resultado = new List<AlocacaoFaturaDTO>();
        if (principal == 0) return resultado;

        if (informadas is { Count: > 0 })
        {
            long soma = 0;
            foreach (var item in informadas)
            {
                var p = parcelas.FirstOrDefault(x => x.Id == item.ParcelaId) ?? throw ErroApi.NaoEncontrado("Parcela informada não pertence à fatura.");
                var q = RegrasFinanceiras.CentavosPositivo(item.PrincipalCentavos, "alocacoes");
                var aberto = p.PrincipalCentavos - p.PagoCentavos - p.EstornadoCentavos;
                if (q > aberto) throw ErroApi.Validacao("alocacoes", "O pagamento excede o saldo da parcela.");
                soma += q;
                resultado.Add(item);
            }
            if (soma != principal) throw ErroApi.Validacao("alocacoes", "A soma das alocações deve igualar o principal pago.");
            return resultado;
        }

        var restante = principal;
        foreach (var p in parcelas)
        {
            if (restante == 0) break;
            var aberto = p.PrincipalCentavos - p.PagoCentavos - p.EstornadoCentavos;
            if (aberto <= 0) continue;
            var pagar = Math.Min(restante, aberto);
            resultado.Add(new AlocacaoFaturaDTO(p.Id, RegrasFinanceiras.FormatarCentavos(pagar)));
            restante -= pagar;
        }
        return resultado;
    }

    private static DateOnly NoDia(DateOnly mes, int dia) =>
        new(mes.Year, mes.Month, Math.Min(dia, DateTime.DaysInMonth(mes.Year, mes.Month)));

    private static CartaoDTO MapearCartao(Cartao c) => new(
        c.Id, c.Nome,
        RegrasFinanceiras.FormatarCentavos(c.LimiteCentavos),
        RegrasFinanceiras.FormatarCentavos(c.LimiteCentavos - c.EmAbertoCentavos),
        c.DiaFechamento, c.DiaVencimento, c.Revisao, c.Arquivado);

    private static ItemFaturaDTO MapearItem(ParcelaFatura p) => new(
        p.Id, p.CompraId, p.Descricao, p.Numero,
        RegrasFinanceiras.FormatarCentavos(p.PrincipalCentavos),
        RegrasFinanceiras.FormatarCentavos(p.PagoCentavos),
        RegrasFinanceiras.FormatarCentavos(p.EstornadoCentavos));

    private static EventoFaturaDTO MapearEvento(EventoFatura e) => new(
        e.Id, e.FaturaId, e.ParcelaId, e.Tipo, e.Descricao,
        RegrasFinanceiras.FormatarCentavos(e.PrincipalCentavos),
        RegrasFinanceiras.FormatarCentavos(e.EncargosCentavos),
        e.DataEvento,
        string.IsNullOrEmpty(e.AlocacoesJson) ? null : JsonSerializer.Deserialize<List<AlocacaoFaturaDTO>>(e.AlocacoesJson, RegrasFinanceiras.OpcoesJson));
}
