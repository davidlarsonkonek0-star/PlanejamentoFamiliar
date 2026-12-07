using System.Text.Json;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Repositories;
using Npgsql;

namespace BackendApi.Services;

public sealed class ComandoService(BancoDados banco, AuditoriaRepository auditoria)
{
    public async Task<ResultadoComandoDTO<T>> ExecutarAsync<T>(
        Guid usuarioId,
        string escopo,
        Guid? chaveIdempotencia,
        string acao,
        object payload,
        Func<NpgsqlConnection, NpgsqlTransaction, Task<(T Recurso, long Versao)>> operacao,
        CancellationToken ct = default)
    {
        return await banco.ExecutarEmTransacaoAsync(async (con, tx) =>
        {
            await using (var lockEscopo = new NpgsqlCommand(
                "SELECT pg_advisory_xact_lock(hashtextextended(@escopo, 1088))", con, tx))
            {
                lockEscopo.Parameters.AddWithValue("escopo", escopo);
                await lockEscopo.ExecuteNonQueryAsync(ct);
            }

            if (chaveIdempotencia is { } chaveLock)
            {
                await using var lockChave = new NpgsqlCommand(
                    "SELECT pg_advisory_xact_lock(hashtextextended(@chave, 1089))", con, tx);
                lockChave.Parameters.AddWithValue("chave", $"{usuarioId}:{chaveLock}");
                await lockChave.ExecuteNonQueryAsync(ct);
            }
            var digital = RegrasFinanceiras.GerarImpressaoDigital(escopo, acao, payload);
            if (chaveIdempotencia is { } chave)
            {
                var anterior = await auditoria.BuscarIdempotenciaAsync(con, tx, usuarioId, chave, ct);
                if (anterior is not null)
                {
                    if (anterior.Value.ImpressaoDigital != digital)
                        throw ErroApi.Conflito("CHAVE_REUTILIZADA", "A chave de idempotência já foi utilizada com outro conteúdo.");
                    return JsonSerializer.Deserialize<ResultadoComandoDTO<T>>(anterior.Value.RespostaJson, RegrasFinanceiras.OpcoesJson)!;
                }
            }

            var (recurso, versao) = await operacao(con, tx);
            var recibo = chaveIdempotencia ?? Guid.NewGuid();
            var revisao = await auditoria.RegistrarAsync(con, tx, escopo, usuarioId, recibo, acao, new { versao }, ct);

            var resultado = new ResultadoComandoDTO<T>(recurso, versao, revisao, recibo, "CONFIRMADO");
            if (chaveIdempotencia is { } chaveSalvar)
                await auditoria.SalvarIdempotenciaAsync(con, tx, usuarioId, chaveSalvar, digital, resultado, ct);

            return resultado;
        }, ct);
    }
}
