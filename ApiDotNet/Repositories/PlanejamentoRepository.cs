using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;

namespace BackendApi.Repositories;

public sealed class PlanejamentoRepository(BancoDados banco)
{
    public async Task<IReadOnlyList<Meta>> ListarMetasAsync(string escopoTipo, Guid donoId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, alvo_centavos, guardado_centavos, data_alvo, modalidade, revisao
            FROM metas
            WHERE escopo_tipo = @escopo AND {coluna} = @donoId
            ORDER BY nome, id OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Meta>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerMeta(r));
        return lista;
    }

    public async Task<Meta?> BuscarMetaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, Guid id, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, alvo_centavos, guardado_centavos, data_alvo, modalidade, revisao
            FROM metas WHERE id = @id AND escopo_tipo = @escopo AND {coluna} = @donoId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerMeta(r) : null;
    }

    public async Task InserirMetaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Meta m, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO metas (id, escopo_tipo, usuario_id, familia_id, nome, alvo_centavos, guardado_centavos, data_alvo, modalidade, revisao)
            VALUES (@id, @escopo, @usuarioId, @familiaId, @nome, @alvo, @guardado, @dataAlvo, @modalidade, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", m.Id);
        cmd.Parameters.AddWithValue("escopo", m.EscopoTipo);
        cmd.Parameters.AddWithValue("usuarioId", (object?)m.UsuarioId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("familiaId", (object?)m.FamiliaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("nome", m.Nome);
        cmd.Parameters.AddWithValue("alvo", m.AlvoCentavos);
        cmd.Parameters.AddWithValue("guardado", m.GuardadoCentavos);
        cmd.Parameters.AddWithValue("dataAlvo", (object?)m.DataAlvo ?? DBNull.Value);
        cmd.Parameters.AddWithValue("modalidade", m.Modalidade);
        cmd.Parameters.AddWithValue("revisao", m.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarMetaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Meta m, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE metas SET guardado_centavos = @guardado, revisao = @revisao WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", m.Id);
        cmd.Parameters.AddWithValue("guardado", m.GuardadoCentavos);
        cmd.Parameters.AddWithValue("revisao", m.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<AporteMeta?> MarcarAporteEstornadoAsync(NpgsqlConnection con, NpgsqlTransaction tx,
        Guid metaId, Guid aporteId, DateTimeOffset agora, CancellationToken ct)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE aportes_metas SET estornado_em = @agora
            WHERE meta_id = @meta AND id = @aporte AND estornado_em IS NULL
            RETURNING valor_centavos, data_aporte, transferencia_id
            """, con, tx);
        cmd.Parameters.AddWithValue("agora", agora);
        cmd.Parameters.AddWithValue("meta", metaId);
        cmd.Parameters.AddWithValue("aporte", aporteId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct)
            ? new(aporteId, metaId, r.GetInt64(0), r.GetFieldValue<DateOnly>(1), r.IsDBNull(2) ? null : r.GetGuid(2))
            : null;
    }

    public async Task InserirAporteAsync(NpgsqlConnection con, NpgsqlTransaction tx, AporteMeta a, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO aportes_metas (id, meta_id, valor_centavos, data_aporte, transferencia_id)
            VALUES (@id, @metaId, @valor, @data, @transfId)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", a.Id);
        cmd.Parameters.AddWithValue("metaId", a.MetaId);
        cmd.Parameters.AddWithValue("valor", a.ValorCentavos);
        cmd.Parameters.AddWithValue("data", a.DataAporte);
        cmd.Parameters.AddWithValue("transfId", (object?)a.TransferenciaId ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<Orcamento>> ListarOrcamentosAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, DateOnly mes, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, categoria_id, mes, limite_centavos, alerta_percentual, revisao
            FROM orcamentos WHERE escopo_tipo = @escopo AND {coluna} = @donoId AND mes = @mes
            """, con, tx);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("mes", mes);
        var lista = new List<Orcamento>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerOrcamento(r));
        return lista;
    }

    public async Task<Orcamento?> BuscarOrcamentoAsync(NpgsqlConnection con, NpgsqlTransaction tx, string escopoTipo, Guid donoId, Guid categoriaId, DateOnly mes, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, categoria_id, mes, limite_centavos, alerta_percentual, revisao
            FROM orcamentos WHERE escopo_tipo = @escopo AND {coluna} = @donoId AND categoria_id = @categoriaId AND mes = @mes
            """, con, tx);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("categoriaId", categoriaId);
        cmd.Parameters.AddWithValue("mes", mes);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerOrcamento(r) : null;
    }

    public async Task SalvarOrcamentoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Orcamento o, bool inserir, CancellationToken ct = default)
    {
        if (inserir)
        {
            await using var cmd = new NpgsqlCommand("""
                INSERT INTO orcamentos (id, escopo_tipo, usuario_id, familia_id, categoria_id, mes, limite_centavos, alerta_percentual, revisao)
                VALUES (@id, @escopo, @usuarioId, @familiaId, @categoriaId, @mes, @limite, @alerta, @revisao)
                """, con, tx);
            cmd.Parameters.AddWithValue("id", o.Id);
            cmd.Parameters.AddWithValue("escopo", o.EscopoTipo);
            cmd.Parameters.AddWithValue("usuarioId", (object?)o.UsuarioId ?? DBNull.Value);
            cmd.Parameters.AddWithValue("familiaId", (object?)o.FamiliaId ?? DBNull.Value);
            cmd.Parameters.AddWithValue("categoriaId", o.CategoriaId);
            cmd.Parameters.AddWithValue("mes", o.Mes);
            cmd.Parameters.AddWithValue("limite", o.LimiteCentavos);
            cmd.Parameters.AddWithValue("alerta", o.AlertaPercentual);
            cmd.Parameters.AddWithValue("revisao", o.Revisao);
            await cmd.ExecuteNonQueryAsync(ct);
        }
        else
        {
            await using var cmd = new NpgsqlCommand("""
                UPDATE orcamentos SET limite_centavos = @limite, alerta_percentual = @alerta, revisao = @revisao WHERE id = @id
                """, con, tx);
            cmd.Parameters.AddWithValue("id", o.Id);
            cmd.Parameters.AddWithValue("limite", o.LimiteCentavos);
            cmd.Parameters.AddWithValue("alerta", o.AlertaPercentual);
            cmd.Parameters.AddWithValue("revisao", o.Revisao);
            await cmd.ExecuteNonQueryAsync(ct);
        }
    }

    private static Meta LerMeta(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1),
        r.IsDBNull(2) ? null : r.GetGuid(2),
        r.IsDBNull(3) ? null : r.GetGuid(3),
        r.GetString(4), r.GetInt64(5), r.GetInt64(6),
        r.IsDBNull(7) ? null : r.GetFieldValue<DateOnly>(7),
        r.GetString(8), r.GetInt64(9));

    private static Orcamento LerOrcamento(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1),
        r.IsDBNull(2) ? null : r.GetGuid(2),
        r.IsDBNull(3) ? null : r.GetGuid(3),
        r.GetGuid(4), r.GetFieldValue<DateOnly>(5),
        r.GetInt64(6), r.GetInt32(7), r.GetInt64(8));
}
