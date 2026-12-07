using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
public sealed class CarteiraController(CarteiraService carteira) : ControllerBase
{
    // --- Contas (Pessoal e Casa) ---
    [HttpGet("/api/me/contas")]
    [HttpGet("/api/v1/me/contas")]
    public async Task<IActionResult> ListarContasPessoais([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarContasAsync(ator.UsuarioId, null, offset, limit, ct));
    }

    [HttpPost("/api/me/contas")]
    [HttpPost("/api/v1/me/contas")]
    public async Task<IActionResult> CriarContaPessoal([FromBody] CriarContaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarContaAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpPatch("/api/me/contas/{id:guid}")]
    [HttpPatch("/api/v1/me/contas/{id:guid}")]
    public async Task<IActionResult> EditarContaPessoal(Guid id, [FromBody] AtualizarContaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarContaAsync(ator.UsuarioId, null, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/contas")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/contas")]
    public async Task<IActionResult> ListarContasCasa(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarContasAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/contas")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/contas")]
    public async Task<IActionResult> CriarContaCasa(Guid familiaId, [FromBody] CriarContaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarContaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/contas/{id:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/contas/{id:guid}")]
    public async Task<IActionResult> EditarContaCasa(Guid familiaId, Guid id, [FromBody] AtualizarContaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarContaAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    // --- Lancamentos (Pessoal e Casa) ---
    [HttpGet("/api/me/lancamentos")]
    [HttpGet("/api/v1/me/lancamentos")]
    public async Task<IActionResult> ListarLancamentosPessoais(
        [FromQuery] Guid? contaId = null, [FromQuery] string? natureza = null, [FromQuery] string? busca = null,
        [FromQuery] DateOnly? de = null, [FromQuery] DateOnly? ate = null, [FromQuery] bool lixeira = false,
        [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarLancamentosAsync(ator.UsuarioId, null, new(contaId, natureza, busca, de, ate, lixeira, offset, limit), ct));
    }

    [HttpGet("/api/me/lancamentos/{id:guid}")]
    [HttpGet("/api/v1/me/lancamentos/{id:guid}")]
    public async Task<IActionResult> DetalharLancamentoPessoal(Guid id, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.DetalharLancamentoAsync(ator.UsuarioId, id, ct));
    }

    [HttpPost("/api/me/lancamentos")]
    [HttpPost("/api/v1/me/lancamentos")]
    public async Task<IActionResult> CriarLancamentoPessoal([FromBody] CriarLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarLancamentoAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpPatch("/api/me/lancamentos/{id:guid}")]
    [HttpPatch("/api/v1/me/lancamentos/{id:guid}")]
    public async Task<IActionResult> EditarLancamentoPessoal(Guid id, [FromBody] AtualizarLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarLancamentoAsync(ator.UsuarioId, null, id, chave, dto, ct));
    }

    [HttpPost("/api/me/lancamentos/{id:guid}/exclusoes")]
    [HttpPost("/api/v1/me/lancamentos/{id:guid}/exclusoes")]
    public async Task<IActionResult> ExcluirLancamentoPessoal(Guid id, [FromBody] StatusLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.AlterarLixeiraAsync(ator.UsuarioId, null, id, chave, dto, restaurar: false, ct));
    }

    [HttpPost("/api/me/lancamentos/{id:guid}/restauracoes")]
    [HttpPost("/api/v1/me/lancamentos/{id:guid}/restauracoes")]
    public async Task<IActionResult> RestaurarLancamentoPessoal(Guid id, [FromBody] StatusLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.AlterarLixeiraAsync(ator.UsuarioId, null, id, chave, dto, restaurar: true, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/lancamentos")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/lancamentos")]
    public async Task<IActionResult> ListarLancamentosCasa(
        Guid familiaId, [FromQuery] Guid? contaId = null, [FromQuery] string? natureza = null, [FromQuery] string? busca = null,
        [FromQuery] DateOnly? de = null, [FromQuery] DateOnly? ate = null, [FromQuery] bool lixeira = false,
        [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarLancamentosAsync(ator.UsuarioId, familiaId, new(contaId, natureza, busca, de, ate, lixeira, offset, limit), ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/lancamentos")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/lancamentos")]
    public async Task<IActionResult> CriarLancamentoCasa(Guid familiaId, [FromBody] CriarLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarLancamentoAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/lancamentos/{id:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/lancamentos/{id:guid}")]
    public async Task<IActionResult> EditarLancamentoCasa(Guid familiaId, Guid id, [FromBody] AtualizarLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarLancamentoAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/lancamentos/{id:guid}/exclusoes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/lancamentos/{id:guid}/exclusoes")]
    public async Task<IActionResult> ExcluirLancamentoCasa(Guid familiaId, Guid id, [FromBody] StatusLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.AlterarLixeiraAsync(ator.UsuarioId, familiaId, id, chave, dto, restaurar: false, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/lancamentos/{id:guid}/restauracoes")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/lancamentos/{id:guid}/restauracoes")]
    public async Task<IActionResult> RestaurarLancamentoCasa(Guid familiaId, Guid id, [FromBody] StatusLancamentoDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.AlterarLixeiraAsync(ator.UsuarioId, familiaId, id, chave, dto, restaurar: true, ct));
    }

    // --- Transferencias ---
    [HttpPost("/api/me/transferencias/previas")]
    [HttpPost("/api/v1/me/transferencias/previas")]
    public async Task<IActionResult> PreviaTransferenciaPessoal([FromBody] PreviaTransferenciaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.PreviaTransferenciaAsync(ator.UsuarioId, null, dto, ct));
    }

    [HttpPost("/api/me/transferencias")]
    [HttpPost("/api/v1/me/transferencias")]
    public async Task<IActionResult> TransferirPessoal([FromBody] ExecutarTransferenciaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.TransferirAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/transferencias/previas")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/transferencias/previas")]
    public async Task<IActionResult> PreviaTransferenciaCasa(Guid familiaId, [FromBody] PreviaTransferenciaInputDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.PreviaTransferenciaAsync(ator.UsuarioId, familiaId, dto, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/transferencias")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/transferencias")]
    public async Task<IActionResult> TransferirCasa(Guid familiaId, [FromBody] ExecutarTransferenciaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.TransferirAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    // --- Categorias ---
    [HttpGet("/api/me/categorias")]
    [HttpGet("/api/v1/me/categorias")]
    public async Task<IActionResult> ListarCategoriasPessoais([FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarCategoriasAsync(ator.UsuarioId, null, offset, limit, ct));
    }

    [HttpPost("/api/me/categorias")]
    [HttpPost("/api/v1/me/categorias")]
    public async Task<IActionResult> CriarCategoriaPessoal([FromBody] CriarCategoriaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarCategoriaAsync(ator.UsuarioId, null, chave, dto, ct));
    }

    [HttpPatch("/api/me/categorias/{id:guid}")]
    [HttpPatch("/api/v1/me/categorias/{id:guid}")]
    public async Task<IActionResult> EditarCategoriaPessoal(Guid id, [FromBody] AtualizarCategoriaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarCategoriaAsync(ator.UsuarioId, null, id, chave, dto, ct));
    }

    [HttpGet("/api/familias/{familiaId:guid}/categorias")]
    [HttpGet("/api/v1/familias/{familiaId:guid}/categorias")]
    public async Task<IActionResult> ListarCategoriasCasa(Guid familiaId, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarCategoriasAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPost("/api/familias/{familiaId:guid}/categorias")]
    [HttpPost("/api/v1/familias/{familiaId:guid}/categorias")]
    public async Task<IActionResult> CriarCategoriaCasa(Guid familiaId, [FromBody] CriarCategoriaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.CriarCategoriaAsync(ator.UsuarioId, familiaId, chave, dto, ct));
    }

    [HttpPatch("/api/familias/{familiaId:guid}/categorias/{id:guid}")]
    [HttpPatch("/api/v1/familias/{familiaId:guid}/categorias/{id:guid}")]
    public async Task<IActionResult> EditarCategoriaCasa(Guid familiaId, Guid id, [FromBody] AtualizarCategoriaDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarCategoriaAsync(ator.UsuarioId, familiaId, id, chave, dto, ct));
    }

    // --- Comentarios, Relatorios e Auditoria ---
    [HttpGet("/api/lancamentos/{id:guid}/comentarios")]
    [HttpGet("/api/v1/lancamentos/{id:guid}/comentarios")]
    public async Task<IActionResult> ListarComentarios(Guid id, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarComentariosAsync(ator.UsuarioId, id, offset, limit, ct));
    }

    [HttpPost("/api/lancamentos/{id:guid}/comentarios")]
    [HttpPost("/api/v1/lancamentos/{id:guid}/comentarios")]
    public async Task<IActionResult> Comentar(Guid id, [FromBody] CriarComentarioDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Created((string?)null, await carteira.ComentarAsync(ator.UsuarioId, id, chave, dto, ct));
    }

    [HttpGet("/api/relatorios")]
    [HttpGet("/api/v1/relatorios")]
    public async Task<IActionResult> Relatorio([FromQuery] Guid? familiaId, [FromQuery] string criterio, [FromQuery] DateOnly de, [FromQuery] DateOnly ate, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.GerarRelatorioAsync(ator.UsuarioId, familiaId, criterio, de, ate, ct));
    }

    [HttpGet("/api/auditoria")]
    [HttpGet("/api/v1/auditoria")]
    public async Task<IActionResult> Auditoria([FromQuery] Guid? familiaId = null, [FromQuery] int offset = 0, [FromQuery] int limit = 50, CancellationToken ct = default)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        return Ok(await carteira.ListarAuditoriaAsync(ator.UsuarioId, familiaId, offset, limit, ct));
    }

    [HttpPatch("/api/lancamentos/{id:guid}/comentarios/{comentarioId:guid}")]
    [HttpPatch("/api/v1/lancamentos/{id:guid}/comentarios/{comentarioId:guid}")]
    public async Task<IActionResult> EditarComentario(Guid id, Guid comentarioId, [FromBody] CriarComentarioDTO dto, CancellationToken ct)
    {
        var ator = AutenticacaoJwtHandler.ExtrairAtor(User);
        var chave = RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request);
        return Ok(await carteira.EditarComentarioAsync(ator.UsuarioId, id, comentarioId, chave, dto, ct));
    }
}
