using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;
using NpgsqlTypes;

namespace BackendApi.Repositories;

public sealed class CartaoRepository(BancoDados banco)
{
    public async Task<IReadOnlyList<Cartao>> ListarCartoesAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, usuario_id, nome, limite_centavos, em_aberto_centavos, dia_fechamento, dia_vencimento, revisao, arquivado
            FROM cartoes WHERE usuario_id = @usuarioId
            ORDER BY nome, id OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Cartao>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerCartao(r));
        return lista;
    }

    public async Task<Cartao?> BuscarCartaoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, Guid cartaoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, usuario_id, nome, limite_centavos, em_aberto_centavos, dia_fechamento, dia_vencimento, revisao, arquivado
            FROM cartoes WHERE id = @id AND usuario_id = @usuarioId
            FOR UPDATE
            """, con, tx);
        cmd.Parameters.AddWithValue("id", cartaoId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerCartao(r) : null;
    }

    public async Task InserirCartaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Cartao c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO cartoes (id, usuario_id, nome, limite_centavos, em_aberto_centavos, dia_fechamento, dia_vencimento, revisao)
            VALUES (@id, @usuarioId, @nome, @limite, @aberto, @fech, @venc, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("usuarioId", c.UsuarioId);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("limite", c.LimiteCentavos);
        cmd.Parameters.AddWithValue("aberto", c.EmAbertoCentavos);
        cmd.Parameters.AddWithValue("fech", c.DiaFechamento);
        cmd.Parameters.AddWithValue("venc", c.DiaVencimento);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarCartaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Cartao c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE cartoes SET em_aberto_centavos = @aberto, revisao = @revisao, arquivado = @arquivado WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("aberto", c.EmAbertoCentavos);
        cmd.Parameters.AddWithValue("arquivado", c.Arquivado);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirCompraAsync(NpgsqlConnection con, NpgsqlTransaction tx, CompraCartao c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO compras_cartao (id, cartao_id, usuario_id, descricao, principal_centavos, data_compra, qtd_parcelas, familia_id, classificacao_casa)
            VALUES (@id, @cartaoId, @usuarioId, @descricao, @principal, @dataCompra, @parcelas, @familiaId, @classificacao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("cartaoId", c.CartaoId);
        cmd.Parameters.AddWithValue("usuarioId", c.UsuarioId);
        cmd.Parameters.AddWithValue("descricao", c.Descricao);
        cmd.Parameters.AddWithValue("principal", c.PrincipalCentavos);
        cmd.Parameters.AddWithValue("dataCompra", c.DataCompra);
        cmd.Parameters.AddWithValue("parcelas", c.QtdParcelas);
        cmd.Parameters.AddWithValue("familiaId", (object?)c.FamiliaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("classificacao", (object?)c.ClassificacaoCasa ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<Fatura?> BuscarFaturaPorCicloAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid cartaoId, DateOnly fechamento, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, cartao_id, fechamento, vencimento, encargos_centavos, encargos_pagos_centavos, snapshot_json::text, snapshot_hash, revisao
            FROM faturas WHERE cartao_id = @cartaoId AND fechamento = @fechamento
            """, con, tx);
        cmd.Parameters.AddWithValue("cartaoId", cartaoId);
        cmd.Parameters.AddWithValue("fechamento", fechamento);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerFatura(r) : null;
    }

    public async Task<Fatura?> BuscarFaturaDoUsuarioAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, Guid faturaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT f.id, f.cartao_id, f.fechamento, f.vencimento, f.encargos_centavos, f.encargos_pagos_centavos, f.snapshot_json::text, f.snapshot_hash, f.revisao
            FROM faturas f
            JOIN cartoes c ON c.id = f.cartao_id
            WHERE f.id = @id AND c.usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", faturaId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerFatura(r) : null;
    }

    public async Task<IReadOnlyList<Fatura>> ListarFaturasCartaoAsync(Guid cartaoId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, cartao_id, fechamento, vencimento, encargos_centavos, encargos_pagos_centavos, snapshot_json::text, snapshot_hash, revisao
            FROM faturas WHERE cartao_id = @cartaoId
            ORDER BY fechamento OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("cartaoId", cartaoId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Fatura>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerFatura(r));
        return lista;
    }

    public async Task InserirFaturaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Fatura f, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO faturas (id, cartao_id, fechamento, vencimento, encargos_centavos, encargos_pagos_centavos, snapshot_json, snapshot_hash, revisao)
            VALUES (@id, @cartaoId, @fech, @venc, @enc, @encPagos, @snap, @hash, @rev)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", f.Id);
        cmd.Parameters.AddWithValue("cartaoId", f.CartaoId);
        cmd.Parameters.AddWithValue("fech", f.Fechamento);
        cmd.Parameters.AddWithValue("venc", f.Vencimento);
        cmd.Parameters.AddWithValue("enc", f.EncargosCentavos);
        cmd.Parameters.AddWithValue("encPagos", f.EncargosPagosCentavos);
        cmd.Parameters.Add(new NpgsqlParameter("snap", NpgsqlDbType.Jsonb) { Value = (object?)f.SnapshotJson ?? DBNull.Value });
        cmd.Parameters.AddWithValue("hash", (object?)f.SnapshotHash ?? DBNull.Value);
        cmd.Parameters.AddWithValue("rev", f.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarFaturaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Fatura f, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE faturas
            SET encargos_centavos = @enc, encargos_pagos_centavos = @encPagos,
                snapshot_json = @snap, snapshot_hash = @hash, revisao = @rev
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", f.Id);
        cmd.Parameters.AddWithValue("enc", f.EncargosCentavos);
        cmd.Parameters.AddWithValue("encPagos", f.EncargosPagosCentavos);
        cmd.Parameters.Add(new NpgsqlParameter("snap", NpgsqlDbType.Jsonb) { Value = (object?)f.SnapshotJson ?? DBNull.Value });
        cmd.Parameters.AddWithValue("hash", (object?)f.SnapshotHash ?? DBNull.Value);
        cmd.Parameters.AddWithValue("rev", f.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<ParcelaFatura>> ListarParcelasFaturaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid faturaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, fatura_id, compra_id, numero, descricao, principal_centavos, pago_centavos, estornado_centavos
            FROM parcelas_fatura WHERE fatura_id = @faturaId
            ORDER BY numero, id
            """, con, tx);
        cmd.Parameters.AddWithValue("faturaId", faturaId);
        var lista = new List<ParcelaFatura>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new ParcelaFatura(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetInt32(3), r.GetString(4), r.GetInt64(5), r.GetInt64(6), r.GetInt64(7)));
        return lista;
    }

    public async Task InserirParcelaAsync(NpgsqlConnection con, NpgsqlTransaction tx, ParcelaFatura p, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO parcelas_fatura (id, fatura_id, compra_id, numero, descricao, principal_centavos, pago_centavos, estornado_centavos)
            VALUES (@id, @faturaId, @compraId, @numero, @descricao, @principal, @pago, @estornado)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", p.Id);
        cmd.Parameters.AddWithValue("faturaId", p.FaturaId);
        cmd.Parameters.AddWithValue("compraId", p.CompraId);
        cmd.Parameters.AddWithValue("numero", p.Numero);
        cmd.Parameters.AddWithValue("descricao", p.Descricao);
        cmd.Parameters.AddWithValue("principal", p.PrincipalCentavos);
        cmd.Parameters.AddWithValue("pago", p.PagoCentavos);
        cmd.Parameters.AddWithValue("estornado", p.EstornadoCentavos);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<ParcelaFatura>> ListarParcelasCompraAsync(NpgsqlConnection con, NpgsqlTransaction tx,
        Guid cartaoId, Guid compraId, int aPartirDaParcela, CancellationToken ct)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT p.id, p.fatura_id, p.compra_id, p.numero, p.descricao, p.principal_centavos,
                   p.pago_centavos, p.estornado_centavos
            FROM parcelas_fatura p JOIN faturas f ON f.id = p.fatura_id
            WHERE f.cartao_id = @cartao AND p.compra_id = @compra AND p.numero >= @numero
            ORDER BY p.numero
            """, con, tx);
        cmd.Parameters.AddWithValue("cartao", cartaoId);
        cmd.Parameters.AddWithValue("compra", compraId);
        cmd.Parameters.AddWithValue("numero", aPartirDaParcela);
        var parcelas = new List<ParcelaFatura>();
        await using var reader = await cmd.ExecuteReaderAsync(ct);
        while (await reader.ReadAsync(ct))
            parcelas.Add(new(reader.GetGuid(0), reader.GetGuid(1), reader.GetGuid(2), reader.GetInt32(3),
                reader.GetString(4), reader.GetInt64(5), reader.GetInt64(6), reader.GetInt64(7)));
        return parcelas;
    }

    public async Task AtualizarParcelaAsync(NpgsqlConnection con, NpgsqlTransaction tx, ParcelaFatura p, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE parcelas_fatura SET principal_centavos = @principal, pago_centavos = @pago, estornado_centavos = @estornado WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", p.Id);
        cmd.Parameters.AddWithValue("principal", p.PrincipalCentavos);
        cmd.Parameters.AddWithValue("pago", p.PagoCentavos);
        cmd.Parameters.AddWithValue("estornado", p.EstornadoCentavos);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirEventoFaturaAsync(NpgsqlConnection con, NpgsqlTransaction tx, EventoFatura e, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO eventos_fatura (id, fatura_id, parcela_id, tipo, descricao, principal_centavos, encargos_centavos, data_evento, alocacoes_json)
            VALUES (@id, @faturaId, @parcelaId, @tipo, @descricao, @principal, @encargos, @data, @alocacoes)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", e.Id);
        cmd.Parameters.AddWithValue("faturaId", e.FaturaId);
        cmd.Parameters.AddWithValue("parcelaId", (object?)e.ParcelaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("tipo", e.Tipo);
        cmd.Parameters.AddWithValue("descricao", (object?)e.Descricao ?? DBNull.Value);
        cmd.Parameters.AddWithValue("principal", e.PrincipalCentavos);
        cmd.Parameters.AddWithValue("encargos", e.EncargosCentavos);
        cmd.Parameters.AddWithValue("data", e.DataEvento);
        cmd.Parameters.Add(new NpgsqlParameter("alocacoes", NpgsqlDbType.Jsonb) { Value = (object?)e.AlocacoesJson ?? DBNull.Value });
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<EventoFatura>> ListarEventosFaturaAsync(Guid faturaId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, fatura_id, parcela_id, tipo, descricao, principal_centavos, encargos_centavos, data_evento, alocacoes_json::text
            FROM eventos_fatura WHERE fatura_id = @faturaId
            ORDER BY data_evento, id OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("faturaId", faturaId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<EventoFatura>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
        {
            lista.Add(new EventoFatura(
                r.GetGuid(0), r.GetGuid(1), r.IsDBNull(2) ? null : r.GetGuid(2),
                r.GetString(3), r.IsDBNull(4) ? null : r.GetString(4),
                r.GetInt64(5), r.GetInt64(6), r.GetFieldValue<DateOnly>(7),
                r.IsDBNull(8) ? null : r.GetString(8)));
        }
        return lista;
    }

    public async Task<IReadOnlyList<EventoFatura>> ListarEventosPorUsuarioAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT e.id, e.fatura_id, e.parcela_id, e.tipo, e.descricao, e.principal_centavos, e.encargos_centavos, e.data_evento, e.alocacoes_json::text
            FROM eventos_fatura e
            JOIN faturas f ON f.id = e.fatura_id
            JOIN cartoes c ON c.id = f.cartao_id
            WHERE c.usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        var lista = new List<EventoFatura>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
        {
            lista.Add(new EventoFatura(
                r.GetGuid(0), r.GetGuid(1), r.IsDBNull(2) ? null : r.GetGuid(2),
                r.GetString(3), r.IsDBNull(4) ? null : r.GetString(4),
                r.GetInt64(5), r.GetInt64(6), r.GetFieldValue<DateOnly>(7),
                r.IsDBNull(8) ? null : r.GetString(8)));
        }
        return lista;
    }

    public async Task<IReadOnlyList<CompraCartao>> ListarComprasPorUsuarioAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, cartao_id, usuario_id, descricao, principal_centavos, data_compra, qtd_parcelas, familia_id, classificacao_casa
            FROM compras_cartao WHERE usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        var lista = new List<CompraCartao>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
        {
            lista.Add(new CompraCartao(
                r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetString(3), r.GetInt64(4),
                r.GetFieldValue<DateOnly>(5), r.GetInt32(6),
                r.IsDBNull(7) ? null : r.GetGuid(7), r.IsDBNull(8) ? null : r.GetString(8)));
        }
        return lista;
    }

    public async Task<CompraCartao?> BuscarCompraAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid compraId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, cartao_id, usuario_id, descricao, principal_centavos, data_compra, qtd_parcelas, familia_id, classificacao_casa
            FROM compras_cartao WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", compraId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct)
            ? new CompraCartao(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetString(3), r.GetInt64(4),
                r.GetFieldValue<DateOnly>(5), r.GetInt32(6), r.IsDBNull(7) ? null : r.GetGuid(7), r.IsDBNull(8) ? null : r.GetString(8))
            : null;
    }

    private static Cartao LerCartao(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetInt64(3),
        r.GetInt64(4), r.GetInt32(5), r.GetInt32(6), r.GetInt64(7), r.GetBoolean(8));

    private static Fatura LerFatura(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetFieldValue<DateOnly>(2), r.GetFieldValue<DateOnly>(3),
        r.GetInt64(4), r.GetInt64(5),
        r.IsDBNull(6) ? null : r.GetString(6),
        r.IsDBNull(7) ? null : r.GetString(7),
        r.GetInt64(8));
}
