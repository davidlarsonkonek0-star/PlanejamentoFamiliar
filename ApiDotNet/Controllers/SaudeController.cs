using BackendApi.Infraestrutura;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[AllowAnonymous]
public sealed class SaudeController(BancoDados banco) : ControllerBase
{
    [HttpGet("/health")]
    [HttpGet("/api/saude")]
    public IActionResult Vivo() => Ok(new { status = "online" });

    [HttpGet("/health/ready")]
    [HttpGet("/api/saude/banco")]
    public async Task<IActionResult> Pronto(CancellationToken ct)
    {
        var ok = await banco.VerificarSaudeAsync(ct);
        return ok
            ? Ok(new { status = "pronto", banco = "conectado" })
            : StatusCode(503, new { status = "indisponivel", banco = "desconectado" });
    }
}
