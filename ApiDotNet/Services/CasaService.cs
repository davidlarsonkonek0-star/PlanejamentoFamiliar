using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;

namespace BackendApi.Services;

public sealed class CasaService(
    BancoDados banco,
    CasaRepository casa,
    CarteiraRepository carteira,
    UsuarioRepository usuarios,
    FamiliaService familiaService,
    CarteiraService carteiraService,
    ComandoService comandos)
{
    public async Task<CaixaCasaDTO> ObterCaixaAsync(Guid usuarioId, Guid familiaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await familiaService.ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: false, ct);

        var contas = await carteira.ListarTodasContasAsync(con, null, "CASA", familiaId, ct);
        var compromissos = await casa.ListarCompromissosAsync(con, null, familiaId, ct);
        var reembolsos = await casa.ListarReembolsosAsync(con, null, familiaId, ct);

        var saldoTotal = contas.Where(c => !c.Arquivada).Sum(c => c.SaldoCentavos);
        var abertoCompromissos = compromissos.Sum(AbertoCompromisso);
        var devidoReembolsos = reembolsos.Sum(r => Math.Max(0, r.PrincipalCentavos - r.QuitadoCentavos));
        var rev = contas.Sum(c => c.Revisao) + compromissos.Sum(c => c.Revisao) + reembolsos.Sum(r => r.Revisao);

        return new CaixaCasaDTO(
            RegrasFinanceiras.FormatarCentavos(saldoTotal),
            RegrasFinanceiras.FormatarCentavos(abertoCompromissos),
            RegrasFinanceiras.FormatarCentavos(devidoReembolsos),
            Math.Max(1, rev));
    }

    public async Task<PaginaDTO<CompromissoDTO>> ListarCompromissosAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        var vinculo = await familiaService.ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: false, ct);

        var todos = await casa.ListarCompromissosAsync(con, null, familiaId, ct);
        var visiveis = todos.Where(c => PodePagar(c, vinculo)).Skip(offset).Take(limit + 1).Select(MapearCompromisso).ToArray();
        return AuditoriaRepository.Paginar(visiveis, offset, limit);
    }

    public Task<ResultadoComandoDTO<CompromissoDTO>> CriarCompromissoAsync(Guid usuarioId, Guid familiaId, Guid? chave, CriarCompromissoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "compromisso.criado", dto, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            if (dto.AtribuidoId is { } atr)
                await familiaService.ExigirVinculoAsync(con, tx, familiaId, atr, apenasAdmin: false, ct);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var venc = RegrasFinanceiras.DataObrigatoria(dto.Vencimento, "vencimento");
            var comp = new Compromisso(Guid.NewGuid(), familiaId, null, null,
                RegrasFinanceiras.Texto(dto.Nome, "nome"), valor, 0, venc, venc, dto.AtribuidoId, null, 1);
            await casa.InserirCompromissoAsync(con, tx, comp, ct);
            return (MapearCompromisso(comp), comp.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<CompromissoDTO>> EditarCompromissoAsync(Guid usuarioId, Guid id, Guid? chave, EditarCompromissoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{dto.FamiliaId}", chave, "compromisso.editado", new { id, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, dto.FamiliaId, usuarioId, apenasAdmin: true, ct);
            var atual = await casa.BuscarCompromissoAsync(con, tx, dto.FamiliaId, id, ct)
                ?? throw ErroApi.NaoEncontrado("Compromisso não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            if (AbertoCompromisso(atual) == 0)
                throw ErroApi.Validacao("compromisso", "Somente compromissos em aberto podem ser editados.");

            var novoValor = dto.ValorCentavos is null ? atual.ValorCentavos : RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            if (novoValor <= atual.PagoCentavos)
                throw ErroApi.Validacao("valorCentavos", "O novo valor deve superar o total já pago.");

            var atualizado = atual with
            {
                Nome = dto.Nome is null ? atual.Nome : RegrasFinanceiras.Texto(dto.Nome, "nome"),
                ValorCentavos = novoValor,
                Vencimento = dto.Vencimento is { } v ? RegrasFinanceiras.DataObrigatoria(v, "vencimento") : atual.Vencimento,
                Revisao = atual.Revisao + 1
            };
            await casa.AtualizarCompromissoAsync(con, tx, atualizado, ct);
            return (MapearCompromisso(atualizado), atualizado.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<CompromissoDTO>> CancelarCompromissoAsync(Guid usuarioId, Guid id, Guid? chave, CancelarCompromissoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{dto.FamiliaId}", chave, "compromisso.cancelado", new { id, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, dto.FamiliaId, usuarioId, apenasAdmin: true, ct);
            var atual = await casa.BuscarCompromissoAsync(con, tx, dto.FamiliaId, id, ct)
                ?? throw ErroApi.NaoEncontrado("Compromisso não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            if (AbertoCompromisso(atual) == 0)
                throw ErroApi.Validacao("compromisso", "Este compromisso não possui saldo em aberto.");

            var cancelado = atual with { MotivoCancelamento = RegrasFinanceiras.Texto(dto.Motivo, "motivo", 2000), Revisao = atual.Revisao + 1 };
            await casa.AtualizarCompromissoAsync(con, tx, cancelado, ct);
            return (MapearCompromisso(cancelado), cancelado.Revisao);
        }, ct);
    }

    public async Task<PaginaDTO<PagamentoCasaDTO>> ListarPagamentosAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await familiaService.ExigirVinculoLeituraAsync(familiaId, usuarioId, apenasAdmin: true, ct);
        var itens = (await casa.ListarPagamentosCasaAsync(familiaId, offset, limit, ct))
            .Select(p => new PagamentoCasaDTO(p.Id, p.CompromissoId, p.Classificacao, p.AutorId, RegrasFinanceiras.FormatarCentavos(p.ValorCentavos), p.DataPagamento, p.ReembolsoId))
            .ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<PagamentoCasaDTO>> PagarComContaPessoalAsync(Guid usuarioId, Guid familiaId, Guid? chave, PagamentoCasaInputDTO dto, CancellationToken ct = default)
    {
        var classif = dto.Classificacao?.ToUpperInvariant();
        if (classif is not ("CONTRIBUICAO" or "REEMBOLSAVEL"))
            throw ErroApi.Validacao("classificacao", "Informe CONTRIBUICAO ou REEMBOLSAVEL.");

        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "casa.pagamento_pessoal", dto, async (con, tx) =>
        {
            var vinculo = await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
            var total = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var parteCasa = CalcularParteCasa(dto, total);
            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");

            var contaPessoal = await carteiraService.ExigirContaAtivaAsync(con, tx, "PESSOAL", usuarioId, dto.ContaId, ct);
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ContaRevision, contaPessoal.Revisao);

            Compromisso comp;
            bool novoComp = false;
            if (dto.CompromissoId is { } cid)
            {
                comp = await casa.BuscarCompromissoAsync(con, tx, familiaId, cid, ct)
                    ?? throw ErroApi.NaoEncontrado("Compromisso não encontrado.");
                if (!PodePagar(comp, vinculo))
                    throw ErroApi.SemPermissao();
                RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, comp.Revisao);
            }
            else
            {
                novoComp = true;
                comp = new Compromisso(Guid.NewGuid(), familiaId, null, null,
                    RegrasFinanceiras.Texto(dto.Descricao, "descricao"), parteCasa, 0, data, data, usuarioId, null, 1);
            }

            if (AbertoCompromisso(comp) < parteCasa)
                throw ErroApi.Validacao("valorCentavos", "O pagamento excede o saldo em aberto do compromisso.");

            var compAtualizado = comp with { PagoCentavos = comp.PagoCentavos + parteCasa, Revisao = novoComp ? 1 : comp.Revisao + 1 };
            if (novoComp) await casa.InserirCompromissoAsync(con, tx, compAtualizado, ct);
            else await casa.AtualizarCompromissoAsync(con, tx, compAtualizado, ct);

            var pagamentoId = Guid.NewGuid();
            var lancCasa = new Lancamento(Guid.NewGuid(), "PESSOAL", usuarioId, null, contaPessoal.Id, null,
                "PAGAMENTO_CASA", parteCasa, data, data, $"Pagamento casa: {compAtualizado.Nome}", null, usuarioId, pagamentoId, false, 1);
            var contaAtualizada = await carteiraService.PostarMovimentoAsync(con, tx, contaPessoal, lancCasa, ct);

            if (parteCasa < total)
            {
                var lancPessoal = new Lancamento(Guid.NewGuid(), "PESSOAL", usuarioId, null, contaPessoal.Id, null,
                    "DESPESA", total - parteCasa, data, data, $"Parte pessoal: {compAtualizado.Nome}", null, usuarioId, pagamentoId, false, 1);
                await carteiraService.PostarMovimentoAsync(con, tx, contaAtualizada, lancPessoal, ct);
            }

            Guid? reembolsoId = classif == "REEMBOLSAVEL" ? Guid.NewGuid() : null;
            var pag = new PagamentoCasa(pagamentoId, familiaId, compAtualizado.Id, usuarioId, classif, parteCasa, data, reembolsoId);
            await casa.InserirPagamentoCasaAsync(con, tx, pag, ct);

            if (reembolsoId is { } rbId)
            {
                var rb = new Reembolso(rbId, familiaId, usuarioId, pagamentoId, contaPessoal.Id, parteCasa, 0, 1);
                await casa.InserirReembolsoAsync(con, tx, rb, ct);
            }

            return (new PagamentoCasaDTO(pag.Id, pag.CompromissoId, pag.Classificacao, pag.AutorId, RegrasFinanceiras.FormatarCentavos(pag.ValorCentavos), pag.DataPagamento, pag.ReembolsoId), 1L);
        }, ct);
    }

    public Task<ResultadoComandoDTO<PagamentoCasaDTO>> PagarPeloCaixaAsync(Guid usuarioId, Guid familiaId, Guid compromissoId, Guid? chave, PagamentoCaixaInputDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "casa.pagamento_caixa", new { compromissoId, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var contaCasa = await carteiraService.ExigirContaAtivaAsync(con, tx, "CASA", familiaId, dto.ContaId, ct);
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ContaRevision, contaCasa.Revisao);

            var comp = await casa.BuscarCompromissoAsync(con, tx, familiaId, compromissoId, ct)
                ?? throw ErroApi.NaoEncontrado("Compromisso não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, comp.Revisao);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            if (AbertoCompromisso(comp) < valor)
                throw ErroApi.Validacao("valorCentavos", "O pagamento excede o saldo em aberto do compromisso.");

            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            var compAtualizado = comp with { PagoCentavos = comp.PagoCentavos + valor, Revisao = comp.Revisao + 1 };
            await casa.AtualizarCompromissoAsync(con, tx, compAtualizado, ct);

            var pagamentoId = Guid.NewGuid();
            var lanc = new Lancamento(Guid.NewGuid(), "CASA", null, familiaId, contaCasa.Id, null,
                "DESPESA", valor, data, data, compAtualizado.Nome, null, usuarioId, pagamentoId, false, 1);
            await carteiraService.PostarMovimentoAsync(con, tx, contaCasa, lanc, ct);

            var pag = new PagamentoCasa(pagamentoId, familiaId, compAtualizado.Id, usuarioId, "CAIXA", valor, data, null);
            await casa.InserirPagamentoCasaAsync(con, tx, pag, ct);

            return (new PagamentoCasaDTO(pag.Id, pag.CompromissoId, pag.Classificacao, pag.AutorId, RegrasFinanceiras.FormatarCentavos(pag.ValorCentavos), pag.DataPagamento, null), 1L);
        }, ct);
    }

    public async Task<PaginaDTO<ReembolsoDTO>> ListarReembolsosAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        var vinculo = await familiaService.ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: false, ct);
        var ehAdmin = vinculo.Papel is FamiliaService.PapelResponsavel or FamiliaService.PapelAdministrador;

        var lista = await casa.ListarReembolsosAsync(con, null, familiaId, ct);
        var visiveis = lista.Where(r => ehAdmin || r.BeneficiarioId == usuarioId).Skip(offset).Take(limit + 1).Select(MapearReembolso).ToArray();
        return AuditoriaRepository.Paginar(visiveis, offset, limit);
    }

    public async Task<DetalheReembolsoDTO> DetalharReembolsoAsync(Guid usuarioId, Guid familiaId, Guid reembolsoId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var vinculo = await familiaService.ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: false, ct);
        var rb = await casa.BuscarReembolsoAsync(con, null, familiaId, reembolsoId, ct)
            ?? throw ErroApi.NaoEncontrado("Reembolso não encontrado.");

        if (vinculo.Papel is not (FamiliaService.PapelResponsavel or FamiliaService.PapelAdministrador) && rb.BeneficiarioId != usuarioId)
            throw ErroApi.SemPermissao();

        var ben = await usuarios.BuscarPorIdAsync(con, null, rb.BeneficiarioId, ct);
        var devs = (await casa.ListarDevolucoesAsync(con, null, rb.Id, ct))
            .Select(d => new ReciboDevolucaoDTO(d.Id, RegrasFinanceiras.FormatarCentavos(d.ValorCentavos), d.DataDevolucao)).ToArray();
        return new DetalheReembolsoDTO(MapearReembolso(rb), ben?.Nome ?? ben?.Email, devs);
    }

    public Task<ResultadoComandoDTO<DevolucaoReembolsoDTO>> QuitarReembolsoAsync(Guid usuarioId, Guid familiaId, Guid reembolsoId, Guid? chave, PagamentoCaixaInputDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "reembolso.quitado", new { reembolsoId, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var rb = await casa.BuscarReembolsoAsync(con, tx, familiaId, reembolsoId, ct)
                ?? throw ErroApi.NaoEncontrado("Reembolso não encontrado.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, rb.Revisao);

            var contaCasa = await carteiraService.ExigirContaAtivaAsync(con, tx, "CASA", familiaId, dto.ContaId, ct);
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ContaRevision, contaCasa.Revisao);

            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var devido = rb.PrincipalCentavos - rb.QuitadoCentavos;
            if (valor > devido)
                throw ErroApi.Validacao("valorCentavos", "O valor informado supera o saldo devido de reembolso.");

            var data = RegrasFinanceiras.DataObrigatoria(dto.Data, "data");
            var devId = Guid.NewGuid();

            var lancSaidaCasa = new Lancamento(Guid.NewGuid(), "CASA", null, familiaId, contaCasa.Id, null,
                "REEMBOLSO_SAIDA", valor, data, data, "Quitação de reembolso", null, usuarioId, devId, false, 1);
            await carteiraService.PostarMovimentoAsync(con, tx, contaCasa, lancSaidaCasa, ct);

            if (rb.ContaDestinoPessoalId is { } contaDestId)
            {
                var contaPessoal = await carteira.BuscarContaAsync(con, tx, "PESSOAL", rb.BeneficiarioId, contaDestId, ct);
                if (contaPessoal is not null)
                {
                    var lancEntrada = new Lancamento(Guid.NewGuid(), "PESSOAL", rb.BeneficiarioId, null, contaPessoal.Id, null,
                        "REEMBOLSO_ENTRADA", valor, data, data, "Reembolso recebido da Casa", null, usuarioId, devId, false, 1);
                    await carteiraService.PostarMovimentoAsync(con, tx, contaPessoal, lancEntrada, ct);
                }
            }

            var rbAtualizado = rb with { QuitadoCentavos = rb.QuitadoCentavos + valor, Revisao = rb.Revisao + 1 };
            await casa.AtualizarReembolsoAsync(con, tx, rbAtualizado, ct);
            await casa.InserirDevolucaoAsync(con, tx, new DevolucaoReembolso(devId, rb.Id, contaCasa.Id, valor, data), ct);

            return (new DevolucaoReembolsoDTO(devId, rb.Id, RegrasFinanceiras.FormatarCentavos(valor), data, MapearReembolso(rbAtualizado)), rbAtualizado.Revisao);
        }, ct);
    }

    // --- Recorrencias ---
    public async Task<PaginaDTO<RecorrenciaDTO>> ListarRecorrenciasAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await using var con = await banco.AbrirConexaoAsync(ct);
        await familiaService.ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: true, ct);
        var recs = await casa.ListarRecorrenciasAsync(con, null, familiaId, ct);
        var pagina = recs.Skip(offset).Take(limit + 1).ToArray();

        var views = new List<RecorrenciaDTO>(Math.Min(pagina.Length, limit));
        foreach (var r in pagina.Take(limit))
        {
            var ocorr = await casa.ListarOcorrenciasRecorrenciaAsync(con, null, r.Id, ct);
            views.Add(new RecorrenciaDTO(r.Id, r.Nome, r.DiaAncora, r.Cancelada, r.Revisao, ocorr.Select(MapearCompromisso).ToArray()));
        }
        return new PaginaDTO<RecorrenciaDTO>(views, pagina.Length > limit ? offset + limit : null);
    }

    public Task<ResultadoComandoDTO<RecorrenciaDTO>> CriarRecorrenciaAsync(Guid usuarioId, Guid familiaId, Guid? chave, CriarRecorrenciaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "recorrencia.criada", dto, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var primeiro = RegrasFinanceiras.DataObrigatoria(dto.PrimeiroVencimento, "primeiroVencimento");
            if (dto.Quantidade is < 2 or > 60)
                throw ErroApi.Validacao("quantidade", "Informe entre 2 e 60 ocorrências mensais.");
            if (dto.AtribuidoId is { } atr)
                await familiaService.ExigirVinculoAsync(con, tx, familiaId, atr, apenasAdmin: false, ct);

            var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");
            var valor = RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");
            var rec = new Recorrencia(Guid.NewGuid(), familiaId, nome, primeiro.Day, false, 1);
            await casa.InserirRecorrenciaAsync(con, tx, rec, ct);

            var ocorr = new List<Compromisso>(dto.Quantidade);
            for (var i = 0; i < dto.Quantidade; i++)
            {
                var venc = VencimentoMensal(primeiro, i);
                var item = new Compromisso(Guid.NewGuid(), familiaId, rec.Id, i + 1, nome, valor, 0, venc, venc, dto.AtribuidoId, null, 1);
                await casa.InserirCompromissoAsync(con, tx, item, ct);
                ocorr.Add(item);
            }

            return (new RecorrenciaDTO(rec.Id, rec.Nome, rec.DiaAncora, rec.Cancelada, rec.Revisao, ocorr.Select(MapearCompromisso).ToArray()), rec.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<RecorrenciaDTO>> EditarRecorrenciaAsync(
        Guid usuarioId, Guid familiaId, Guid recorrenciaId, Guid ocorrenciaId, Guid? chave, EditarRecorrenciaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "recorrencia.editada", new { recorrenciaId, ocorrenciaId, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var rec = await casa.BuscarRecorrenciaAsync(con, tx, familiaId, recorrenciaId, ct) ?? throw ErroApi.NaoEncontrado("Recorrência não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, rec.Revisao);

            var ocorr = (await casa.ListarOcorrenciasRecorrenciaAsync(con, tx, rec.Id, ct)).ToList();
            var inicio = ocorr.FindIndex(o => o.Id == ocorrenciaId);
            if (inicio < 0) throw ErroApi.NaoEncontrado("Ocorrência não encontrada.");
            if (rec.Cancelada || AbertoCompromisso(ocorr[inicio]) == 0 || ocorr[inicio].PagoCentavos != 0)
                throw ErroApi.Validacao("ocorrencia", "Escolha uma ocorrência em aberto e sem pagamento.");

            var ancora = dto.Vencimento is { } d ? RegrasFinanceiras.DataObrigatoria(d, "vencimento") : (DateOnly?)null;
            var novoNome = dto.Nome is null ? null : RegrasFinanceiras.Texto(dto.Nome, "nome");
            var novoValor = dto.ValorCentavos is null ? (long?)null : RegrasFinanceiras.CentavosPositivo(dto.ValorCentavos, "valorCentavos");

            for (var i = inicio; i < ocorr.Count; i++)
            {
                var item = ocorr[i];
                if (AbertoCompromisso(item) == 0 || item.PagoCentavos != 0) continue;
                if (dto.OcorrenciaRevisions is not null && dto.OcorrenciaRevisions.TryGetValue(item.Id, out var revEsp))
                    RegrasFinanceiras.VerificarRevisaoOpcional(revEsp, item.Revisao);

                var novoVenc = ancora is { } baseData ? VencimentoMensal(baseData, i - inicio) : item.Vencimento;
                var atualizado = item with
                {
                    Nome = novoNome ?? item.Nome,
                    ValorCentavos = novoValor ?? item.ValorCentavos,
                    Vencimento = novoVenc,
                    Revisao = item.Revisao + 1
                };
                ocorr[i] = atualizado;
                await casa.AtualizarCompromissoAsync(con, tx, atualizado, ct);
            }

            var recAtualizada = rec with
            {
                Nome = novoNome ?? rec.Nome,
                DiaAncora = ancora?.Day ?? rec.DiaAncora,
                Revisao = rec.Revisao + 1
            };
            await casa.AtualizarRecorrenciaAsync(con, tx, recAtualizada, ct);
            return (new RecorrenciaDTO(recAtualizada.Id, recAtualizada.Nome, recAtualizada.DiaAncora, recAtualizada.Cancelada, recAtualizada.Revisao, ocorr.Select(MapearCompromisso).ToArray()), recAtualizada.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<RecorrenciaDTO>> CancelarRecorrenciaAsync(
        Guid usuarioId, Guid familiaId, Guid recorrenciaId, Guid? chave, CancelarRecorrenciaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "recorrencia.cancelada", new { recorrenciaId, dto }, async (con, tx) =>
        {
            await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var rec = await casa.BuscarRecorrenciaAsync(con, tx, familiaId, recorrenciaId, ct) ?? throw ErroApi.NaoEncontrado("Recorrência não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, rec.Revisao);
            if (rec.Cancelada) throw ErroApi.Validacao("recorrencia", "A série já foi cancelada.");

            var motivo = RegrasFinanceiras.Texto(dto.Motivo, "motivo", 2000);
            var ocorr = (await casa.ListarOcorrenciasRecorrenciaAsync(con, tx, rec.Id, ct)).ToList();
            for (var i = 0; i < ocorr.Count; i++)
            {
                if (AbertoCompromisso(ocorr[i]) == 0) continue;
                ocorr[i] = ocorr[i] with { MotivoCancelamento = motivo, Revisao = ocorr[i].Revisao + 1 };
                await casa.AtualizarCompromissoAsync(con, tx, ocorr[i], ct);
            }

            var recAtualizada = rec with { Cancelada = true, Revisao = rec.Revisao + 1 };
            await casa.AtualizarRecorrenciaAsync(con, tx, recAtualizada, ct);
            return (new RecorrenciaDTO(recAtualizada.Id, recAtualizada.Nome, recAtualizada.DiaAncora, recAtualizada.Cancelada, recAtualizada.Revisao, ocorr.Select(MapearCompromisso).ToArray()), recAtualizada.Revisao);
        }, ct);
    }

    private static DateOnly VencimentoMensal(DateOnly ancora, int deslocamento)
    {
        var mes = new DateOnly(ancora.Year, ancora.Month, 1).AddMonths(deslocamento);
        return new DateOnly(mes.Year, mes.Month, Math.Min(ancora.Day, DateTime.DaysInMonth(mes.Year, mes.Month)));
    }

    private static long CalcularParteCasa(PagamentoCasaInputDTO dto, long total)
    {
        if (dto.PartePessoalCentavos is not null && dto.PercentualCasa is not null)
            throw ErroApi.Validacao("partePessoalCentavos", "Informe o valor pessoal ou o percentual da casa, não ambos.");
        if (dto.PartePessoalCentavos is { } p)
        {
            var pessoal = RegrasFinanceiras.Centavos(p, "partePessoalCentavos");
            if (pessoal <= 0 || pessoal >= total)
                throw ErroApi.Validacao("partePessoalCentavos", "A parte pessoal deve ser maior que zero e menor que o total.");
            return total - pessoal;
        }
        if (dto.PercentualCasa is { } pct)
        {
            if (pct <= 0 || pct >= 100)
                throw ErroApi.Validacao("percentualCasa", "O percentual da casa deve ficar entre 0 e 100.");
            return (long)Math.Round(total * pct / 100m, 0, MidpointRounding.AwayFromZero);
        }
        return total;
    }

    private static bool PodePagar(Compromisso c, VinculoFamiliar v) =>
        v.Papel is FamiliaService.PapelResponsavel or FamiliaService.PapelAdministrador ||
        c.AtribuidoId is null || c.AtribuidoId == v.UsuarioId;

    public static long AbertoCompromisso(Compromisso c) =>
        c.MotivoCancelamento is not null ? 0 : Math.Max(0, c.ValorCentavos - c.PagoCentavos);

    private static CompromissoDTO MapearCompromisso(Compromisso c)
    {
        var aberto = AbertoCompromisso(c);
        var situacao = c.MotivoCancelamento is not null
            ? "CANCELADO_RESTANTE"
            : aberto == 0 ? "QUITADO" : c.PagoCentavos > 0 ? "PARCIALMENTE_PAGO" : "PREVISTO";
        return new CompromissoDTO(
            c.Id, c.Nome,
            RegrasFinanceiras.FormatarCentavos(c.ValorCentavos),
            RegrasFinanceiras.FormatarCentavos(c.PagoCentavos),
            RegrasFinanceiras.FormatarCentavos(aberto),
            c.VencimentoOriginal, c.Vencimento, c.AtribuidoId, situacao, c.MotivoCancelamento, c.Revisao);
    }

    private static ReembolsoDTO MapearReembolso(Reembolso r) => new(
        r.Id, r.BeneficiarioId, r.PagamentoCasaId,
        RegrasFinanceiras.FormatarCentavos(r.PrincipalCentavos),
        RegrasFinanceiras.FormatarCentavos(r.QuitadoCentavos),
        RegrasFinanceiras.FormatarCentavos(Math.Max(0, r.PrincipalCentavos - r.QuitadoCentavos)),
        r.Revisao);
}
