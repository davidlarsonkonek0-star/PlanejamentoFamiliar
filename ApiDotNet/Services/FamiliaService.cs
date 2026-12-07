using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using Npgsql;

namespace BackendApi.Services;

public sealed class FamiliaService(
    BancoDados banco,
    FamiliaRepository familias,
    UsuarioRepository usuarios,
    AutenticacaoService autenticacao,
    ComandoService comandos,
    TimeProvider relogio)
{
    public const string PapelResponsavel = "RESPONSAVEL";
    public const string PapelAdministrador = "ADMINISTRADOR";
    public const string PapelIntegrante = "INTEGRANTE";

    public async Task<VinculoFamiliar> ExigirVinculoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid usuarioId, bool apenasAdmin = false, CancellationToken ct = default)
    {
        var vinculo = await familias.BuscarVinculoAsync(con, tx, familiaId, usuarioId, ct);
        if (vinculo is not { Ativo: true })
            throw ErroApi.SemPermissao();
        if (apenasAdmin && vinculo.Papel is not (PapelResponsavel or PapelAdministrador))
            throw ErroApi.SemPermissao();
        return vinculo;
    }

    public async Task<VinculoFamiliar> ExigirVinculoLeituraAsync(Guid familiaId, Guid usuarioId, bool apenasAdmin = false, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        return await ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin, ct);
    }

    public async Task<PaginaDTO<ContextoFamiliaDTO>> ListarAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var lista = await familias.ListarFamiliasUsuarioAsync(usuarioId, offset, limit, ct);
        return AuditoriaRepository.Paginar(lista, offset, limit);
    }

    public async Task<PaginaDTO<FamiliaDescobertaDTO>> DescobrirAsync(string? busca, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var termo = string.IsNullOrWhiteSpace(busca) ? "" : ValidarApelidoDescoberta(busca, "busca");
        var lista = await familias.BuscarDescobertaAsync(termo, offset, limit, ct);
        return AuditoriaRepository.Paginar(lista, offset, limit);
    }

    public Task<ResultadoComandoDTO<FamiliaDTO>> CriarAsync(Guid usuarioId, Guid? chave, CriarFamiliaDTO dto, CancellationToken ct = default)
    {
        var nome = RegrasFinanceiras.Texto(dto.Nome, "nome");
        var fuso = string.IsNullOrWhiteSpace(dto.FusoHorario) ? "America/Sao_Paulo" : RegrasFinanceiras.Texto(dto.FusoHorario, "fusoHorario", 80);
        if (!TimeZoneInfo.TryFindSystemTimeZoneById(fuso, out _))
            throw ErroApi.Validacao("fusoHorario", "Informe um fuso horário válido.");

        var familiaId = Guid.NewGuid();
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "familia.criada", dto, async (con, tx) =>
        {
            var agora = relogio.GetUtcNow();
            var familia = new Familia(familiaId, nome, fuso, usuarioId, false, null, 1, 1, agora);
            await familias.InserirFamiliaAsync(con, tx, familia, ct);
            await familias.SalvarVinculoAsync(con, tx, new VinculoFamiliar(Guid.NewGuid(), familiaId, usuarioId, PapelResponsavel, true, 1, agora), ct);
            var view = new FamiliaDTO(familia.Id, familia.Nome, familia.FusoHorario, familia.ResponsavelId, familia.Revisao);
            return (view, familia.Revisao);
        }, ct);
    }

    public async Task<ConfiguracaoDescobertaDTO> ObterDescobertaAsync(Guid usuarioId, Guid familiaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: true, ct);
        var fam = await familias.BuscarFamiliaAsync(con, null, familiaId, ct) ?? throw ErroApi.NaoEncontrado("Família não encontrada.");
        return new ConfiguracaoDescobertaDTO(fam.DescobertaAtiva, fam.ApelidoDescoberta, fam.RevisaoDescoberta);
    }

    public Task<ResultadoComandoDTO<ConfiguracaoDescobertaDTO>> ConfigurarDescobertaAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, AtualizarDescobertaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.descoberta_configurada", dto, async (con, tx) =>
        {
            await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var fam = await familias.BuscarFamiliaAsync(con, tx, familiaId, ct) ?? throw ErroApi.NaoEncontrado("Família não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fam.RevisaoDescoberta);

            var ativa = dto.Ativa ?? throw ErroApi.Validacao("ativa", "Informe se a descoberta está ativa.");
            var apelido = ativa ? ValidarApelidoDescoberta(dto.Apelido, "apelido") : null;
            var novaRevisao = fam.RevisaoDescoberta + 1;
            await familias.AtualizarDescobertaAsync(con, tx, familiaId, ativa, apelido, novaRevisao, ct);

            return (new ConfiguracaoDescobertaDTO(ativa, apelido, novaRevisao), novaRevisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<InfoCodigoEntradaDTO>> EmitirCodigoEntradaAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, CodigoEntradaDTO? dto, CancellationToken ct = default)
    {
        var codigoBruto = dto?.Codigo is { } c && c != Guid.Empty ? c : Guid.NewGuid();
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.codigo_emitido", new { codigoBruto }, async (con, tx) =>
        {
            await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var anterior = await familias.BuscarCodigoEntradaAsync(con, tx, familiaId, ct);
            var hash = RegrasFinanceiras.GerarHashSha256(codigoBruto.ToString("D"));
            if (anterior?.CodigoHash == hash)
                throw ErroApi.Conflito("CODIGO_REUTILIZADO", "Gere outro código de entrada.");

            var expiraEm = relogio.GetUtcNow().AddHours(48);
            var novo = new CodigoEntradaFamilia(familiaId, hash, expiraEm, (anterior?.Revisao ?? 0) + 1);
            await familias.SalvarCodigoEntradaAsync(con, tx, novo, ct);
            return (new InfoCodigoEntradaDTO(expiraEm, codigoBruto), novo.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<SolicitacaoEntradaDTO>> SolicitarEntradaPorCodigoAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, CodigoEntradaDTO dto, CancellationToken ct = default)
    {
        var codigo = dto.Codigo ?? throw ErroApi.Validacao("codigo", "Informe o código de entrada.");
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.solicitada_codigo", dto, async (con, tx) =>
        {
            var salvo = await familias.BuscarCodigoEntradaAsync(con, tx, familiaId, ct);
            var agora = relogio.GetUtcNow();
            var hash = RegrasFinanceiras.GerarHashSha256(codigo.ToString("D"));
            if (salvo is null || salvo.ExpiraEm <= agora || salvo.CodigoHash != hash)
                throw ErroApi.NaoEncontrado("Código de entrada inválido ou expirado.");

            await ValidarElegibilidadeSolicitacaoAsync(con, tx, familiaId, usuarioId, hash, ct);
            var sol = new SolicitacaoEntrada(Guid.NewGuid(), familiaId, "", usuarioId, "", "CODIGO", hash, "PENDENTE", agora, null, null, 1);
            await familias.InserirSolicitacaoAsync(con, tx, sol, ct);
            var completa = await familias.BuscarSolicitacaoAsync(con, tx, familiaId, sol.Id, ct) ?? sol;
            return (MapearSolicitacao(completa), 1L);
        }, ct);
    }

    public Task<ResultadoComandoDTO<SolicitacaoEntradaDTO>> SolicitarEntradaDiretaAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.solicitada_direta", new { familiaId }, async (con, tx) =>
        {
            var fam = await familias.BuscarFamiliaAsync(con, tx, familiaId, ct);
            if (fam is null || !fam.DescobertaAtiva || fam.ApelidoDescoberta is null)
                throw ErroApi.NaoEncontrado("Família indisponível para pedidos diretos.");

            await ValidarElegibilidadeSolicitacaoAsync(con, tx, familiaId, usuarioId, null, ct);

            var agora = relogio.GetUtcNow();
            var qtd = await familias.ContarPedidosDiretosUltimaHoraAsync(con, tx, usuarioId, agora.AddHours(-1), ct);
            if (qtd >= 5)
                throw new ErroApi(429, "LIMITE_PEDIDOS_DIRETOS", "Limite de 5 pedidos diretos por hora atingido.");

            var sol = new SolicitacaoEntrada(Guid.NewGuid(), familiaId, fam.ApelidoDescoberta, usuarioId, "", "DIRETA", null, "PENDENTE", agora, null, null, 1);
            await familias.InserirSolicitacaoAsync(con, tx, sol, ct);
            var completa = await familias.BuscarSolicitacaoAsync(con, tx, familiaId, sol.Id, ct) ?? sol;
            return (MapearSolicitacao(completa), 1L);
        }, ct);
    }

    public async Task<PaginaDTO<SolicitacaoEntradaDTO>> ListarMinhasSolicitacoesAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var itens = (await familias.ListarSolicitacoesPorUsuarioAsync(usuarioId, offset, limit, ct))
            .Select(MapearSolicitacao).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public async Task<PaginaDTO<SolicitacaoEntradaDTO>> ListarSolicitacoesFamiliaAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await ExigirVinculoLeituraAsync(familiaId, usuarioId, apenasAdmin: true, ct);
        var itens = (await familias.ListarSolicitacoesPorFamiliaAsync(familiaId, offset, limit, ct))
            .Select(MapearSolicitacao).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<SolicitacaoEntradaDTO>> DecidirSolicitacaoAsync(
        Guid usuarioId, Guid familiaId, Guid solicitacaoId, Guid? chave, DecidirSolicitacaoDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.decidida", new { solicitacaoId, dto }, async (con, tx) =>
        {
            await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            var sol = await familias.BuscarSolicitacaoAsync(con, tx, familiaId, solicitacaoId, ct)
                ?? throw ErroApi.NaoEncontrado("Pedido de entrada não encontrado.");
            if (sol.Estado != "PENDENTE")
                throw ErroApi.Conflito("SOLICITACAO_DECIDIDA", "Este pedido já foi decidido.", sol.Revisao);
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, sol.Revisao);

            var estado = dto.Acao?.ToUpperInvariant() switch
            {
                "APROVAR" => "APROVADA",
                "RECUSAR" => "RECUSADA",
                _ => throw ErroApi.Validacao("acao", "Informe APROVAR ou RECUSAR.")
            };

            var agora = relogio.GetUtcNow();
            if (estado == "APROVADA")
            {
                var anterior = await familias.BuscarVinculoAsync(con, tx, familiaId, sol.UsuarioId, ct);
                if (anterior is not { Ativo: true })
                {
                    await familias.SalvarVinculoAsync(con, tx, new VinculoFamiliar(
                        anterior?.Id ?? Guid.NewGuid(), familiaId, sol.UsuarioId, PapelIntegrante, true, (anterior?.Revisao ?? 0) + 1, agora), ct);
                }
            }

            var novaRevisao = sol.Revisao + 1;
            await familias.AtualizarSolicitacaoAsync(con, tx, solicitacaoId, estado, agora, usuarioId, novaRevisao, ct);
            var atualizado = await familias.BuscarSolicitacaoAsync(con, tx, familiaId, solicitacaoId, ct) ?? sol;
            return (MapearSolicitacao(atualizado), novaRevisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<SolicitacaoEntradaDTO>> CancelarSolicitacaoAsync(
        Guid usuarioId, Guid familiaId, Guid solicitacaoId, Guid? chave, long? revisao, CancellationToken ct)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "entrada.cancelada", new { solicitacaoId, revisao }, async (con, tx) =>
        {
            var sol = await familias.BuscarSolicitacaoAsync(con, tx, familiaId, solicitacaoId, ct)
                ?? throw ErroApi.NaoEncontrado("Pedido de entrada não encontrado.");
            if (sol.UsuarioId != usuarioId) throw ErroApi.SemPermissao();
            if (sol.Estado != "PENDENTE")
                throw ErroApi.Conflito("SOLICITACAO_DECIDIDA", "Somente pedidos pendentes podem ser cancelados.", sol.Revisao);
            RegrasFinanceiras.VerificarRevisaoOpcional(revisao, sol.Revisao);
            var agora = relogio.GetUtcNow();
            var novaRevisao = sol.Revisao + 1;
            await familias.AtualizarSolicitacaoAsync(con, tx, solicitacaoId, "CANCELADA", agora, usuarioId, novaRevisao, ct);
            return (MapearSolicitacao(sol with { Estado = "CANCELADA", DecididaEm = agora, Revisao = novaRevisao }), novaRevisao);
        }, ct);
    }

    public async Task<PaginaDTO<IntegranteDTO>> ListarIntegrantesAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await ExigirVinculoLeituraAsync(familiaId, usuarioId, apenasAdmin: false, ct);
        var itens = (await familias.ListarIntegrantesAtivosAsync(familiaId, offset, limit, ct))
            .Select(v => new IntegranteDTO(v.UsuarioId, v.Papel, v.Ativo, v.Revisao, v.Id)).ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public async Task<PaginaDTO<RotuloIntegranteDTO>> ListarRotulosIntegrantesAsync(Guid usuarioId, Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        await ExigirVinculoLeituraAsync(familiaId, usuarioId, apenasAdmin: true, ct);
        var itens = await familias.ListarRotulosIntegrantesAsync(familiaId, offset, limit, ct);
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<IntegranteDTO>> AlterarPapelAsync(
        Guid usuarioId, Guid familiaId, Guid alvoUsuarioId, Guid? chave, AlterarPapelDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "vinculo.papel", new { alvoUsuarioId, dto }, async (con, tx) =>
        {
            var ator = await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
            if (ator.Papel != PapelResponsavel)
                throw ErroApi.SemPermissao();

            var alvo = await ExigirVinculoAsync(con, tx, familiaId, alvoUsuarioId, apenasAdmin: false, ct);
            if (alvo.Papel == PapelResponsavel)
                throw ErroApi.Validacao("papel", "Use a sucessão para transferir a responsabilidade.");

            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, alvo.Revisao);
            var papel = ValidarPapelAtribuivel(dto.Papel);
            var atualizado = alvo with { Papel = papel, Revisao = alvo.Revisao + 1 };
            await familias.SalvarVinculoAsync(con, tx, atualizado, ct);
            return (new IntegranteDTO(atualizado.UsuarioId, atualizado.Papel, atualizado.Ativo, atualizado.Revisao, atualizado.Id), atualizado.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<ConviteDTO>> ConvidarAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, CriarConviteDTO dto, CancellationToken ct = default)
    {
        var codigo = dto.Codigo is { } c && c != Guid.Empty ? c : Guid.NewGuid();
        var email = AutenticacaoService.NormalizarEmail(dto.Email);
        var papel = ValidarPapelAtribuivel(dto.Papel);

        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "convite.criado", new { email, papel }, async (con, tx) =>
        {
            var ator = await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: true, ct);
            if (papel == PapelAdministrador && ator.Papel != PapelResponsavel)
                throw ErroApi.SemPermissao();

            var agora = relogio.GetUtcNow();
            if (await familias.ExisteConviteAtivoAsync(con, tx, familiaId, email, agora, ct))
                throw ErroApi.Conflito("CONVITE_PENDENTE", "Já existe um convite ativo para este e-mail.");

            var convite = new ConviteFamilia(Guid.NewGuid(), familiaId, email, papel, RegrasFinanceiras.GerarHashSha256(codigo.ToString("D")), agora.AddHours(48), null);
            await familias.InserirConviteAsync(con, tx, convite, ct);
            return (new ConviteDTO(convite.Id, convite.Email, convite.Papel, convite.ExpiraEm, codigo), 1L);
        }, ct);
    }

    public Task<ResultadoComandoDTO<IntegranteDTO>> AceitarConviteAsync(
        Guid usuarioId, Guid familiaId, Guid conviteId, Guid? chave, AceitarConviteDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "convite.aceito", new { conviteId, dto }, async (con, tx) =>
        {
            var convite = await familias.BuscarConviteAsync(con, tx, familiaId, conviteId, ct)
                ?? throw ErroApi.NaoEncontrado("Convite não encontrado.");
            var usuario = await usuarios.BuscarPorIdAsync(con, tx, usuarioId, ct) ?? throw ErroApi.NaoAutenticado();
            if (usuario.Email != convite.Email || dto.Codigo == Guid.Empty ||
                RegrasFinanceiras.GerarHashSha256(dto.Codigo.ToString("D")) != convite.CodigoHash)
                throw ErroApi.NaoEncontrado("Convite inválido.");

            if (convite.UsadoPorId is not null || convite.ExpiraEm <= relogio.GetUtcNow())
                throw ErroApi.Conflito("CONVITE_INATIVO", "O convite expirou ou já foi utilizado.");

            var anterior = await familias.BuscarVinculoAsync(con, tx, familiaId, usuarioId, ct);
            if (anterior is { Ativo: true })
                throw ErroApi.Conflito("VINCULO_ATIVO", "Você já faz parte desta família.");

            var novo = new VinculoFamiliar(anterior?.Id ?? Guid.NewGuid(), familiaId, usuarioId, convite.Papel, true, (anterior?.Revisao ?? 0) + 1, relogio.GetUtcNow());
            await familias.SalvarVinculoAsync(con, tx, novo, ct);
            await familias.MarcarConviteUsadoAsync(con, tx, conviteId, usuarioId, ct);
            return (new IntegranteDTO(novo.UsuarioId, novo.Papel, novo.Ativo, novo.Revisao, novo.Id), novo.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<IntegranteDTO>> SairAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, SairFamiliaDTO? dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "vinculo.saida", new { familiaId }, async (con, tx) =>
        {
            var vinculo = await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
            if (vinculo.Papel == PapelResponsavel)
                throw ErroApi.Validacao("vinculo", "Transfira a titularidade antes de sair da família.");

            RegrasFinanceiras.VerificarRevisaoOpcional(dto?.ExpectedRevision, vinculo.Revisao);
            var atualizado = vinculo with { Ativo = false, Revisao = vinculo.Revisao + 1 };
            await familias.SalvarVinculoAsync(con, tx, atualizado, ct);
            return (new IntegranteDTO(atualizado.UsuarioId, atualizado.Papel, atualizado.Ativo, atualizado.Revisao, atualizado.Id), atualizado.Revisao);
        }, ct);
    }

    public async Task<IReadOnlyList<SucessaoPendenteDTO>> ListarSucessoesPendentesAsync(Guid usuarioId, Guid familiaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await ExigirVinculoAsync(con, null, familiaId, usuarioId, apenasAdmin: true, ct);
        var fam = await familias.BuscarFamiliaAsync(con, null, familiaId, ct) ?? throw ErroApi.NaoEncontrado();
        var lista = await familias.ListarSucessoesPendentesAsync(familiaId, usuarioId, fam.Revisao, ct);
        return lista.Select(s => new SucessaoPendenteDTO(s.Id, s.SucessorId, s.ExpiraEm, s.RevisaoFamilia)).ToArray();
    }

    public async Task<ResultadoComandoDTO<SucessaoDTO>> ProporSucessaoAsync(
        Guid usuarioId, Guid familiaId, Guid? chave, IniciarSucessaoDTO dto, CancellationToken ct = default)
    {
        await autenticacao.VerificarSenhaTitularAsync(usuarioId, dto.Senha, ct);
        return await comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "sucessao.proposta", new { dto.SucessorId }, async (con, tx) =>
        {
            var ator = await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
            if (ator.Papel != PapelResponsavel)
                throw ErroApi.SemPermissao();

            var fam = await familias.BuscarFamiliaAsync(con, tx, familiaId, ct) ?? throw ErroApi.NaoEncontrado();
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fam.Revisao);

            var sucessor = await ExigirVinculoAsync(con, tx, familiaId, dto.SucessorId, apenasAdmin: false, ct);
            if (sucessor.Papel != PapelAdministrador)
                throw ErroApi.Validacao("sucessorId", "O sucessor precisa ser um administrador ativo.");

            var sucessao = new SucessaoFamilia(Guid.NewGuid(), familiaId, usuarioId, dto.SucessorId, relogio.GetUtcNow().AddHours(24), false, fam.Revisao);
            await familias.InserirSucessaoAsync(con, tx, sucessao, ct);
            return (new SucessaoDTO(sucessao.Id, sucessao.SucessorId, sucessao.ExpiraEm), fam.Revisao);
        }, ct);
    }

    public async Task<ResultadoComandoDTO<FamiliaDTO>> ConfirmarSucessaoAsync(
        Guid usuarioId, Guid familiaId, Guid sucessaoId, Guid? chave, ConfirmarSucessaoDTO dto, CancellationToken ct = default)
    {
        await autenticacao.VerificarSenhaTitularAsync(usuarioId, dto.Senha, ct);
        return await comandos.ExecutarAsync(usuarioId, $"familia:{familiaId}", chave, "sucessao.confirmada", new { sucessaoId }, async (con, tx) =>
        {
            var fam = await familias.BuscarFamiliaAsync(con, tx, familiaId, ct) ?? throw ErroApi.NaoEncontrado();
            var sucessao = await familias.BuscarSucessaoAsync(con, tx, familiaId, sucessaoId, ct) ?? throw ErroApi.NaoEncontrado("Sucessão não encontrada.");

            if (sucessao.Confirmada || sucessao.ExpiraEm <= relogio.GetUtcNow() ||
                sucessao.SucessorId != usuarioId || sucessao.ResponsavelId != fam.ResponsavelId)
                throw ErroApi.SemPermissao();

            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, fam.Revisao);
            var sucessor = await ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
            var antigo = await ExigirVinculoAsync(con, tx, familiaId, fam.ResponsavelId, apenasAdmin: false, ct);

            await familias.SalvarVinculoAsync(con, tx, sucessor with { Papel = PapelResponsavel, Revisao = sucessor.Revisao + 1 }, ct);
            await familias.SalvarVinculoAsync(con, tx, antigo with { Papel = PapelAdministrador, Revisao = antigo.Revisao + 1 }, ct);
            var novaRevisao = fam.Revisao + 1;
            await familias.AtualizarResponsavelAsync(con, tx, familiaId, usuarioId, novaRevisao, ct);
            await familias.ConfirmarSucessaoAsync(con, tx, sucessaoId, ct);

            return (new FamiliaDTO(fam.Id, fam.Nome, fam.FusoHorario, usuarioId, novaRevisao), novaRevisao);
        }, ct);
    }

    private async Task ValidarElegibilidadeSolicitacaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid usuarioId, string? codigoHash, CancellationToken ct)
    {
        var vinculo = await familias.BuscarVinculoAsync(con, tx, familiaId, usuarioId, ct);
        if (vinculo is { Ativo: true })
            throw ErroApi.Conflito("VINCULO_ATIVO", "Já existe um vínculo ativo nesta família.");

        if (await familias.ExisteSolicitacaoPendenteOuRecusadaComCodigoAsync(con, tx, familiaId, usuarioId, codigoHash, ct))
            throw ErroApi.Conflito("SOLICITACAO_PENDENTE", "Já existe um pedido pendente ou recusado para este código.");
    }

    private static string ValidarApelidoDescoberta(string? valor, string campo)
    {
        var texto = RegrasFinanceiras.Texto(valor, campo, 60);
        if (texto.Any(char.IsControl))
            throw ErroApi.Validacao(campo, "Use texto em uma única linha.");
        return texto;
    }

    private static string ValidarPapelAtribuivel(string? papel) =>
        papel?.ToUpperInvariant() is PapelAdministrador or PapelIntegrante
            ? papel.ToUpperInvariant()
            : throw ErroApi.Validacao("papel", "Informe ADMINISTRADOR ou INTEGRANTE.");

    private static SolicitacaoEntradaDTO MapearSolicitacao(SolicitacaoEntrada s) => new(
        s.Id, s.FamiliaId, s.FamiliaNome, s.UsuarioId, s.EmailUsuario,
        s.Estado, s.CriadaEm, s.DecididaEm, s.Revisao);
}
