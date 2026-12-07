using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class CartoesController(CartaoService cartoes) : ControllerBase
{
    [HttpGet("/api/me/cartoes")]
    [HttpGet("/api/v1/me/cartoes")]
    public async Task<IActionResult> Listar([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await cartoes.ListarCartoesAsync(ator.UsuarioId, offset, limit, ct));
    }

    [HttpPost("/api/me/cartoes")]
    [HttpPost("/api/v1/me/cartoes")]
    public async Task<IActionResult> Criar([FromBody] CriarCartaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await cartoes.CriarCartaoAsync(ator.UsuarioId, chave, dto, ct));
    }

    [HttpPost("/api/me/cartoes/{id:guid}/compras")]
    [HttpPost("/api/v1/me/cartoes/{id:guid}/compras")]
    public async Task<IActionResult> Comprar(Guid id, [FromBody] CompraCartaoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await cartoes.ComprarAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpGet("/api/me/cartoes/{id:guid}/faturas")]
    [HttpGet("/api/v1/me/cartoes/{id:guid}/faturas")]
    public async Task<IActionResult> ListarFaturas(Guid id, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await cartoes.ListarFaturasAsync(ator.UsuarioId, id, offset, limit, ct));
    }

    [HttpGet("/api/me/faturas/{id:guid}")]
    [HttpGet("/api/v1/me/faturas/{id:guid}")]
    public async Task<IActionResult> DetalharFatura(Guid id, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await cartoes.DetalharFaturaAsync(ator.UsuarioId, id, ct));
    }

    [HttpGet("/api/me/faturas/{id:guid}/eventos")]
    [HttpGet("/api/v1/me/faturas/{id:guid}/eventos")]
    public async Task<IActionResult> ListarEventos(Guid id, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await cartoes.ListarEventosFaturaAsync(ator.UsuarioId, id, offset, limit, ct));
    }

    [HttpPost("/api/me/faturas/{id:guid}/fechamentos")]
    [HttpPost("/api/v1/me/faturas/{id:guid}/fechamentos")]
    public async Task<IActionResult> Fechar(Guid id, [FromBody] FecharFaturaDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await cartoes.FecharFaturaAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/me/faturas/{id:guid}/pagamentos")]
    [HttpPost("/api/v1/me/faturas/{id:guid}/pagamentos")]
    public async Task<IActionResult> Pagar(Guid id, [FromBody] PagarFaturaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await cartoes.PagarFaturaAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/me/faturas/{id:guid}/encargos")]
    [HttpPost("/api/v1/me/faturas/{id:guid}/encargos")]
    public async Task<IActionResult> LancarEncargo(Guid id, [FromBody] EncargoFaturaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await cartoes.LancarEncargoAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/me/faturas/{id:guid}/estornos")]
    [HttpPost("/api/v1/me/faturas/{id:guid}/estornos")]
    public async Task<IActionResult> Estornar(Guid id, [FromBody] EstornoFaturaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await cartoes.EstornarParcelaAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpPost("/api/me/cartoes/{id:guid}/arquivamentos")]
    [HttpPost("/api/v1/me/cartoes/{id:guid}/arquivamentos")]
    public async Task<IActionResult> Arquivar(Guid id, [FromBody] RevisaoOpcionalDTO? dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await cartoes.ArquivarAsync(ator.UsuarioId, id, chave, dto?.ExpectedRevision, ct));
    }

    [HttpPatch("/api/me/cartoes/{id:guid}/compras/{compraId:guid}/parcelas/futuras")]
    [HttpPatch("/api/v1/me/cartoes/{id:guid}/compras/{compraId:guid}/parcelas/futuras")]
    public async Task<IActionResult> EditarParcelasFuturas(Guid id, Guid compraId, [FromBody] EditarParcelasFuturasDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await cartoes.AlterarParcelasAsync(ator.UsuarioId, id, compraId, chave, dto.APartirDaParcela, dto.ValorPorParcelaCentavos, null, dto.ExpectedRevision, false, ct));
    }

    [HttpPost("/api/me/cartoes/{id:guid}/compras/{compraId:guid}/parcelas/cancelamentos")]
    [HttpPost("/api/v1/me/cartoes/{id:guid}/compras/{compraId:guid}/parcelas/cancelamentos")]
    public async Task<IActionResult> CancelarParcelas(Guid id, Guid compraId, [FromBody] CancelarParcelasDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await cartoes.AlterarParcelasAsync(ator.UsuarioId, id, compraId, chave, dto.APartirDaParcela, null, dto.Motivo, dto.ExpectedRevision, true, ct));
    }
}
