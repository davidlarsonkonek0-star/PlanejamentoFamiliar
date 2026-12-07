using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class CasaController(CasaService casa) : ControllerBase
{
    [HttpGet("/api/familias/{familiaId:guid}/caixa")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/caixa")]
    public async Task<IActionResult> ObterCaixa(Guid familiaId, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.ObterCaixaAsync(ator.UsuarioId, familiaId, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/compromissos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/compromissos")]
    public async Task<IActionResult> ListarCompromissos(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.ListarCompromissosAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/compromissos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/compromissos")]
    public async Task<IActionResult> CriarCompromisso(Guid familiaId, [FromBody] CriarCompromissoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await casa.CriarCompromissoAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPatch("/api/compromissos/{id:guid}")]
    [HttpPatch("/api/v1/compromissos/{id:guid}")]
    public async Task<IActionResult> EditarCompromisso(Guid id, [FromBody] EditarCompromissoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await casa.EditarCompromissoAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/compromissos/{id:guid}/cancelamentos")]
    [HttpPost("/api/v1/compromissos/{id:guid}/cancelamentos")]
    public async Task<IActionResult> CancelarCompromisso(Guid id, [FromBody] CancelarCompromissoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await casa.CancelarCompromissoAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/compromissos/{id:guid}/pagamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/compromissos/{id:guid}/pagamentos")]
    public async Task<IActionResult> PagarPeloCaixa(Guid familiaId, Guid id, [FromBody] PagamentoCaixaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await casa.PagarPeloCaixaAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/pagamentos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/pagamentos")]
    public async Task<IActionResult> ListarPagamentos(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.ListarPagamentosAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/pagamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/pagamentos")]
    public async Task<IActionResult> PagarComContaPessoal(Guid familiaId, [FromBody] PagamentoCasaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await casa.PagarComContaPessoalAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/reembolsos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/reembolsos")]
    public async Task<IActionResult> ListarReembolsos(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.ListarReembolsosAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/reembolsos/{id:guid}")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/reembolsos/{id:guid}")]
    public async Task<IActionResult> DetalharReembolso(Guid familiaId, Guid id, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.DetalharReembolsoAsync(ator.UsuarioId, familiaId, id, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/reembolsos/{id:guid}/quitacoes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/reembolsos/{id:guid}/quitacoes")]
    public async Task<IActionResult> QuitarReembolso(Guid familiaId, Guid id, [FromBody] PagamentoCaixaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await casa.QuitarReembolsoAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/recorrencias")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/recorrencias")]
    public async Task<IActionResult> ListarRecorrencias(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await casa.ListarRecorrenciasAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/recorrencias")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/recorrencias")]
    public async Task<IActionResult> CriarRecorrencia(Guid familiaId, [FromBody] CriarRecorrenciaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await casa.CriarRecorrenciaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/recorrencias/{id:guid}/ocorrencias/{ocorrenciaId:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/recorrencias/{id:guid}/ocorrencias/{ocorrenciaId:guid}")]
    public async Task<IActionResult> EditarRecorrencia(Guid familiaId, Guid id, Guid ocorrenciaId, [FromBody] EditarRecorrenciaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await casa.EditarRecorrenciaAsync(ator.UsuarioId, familiaId, id, ocorrenciaId, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/recorrencias/{id:guid}/cancelamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/recorrencias/{id:guid}/cancelamentos")]
    public async Task<IActionResult> CancelarRecorrencia(Guid familiaId, Guid id, [FromBody] CancelarRecorrenciaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await casa.CancelarRecorrenciaAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }
}
