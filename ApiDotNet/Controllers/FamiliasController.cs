using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class FamiliasController(FamiliaService familias) : ControllerBase
{
    [HttpGet("/api/familias")]
    [HttpGet("/api/v1/familias")]
    public async Task<IActionResult> Listar([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarAsync(ator.UsuarioId, offset, limit, ct));
    }

    [HttpPost("/api/familias")]
    [HttpPost("/api/v1/familias")]
    public async Task<IActionResult> Criar([FromBody] CriarFamiliaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.CriarAsync(ator.UsuarioId, chave, dto, ct));
    }

    [HttpGet("/api/familias/descoberta")]
    [HttpGet("/api/v1/familias/descoberta")]
    public async Task<IActionResult> Descobrir([FromQuery] string? busca = null, [FromQuery] int offset = 0, [FromQuery] int limit = 30, CancellationToken ct = default)
    {
        _ = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.DescobrirAsync(busca, offset, limit, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/descoberta")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/descoberta")]
    public async Task<IActionResult> ObterDescoberta(Guid familiaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ObterDescobertaAsync(ator.UsuarioId, familiaId, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/descoberta")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/descoberta")]
    public async Task<IActionResult> ConfigurarDescoberta(Guid familiaId, [FromBody] AtualizarDescobertaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.ConfigurarDescobertaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/codigos-entrada")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/codigos-entrada")]
    public async Task<IActionResult> EmitirCodigo(Guid familiaId, [FromBody] CodigoEntradaDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.EmitirCodigoEntradaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/solicitacoes-entrada")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/solicitacoes-entrada")]
    public async Task<IActionResult> SolicitarComCodigo(Guid familiaId, [FromBody] CodigoEntradaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.SolicitarEntradaPorCodigoAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/solicitacoes-entrada/diretas")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/solicitacoes-entrada/diretas")]
    public async Task<IActionResult> SolicitarDireta(Guid familiaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.SolicitarEntradaDiretaAsync(ator.UsuarioId, familiaId, chave, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/solicitacoes-entrada")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/solicitacoes-entrada")]
    public async Task<IActionResult> ListarSolicitacoes(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarSolicitacoesFamiliaAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpGet("/api/me/solicitacoes-entrada")]
    [HttpGet("/api/v1/me/solicitacoes-entrada")]
    public async Task<IActionResult> MinhasSolicitacoes([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarMinhasSolicitacoesAsync(ator.UsuarioId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/solicitacoes-entrada/{id:guid}/decisoes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/solicitacoes-entrada/{id:guid}/decisoes")]
    public async Task<IActionResult> DecidirSolicitacao(Guid familiaId, Guid id, [FromBody] DecidirSolicitacaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.DecidirSolicitacaoAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/integrantes")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/integrantes")]
    public async Task<IActionResult> ListarIntegrantes(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarIntegrantesAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/integrantes/rotulos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/integrantes/rotulos")]
    public async Task<IActionResult> ListarRotulos(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarRotulosIntegrantesAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/integrantes/{id:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/integrantes/{id:guid}")]
    public async Task<IActionResult> AlterarPapel(Guid familiaId, Guid id, [FromBody] AlterarPapelDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.AlterarPapelAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/convites")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/convites")]
    public async Task<IActionResult> Convidar(Guid familiaId, [FromBody] CriarConviteDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.ConvidarAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/convites/{id:guid}/aceites")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/convites/{id:guid}/aceites")]
    public async Task<IActionResult> AceitarConvite(Guid familiaId, Guid id, [FromBody] AceitarConviteDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.AceitarConviteAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/saida")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/saida")]
    public async Task<IActionResult> Sair(Guid familiaId, [FromBody] SairFamiliaDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.SairAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/sucessao")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/sucessao")]
    public async Task<IActionResult> ListarSucessoes(Guid familiaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await familias.ListarSucessoesPendentesAsync(ator.UsuarioId, familiaId, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/sucessao")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/sucessao")]
    public async Task<IActionResult> ProporSucessao(Guid familiaId, [FromBody] IniciarSucessaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await familias.ProporSucessaoAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/sucessao/{id:guid}/confirmacoes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/sucessao/{id:guid}/confirmacoes")]
    public async Task<IActionResult> ConfirmarSucessao(Guid familiaId, Guid id, [FromBody] ConfirmarSucessaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.ConfirmarSucessaoAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/solicitacoes-entrada/{id:guid}/cancelamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/solicitacoes-entrada/{id:guid}/cancelamentos")]
    public async Task<IActionResult> CancelarSolicitacao(Guid familiaId, Guid id, [FromBody] RevisaoOpcionalDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await familias.CancelarSolicitacaoAsync(ator.UsuarioId, familiaId, id, chave, dto?.ExpectedRevision, ct));
    }
}
