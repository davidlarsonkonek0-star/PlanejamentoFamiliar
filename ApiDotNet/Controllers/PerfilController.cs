using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class PerfilController(AutenticacaoService autenticacao) : ControllerBase
{
    [HttpGet("/api/me")]
    [HttpGet("/api/v1/me")]
    public async Task<IActionResult> ObterMe(CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await autenticacao.ObterResumoAsync(ator.UsuarioId, ct));
    }

    [HttpGet("/api/me/perfil")]
    [HttpGet("/api/v1/me/perfil")]
    public async Task<IActionResult> ObterPerfil(CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await autenticacao.ObterPerfilCompartilhadoAsync(ator.UsuarioId, ct));
    }

    [HttpPut("/api/me/perfil")]
    [HttpPut("/api/v1/me/perfil")]
    public async Task<IActionResult> AtualizarPerfil([FromBody] AtualizarPerfilDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await autenticacao.AtualizarPerfilAsync(ator.UsuarioId, dto, ct));
    }

    [HttpGet("/api/me/dispositivos")]
    [HttpGet("/api/v1/me/dispositivos")]
    public async Task<IActionResult> ListarAcessos([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await autenticacao.ListarAcessosAsync(ator.UsuarioId, offset, limit, ct));
    }

    [HttpPost("/api/me/dispositivos/{id:guid}/revogar")]
    [HttpPost("/api/v1/me/dispositivos/{id:guid}/revogar")]
    public async Task<IActionResult> RevogarDispositivo(Guid id, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        await autenticacao.RevogarDispositivoAsync(ator.UsuarioId, id, ct);
        return NoContent();
    }

    [HttpPost("/api/me/sessoes/{id:guid}/revogar")]
    [HttpPost("/api/v1/me/sessoes/{id:guid}/revogar")]
    public async Task<IActionResult> RevogarSessao(Guid id, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        await autenticacao.RevogarSessaoAsync(ator.UsuarioId, id, ct);
        return NoContent();
    }

    [HttpPost("/api/me/sessoes/atual/revogar")]
    [HttpPost("/api/v1/me/sessoes/atual/revogar")]
    public async Task<IActionResult> RevogarSessaoAtual(CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        await autenticacao.RevogarSessaoAsync(ator.UsuarioId, ator.SessaoId, ct);
        return NoContent();
    }
}
