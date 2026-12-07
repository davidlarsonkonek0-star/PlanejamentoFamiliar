using System.ComponentModel.DataAnnotations;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using Microsoft.AspNetCore.Identity;

namespace BackendApi.Services;

public sealed class AutenticacaoService(
    BancoDados banco,
    UsuarioRepository usuarios,
    AuditoriaRepository auditoria,
    IPasswordHasher<Usuario> hasher,
    JwtService jwt,
    TimeProvider relogio)
{
    private static readonly EmailAddressAttribute ValidadorEmail = new();

    public static string NormalizarEmail(string? email)
    {
        var limpo = RegrasFinanceiras.Texto(email, "email", 254).ToLowerInvariant();
        if (!ValidadorEmail.IsValid(limpo) || limpo.Any(char.IsWhiteSpace))
            throw ErroApi.Validacao("email", "Informe um endereço de e-mail válido.");
        return limpo;
    }

    public async Task<PerfilResumoDTO> CadastrarAsync(CadastroDTO dto, CancellationToken ct = default)
    {
        var email = NormalizarEmail(dto.Email);
        if (string.IsNullOrEmpty(dto.Senha) || dto.Senha.Length < 8 || dto.Senha.Length > 128)
            throw ErroApi.Validacao("senha", "A senha deve ter entre 8 e 128 caracteres.");

        var nome = string.IsNullOrWhiteSpace(dto.Nome) ? null : RegrasFinanceiras.Texto(dto.Nome, "nome", 120);
        var agora = relogio.GetUtcNow();
        var novo = new Usuario(Guid.NewGuid(), email, "", nome, null, null, null, 1, agora);
        novo = novo with { SenhaHash = hasher.HashPassword(novo, dto.Senha) };

        await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            if (await usuarios.EmailExisteAsync(con, tx, email, ct))
                throw ErroApi.Conflito("EMAIL_INDISPONIVEL", "Este e-mail já está cadastrado.");
            await usuarios.InserirUsuarioAsync(con, tx, novo, ct);
            await auditoria.RegistrarAsync(con, tx, $"pessoal:{novo.Id}", novo.Id, null, "identidade.criada", new { email }, ct);
            return true;
        }, ct);

        return new PerfilResumoDTO(novo.Id, novo.Email);
    }

    public async Task<RespostaLoginDTO> EntrarAsync(LoginDTO dto, CancellationToken ct = default)
    {
        var email = NormalizarEmail(dto.Email);
        var usuario = await usuarios.BuscarPorEmailAsync(email, ct);
        if (usuario is null || string.IsNullOrEmpty(dto.Senha) || dto.Senha.Length > 128 ||
            hasher.VerifyHashedPassword(usuario, usuario.SenhaHash, dto.Senha) == PasswordVerificationResult.Failed)
        {
            throw new ErroApi(401, "CREDENCIAIS_INVALIDAS", "Credenciais inválidas.");
        }

        var agora = relogio.GetUtcNow();
        var expiraEm = agora.Add(jwt.TempoExpiracao);

        return await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            Dispositivo dispositivo;
            if (dto.DispositivoId is { } dispId && dispId != Guid.Empty)
            {
                dispositivo = await usuarios.BuscarDispositivoAsync(con, tx, usuario.Id, dispId, ct)
                    ?? throw ErroApi.NaoAutenticado("Dispositivo não encontrado.");
                if (dispositivo.RevogadoEm is not null)
                    throw ErroApi.NaoAutenticado("Dispositivo revogado.");
            }
            else
            {
                var nomeDisp = string.IsNullOrWhiteSpace(dto.NomeDispositivo)
                    ? "Navegador / Cliente"
                    : RegrasFinanceiras.Texto(dto.NomeDispositivo, "nomeDispositivo", 120);
                dispositivo = new Dispositivo(Guid.NewGuid(), usuario.Id, nomeDisp, agora, null);
                await usuarios.InserirDispositivoAsync(con, tx, dispositivo, ct);
            }

            var sessao = new Sessao(Guid.NewGuid(), usuario.Id, dispositivo.Id, agora, expiraEm, null);
            await usuarios.InserirSessaoAsync(con, tx, sessao, ct);
            await auditoria.RegistrarAsync(con, tx, $"pessoal:{usuario.Id}", usuario.Id, null, "sessao.criada", new { dispositivoId = dispositivo.Id }, ct);

            var token = jwt.GerarToken(usuario.Id, usuario.Email, sessao.Id, dispositivo.Id, expiraEm);
            return new RespostaLoginDTO(token, new PerfilResumoDTO(usuario.Id, usuario.Email), dispositivo.Id, sessao.Id, expiraEm);
        }, ct);
    }

    public async Task<PerfilResumoDTO> ObterResumoAsync(Guid usuarioId, CancellationToken ct = default)
    {
        var u = await usuarios.BuscarPorIdAsync(usuarioId, ct) ?? throw ErroApi.NaoAutenticado();
        return new PerfilResumoDTO(u.Id, u.Email);
    }

    public async Task<PerfilCompartilhadoDTO> ObterPerfilCompartilhadoAsync(Guid usuarioId, CancellationToken ct = default)
    {
        var u = await usuarios.BuscarPorIdAsync(usuarioId, ct) ?? throw ErroApi.NaoAutenticado();
        var foto = u.FotoTipo is not null && u.FotoBase64 is not null ? new FotoPerfilDTO(u.FotoTipo, u.FotoBase64) : null;
        return new PerfilCompartilhadoDTO(u.Nome, u.Apelido, foto, u.Revisao);
    }

    public async Task<PerfilCompartilhadoDTO> AtualizarPerfilAsync(Guid usuarioId, AtualizarPerfilDTO dto, CancellationToken ct = default)
    {
        var nome = string.IsNullOrWhiteSpace(dto.Nome) ? null : RegrasFinanceiras.Texto(dto.Nome, "nome", 120);
        var apelido = string.IsNullOrWhiteSpace(dto.Apelido) ? null : RegrasFinanceiras.Texto(dto.Apelido, "apelido", 60);
        if (dto.Foto is not null)
            ValidarFoto(dto.Foto);

        return await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            var atual = await usuarios.BuscarPorIdAsync(con, tx, usuarioId, ct) ?? throw ErroApi.NaoAutenticado();
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            var atualizado = await usuarios.AtualizarPerfilAsync(
                con, tx, usuarioId, nome, apelido, dto.Foto?.Tipo, dto.Foto?.Base64, atual.Revisao + 1, ct);

            await auditoria.RegistrarAsync(con, tx, $"pessoal:{usuarioId}", usuarioId, null, "perfil.atualizado", null, ct);
            var foto = atualizado.FotoTipo is not null && atualizado.FotoBase64 is not null
                ? new FotoPerfilDTO(atualizado.FotoTipo, atualizado.FotoBase64)
                : null;
            return new PerfilCompartilhadoDTO(atualizado.Nome, atualizado.Apelido, foto, atualizado.Revisao);
        }, ct);
    }

    public async Task<AcessosDTO> ListarAcessosAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var dispositivos = (await usuarios.ListarDispositivosAsync(usuarioId, offset, limit, ct))
            .Select(d => new DispositivoDTO(d.Id, d.Nome, d.CriadoEm, d.RevogadoEm)).ToArray();
        var sessoes = (await usuarios.ListarSessoesAsync(usuarioId, offset, limit, ct))
            .Select(s => new SessaoDTO(s.Id, s.DispositivoId, s.CriadaEm, s.ExpiraEm, s.RevogadaEm)).ToArray();

        return new AcessosDTO(
            AuditoriaRepository.Paginar(dispositivos, offset, limit),
            AuditoriaRepository.Paginar(sessoes, offset, limit));
    }

    public async Task RevogarDispositivoAsync(Guid usuarioId, Guid dispositivoId, CancellationToken ct = default)
    {
        await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            if (!await usuarios.RevogarDispositivoAsync(con, tx, usuarioId, dispositivoId, relogio.GetUtcNow(), ct))
                throw ErroApi.NaoEncontrado("Dispositivo não encontrado.");
            await auditoria.RegistrarAsync(con, tx, $"pessoal:{usuarioId}", usuarioId, null, "dispositivo.revogado", new { dispositivoId }, ct);
            return true;
        }, ct);
    }

    public async Task RevogarSessaoAsync(Guid usuarioId, Guid sessaoId, CancellationToken ct = default)
    {
        await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            if (!await usuarios.RevogarSessaoAsync(con, tx, usuarioId, sessaoId, relogio.GetUtcNow(), ct))
                throw ErroApi.NaoEncontrado("Sessão não encontrada.");
            await auditoria.RegistrarAsync(con, tx, $"pessoal:{usuarioId}", usuarioId, null, "sessao.revogada", new { sessaoId }, ct);
            return true;
        }, ct);
    }

    public async Task VerificarSenhaTitularAsync(Guid usuarioId, string senha, CancellationToken ct = default)
    {
        var usuario = await usuarios.BuscarPorIdAsync(usuarioId, ct) ?? throw ErroApi.NaoAutenticado();
        if (string.IsNullOrEmpty(senha) || senha.Length > 128 ||
            hasher.VerifyHashedPassword(usuario, usuario.SenhaHash, senha) == PasswordVerificationResult.Failed)
        {
            throw new ErroApi(401, "CREDENCIAIS_INVALIDAS", "Senha incorreta.");
        }
    }

    private static void ValidarFoto(FotoPerfilDTO foto)
    {
        if (foto.Tipo is not ("image/png" or "image/jpeg") || string.IsNullOrWhiteSpace(foto.Base64))
            throw ErroApi.Validacao("foto", "Envie uma imagem PNG ou JPEG válida em Base64.");
        try
        {
            var bytes = Convert.FromBase64String(foto.Base64);
            if (bytes.Length == 0 || bytes.Length > 512 * 1024)
                throw ErroApi.Validacao("foto", "A foto deve ter até 512 KiB.");
        }
        catch (FormatException)
        {
            throw ErroApi.Validacao("foto", "Base64 inválido para foto.");
        }
    }
}
