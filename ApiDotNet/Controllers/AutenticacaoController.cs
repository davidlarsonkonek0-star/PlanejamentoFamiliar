using BackendApi.DTOs;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[AllowAnonymous]
public sealed class AutenticacaoController(AutenticacaoService autenticacao) : ControllerBase
{
    [HttpPost("/api/auth/cadastros")]
    [HttpPost("/api/v1/auth/cadastros")]
    public async Task<IActionResult> Cadastrar([FromBody] CadastroDTO dto, CancellationToken ct)
    {
        var perfil = await autenticacao.CadastrarAsync(dto, ct);
        return Created((string?)null, perfil);
    }

    [HttpPost("/api/auth/login")]
    [HttpPost("/api/auth/sessoes")]
    [HttpPost("/api/v1/auth/sessoes")]
    public async Task<IActionResult> Entrar([FromBody] LoginDTO dto, CancellationToken ct)
    {
        var resposta = await autenticacao.EntrarAsync(dto, ct);
        return Ok(resposta);
    }
}
