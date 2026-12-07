using System.Text.Json;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;
using NpgsqlTypes;

namespace BackendApi.Repositories;

public sealed class AuditoriaRepository(BancoDados banco)
{
    public async Task<long> RegistrarAsync(NpgsqlConnection con, NpgsqlTransaction tx, string escopo, Guid usuarioId,
        Guid? chaveComando, string acao, object? detalhes = null, CancellationToken ct = default)
    {
        var json = JsonSerializer.Serialize(detalhes ?? new { }, RegrasFinanceiras.OpcoesJson);
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO auditoria (escopo, usuario_id, chave_comando, acao, detalhes_json)
            VALUES (@escopo, @usuarioId, @chave, @acao, @detalhes)
            RETURNING id
            """, con, tx);
        cmd.Parameters.AddWithValue("escopo", escopo);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("chave", (object?)chaveComando ?? DBNull.Value);
        cmd.Parameters.AddWithValue("acao", acao);
        cmd.Parameters.Add(new NpgsqlParameter("detalhes", NpgsqlDbType.Jsonb) { Value = json });
        return (long)(await cmd.ExecuteScalarAsync(ct))!;
    }

    public async Task<(string ImpressaoDigital, string RespostaJson)?> BuscarIdempotenciaAsync(
        NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId, Guid chaveComando, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT impressao_digital, resposta_json::text
            FROM idempotencia_comandos
            WHERE usuario_id = @usuarioId AND chave_comando = @chave
            """, con, tx);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("chave", chaveComando);
        await using var reader = await cmd.ExecuteReaderAsync(ct);
        if (!await reader.ReadAsync(ct))
            return null;
        return (reader.GetString(0), reader.GetString(1));
    }

    public async Task SalvarIdempotenciaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId,
        Guid chaveComando, string impressaoDigital, object resposta, CancellationToken ct = default)
    {
        var json = JsonSerializer.Serialize(resposta, RegrasFinanceiras.OpcoesJson);
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO idempotencia_comandos (usuario_id, chave_comando, impressao_digital, resposta_json)
            VALUES (@usuarioId, @chave, @digital, @resposta)
            ON CONFLICT (usuario_id, chave_comando) DO NOTHING
            """, con, tx);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("chave", chaveComando);
        cmd.Parameters.AddWithValue("digital", impressaoDigital);
        cmd.Parameters.Add(new NpgsqlParameter("resposta", NpgsqlDbType.Jsonb) { Value = json });
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<RegistroAuditoria>> ListarPorEscopoAsync(string escopo, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, escopo, usuario_id, chave_comando, acao, detalhes_json::text, ocorrido_em
            FROM auditoria
            WHERE escopo = @escopo
            ORDER BY id DESC
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("escopo", escopo);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);

        var lista = new List<RegistroAuditoria>();
        await using var reader = await cmd.ExecuteReaderAsync(ct);
        while (await reader.ReadAsync(ct))
        {
            lista.Add(new RegistroAuditoria(
                reader.GetInt64(0),
                reader.GetString(1),
                reader.GetGuid(2),
                reader.IsDBNull(3) ? null : reader.GetGuid(3),
                reader.GetString(4),
                reader.GetString(5),
                reader.GetFieldValue<DateTimeOffset>(6)));
        }
        return lista;
    }

    public static PaginaDTO<T> Paginar<T>(IReadOnlyList<T> itensBuscados, int offset, int limit)
    {
        var temProximo = itensBuscados.Count > limit;
        var pagina = temProximo ? itensBuscados.Take(limit).ToArray() : itensBuscados;
        return new PaginaDTO<T>(pagina, temProximo ? offset + limit : null);
    }
}
