using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class PermissoesController(PermissaoService permissoes) : ControllerBase
{
    [HttpGet("/api/me/permissoes")]
    [HttpGet("/api/v1/me/permissoes")]
    public async Task<IActionResult> Listar([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await permissoes.ListarAsync(ator.UsuarioId, offset, limit, ct));
    }

    [HttpPost("/api/me/permissoes")]
    [HttpPost("/api/v1/me/permissoes")]
    public async Task<IActionResult> Conceder([FromBody] ConcederPermissaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await permissoes.ConcederAsync(ator.UsuarioId, chave, dto, ct));
    }

    [HttpDelete("/api/me/permissoes/{id:guid}")]
    [HttpDelete("/api/v1/me/permissoes/{id:guid}")]
    public async Task<IActionResult> Revogar(Guid id, [FromBody] RevogarPermissaoDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        await permissoes.RevogarAsync(ator.UsuarioId, id, chave, dto, ct);
        return NoContent();
    }

    [HttpGet("/api/familias/{familiaId:guid}/integrantes/{titularId:guid}/contas/{contaId:guid}")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/integrantes/{titularId:guid}/contas/{contaId:guid}")]
    public async Task<IActionResult> LerContaDelegada(Guid familiaId, Guid titularId, Guid contaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await permissoes.LerContaDelegadaAsync(ator.UsuarioId, familiaId, titularId, contaId, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/integrantes/{titularId:guid}/contas/{contaId:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/integrantes/{titularId:guid}/contas/{contaId:guid}")]
    public async Task<IActionResult> EditarContaDelegada(Guid familiaId, Guid titularId, Guid contaId, [FromBody] AtualizarContaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await permissoes.EditarContaDelegadaAsync(ator.UsuarioId, familiaId, titularId, contaId, chave, dto, ct));
    }
}
