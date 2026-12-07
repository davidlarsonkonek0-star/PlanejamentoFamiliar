using System.Text;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Services;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace BackendApi.Controllers;

[ApiController]
[Authorize]
[Route("api")]
[Route("api/v1")]
public sealed class PortabilidadeController(PortabilidadeService arquivos, SincronizacaoService sync, CarteiraService carteira)
    : ControllerBase
{
    [HttpGet("sync/mudancas")]
    public async Task<IActionResult> Mudancas(CancellationToken ct, long cursor = 0, int limite = 100) =>
        Ok(await sync.MudancasAsync(UsuarioId(), cursor, limite, ct));

    [HttpPost("sync/lotes")]
    public async Task<IActionResult> Aplicar(LoteOffline lote, CancellationToken ct) =>
        Ok(await sync.AplicarAsync(UsuarioId(), lote, ct));

    [HttpGet("me/lancamentos/exportacoes/csv")]
    public async Task<IActionResult> Csv(Guid contaId, CancellationToken ct) =>
        File(Encoding.UTF8.GetBytes(await arquivos.ExportarCsvAsync(UsuarioId(), contaId, ct)), "text/csv; charset=utf-8", "lancamentos.csv");

    [HttpPost("me/lancamentos/importacoes/csv")]
    public async Task<IActionResult> Importar(ImportarCsvDTO dto, CancellationToken ct) =>
        Ok(await arquivos.ImportarAsync(UsuarioId(), ChaveObrigatoria(), dto.ContaId, dto.Csv, ct));

    [HttpPost("me/backups")]
    public async Task<IActionResult> Backup(CriarBackupDTO dto, CancellationToken ct) =>
        Ok(new { backup = await arquivos.CriarBackupAsync(UsuarioId(), dto, ct) });

    [HttpPost("me/backups/restauracoes")]
    public async Task<IActionResult> Restaurar(RestaurarBackupDTO dto, CancellationToken ct) =>
        Ok(await arquivos.RestaurarAsync(UsuarioId(), ChaveObrigatoria(), dto, ct));

    [HttpGet("relatorios/exportacoes/pdf")]
    public async Task<IActionResult> Pdf(Guid? familiaId, DateOnly de, DateOnly ate, CancellationToken ct, string criterio = "CAIXA")
    {
        var relatorio = await carteira.GerarRelatorioAsync(UsuarioId(), familiaId, criterio, de, ate, ct);
        return File(RelatorioPdf.Gerar(relatorio, de, ate), "application/pdf", "relatorio.pdf");
    }

    private Guid UsuarioId() => AutenticacaoJwtHandler.ExtrairAtor(User).UsuarioId;

    private Guid ChaveObrigatoria() => RegrasFinanceiras.LerChaveIdempotenciaOpcional(Request)
        ?? throw ErroApi.Validacao("Idempotency-Key", "Envie um UUID para evitar importar o mesmo arquivo duas vezes.");
}
