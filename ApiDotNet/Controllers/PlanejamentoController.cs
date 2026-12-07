using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class PlanejamentoController(PlanejamentoService planejamento) : ControllerBase
{
    // --- Pessoal ---
    [HttpGet("/api/me/metas")]
    [HttpGet("/api/v1/me/metas")]
    public async Task<IActionResult> ListarMetasPessoais([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ListarMetasAsync(ator.UsuarioId, null, offset, limit, ct));
    }

    [HttpPost("/api/me/metas")]
    [HttpPost("/api/v1/me/metas")]
    public async Task<IActionResult> CriarMetaPessoal([FromBody] CriarMetaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await planejamento.CriarMetaAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpPost("/api/me/metas/{id:guid}/aportes")]
    [HttpPost("/api/v1/me/metas/{id:guid}/aportes")]
    public async Task<IActionResult> AportarMetaPessoal(Guid id, [FromBody] AporteMetaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await planejamento.AportarMetaAsync(ator.UsuarioId, null, id, chave, dto, ct));
    }

    [HttpGet("/api/me/orcamentos")]
    [HttpGet("/api/v1/me/orcamentos")]
    public async Task<IActionResult> ListarOrcamentosPessoais([FromQuery] DateOnly mes, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ListarOrcamentosAsync(ator.UsuarioId, null, mes, offset, limit, ct));
    }

    [HttpPost("/api/me/orcamentos")]
    [HttpPost("/api/v1/me/orcamentos")]
    public async Task<IActionResult> SalvarOrcamentoPessoal([FromBody] SalvarOrcamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await planejamento.SalvarOrcamentoAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpGet("/api/me/projecao")]
    [HttpGet("/api/v1/me/projecao")]
    public async Task<IActionResult> ProjetarPessoal(CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ProjetarAsync(ator.UsuarioId, null, ct));
    }

    // --- Casa ---
    [HttpGet("/api/familias/{familiaId:guid}/metas")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/metas")]
    public async Task<IActionResult> ListarMetasCasa(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ListarMetasAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/metas")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/metas")]
    public async Task<IActionResult> CriarMetaCasa(Guid familiaId, [FromBody] CriarMetaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await planejamento.CriarMetaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/metas/{id:guid}/aportes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/metas/{id:guid}/aportes")]
    public async Task<IActionResult> AportarMetaCasa(Guid familiaId, Guid id, [FromBody] AporteMetaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await planejamento.AportarMetaAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/orcamentos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/orcamentos")]
    public async Task<IActionResult> ListarOrcamentosCasa(Guid familiaId, [FromQuery] DateOnly mes, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ListarOrcamentosAsync(ator.UsuarioId, familiaId, mes, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/orcamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/orcamentos")]
    public async Task<IActionResult> SalvarOrcamentoCasa(Guid familiaId, [FromBody] SalvarOrcamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await planejamento.SalvarOrcamentoAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/projecao")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/projecao")]
    public async Task<IActionResult> ProjetarCasa(Guid familiaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await planejamento.ProjetarAsync(ator.UsuarioId, familiaId, ct));
    }

    [HttpPost("/api/me/metas/{id:guid}/aportes/{aporteId:guid}/estornos")]
    [HttpPost("/api/v1/me/metas/{id:guid}/aportes/{aporteId:guid}/estornos")]
    public async Task<IActionResult> EstornarAportePessoal(Guid id, Guid aporteId, [FromBody] RevisaoOpcionalDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await planejamento.EstornarAporteAsync(ator.UsuarioId, null, id, aporteId, chave, dto?.ExpectedRevision, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/metas/{id:guid}/aportes/{aporteId:guid}/estornos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/metas/{id:guid}/aportes/{aporteId:guid}/estornos")]
    public async Task<IActionResult> EstornarAporteCasa(Guid familiaId, Guid id, Guid aporteId, [FromBody] RevisaoOpcionalDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await planejamento.EstornarAporteAsync(ator.UsuarioId, familiaId, id, aporteId, chave, dto?.ExpectedRevision, ct));
    }
}
