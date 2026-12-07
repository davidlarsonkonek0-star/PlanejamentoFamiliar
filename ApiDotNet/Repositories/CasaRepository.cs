using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;

namespace BackendApi.Repositories;

public sealed class CasaRepository(BancoDados banco)
{
    public async Task<IReadOnlyList<Compromisso>> ListarCompromissosAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, recorrencia_id, ordem_recorrencia, nome, valor_centavos, pago_centavos,
                   vencimento_original, vencimento, atribuido_id, motivo_cancelamento, revisao
            FROM compromissos
            WHERE familia_id = @familiaId
            ORDER BY vencimento, id
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        var lista = new List<Compromisso>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerCompromisso(r));
        return lista;
    }

    public async Task<Compromisso?> BuscarCompromissoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid id, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, recorrencia_id, ordem_recorrencia, nome, valor_centavos, pago_centavos,
                   vencimento_original, vencimento, atribuido_id, motivo_cancelamento, revisao
            FROM compromissos WHERE id = @id AND familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerCompromisso(r) : null;
    }

    public async Task InserirCompromissoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Compromisso c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO compromissos (
                id, familia_id, recorrencia_id, ordem_recorrencia, nome, valor_centavos, pago_centavos,
                vencimento_original, vencimento, atribuido_id, motivo_cancelamento, revisao
            ) VALUES (
                @id, @familiaId, @recId, @ordem, @nome, @valor, @pago,
                @vencOrig, @venc, @atribuidoId, @motivo, @revisao
            )
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("familiaId", c.FamiliaId);
        cmd.Parameters.AddWithValue("recId", (object?)c.RecorrenciaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("ordem", (object?)c.OrdemRecorrencia ?? DBNull.Value);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("valor", c.ValorCentavos);
        cmd.Parameters.AddWithValue("pago", c.PagoCentavos);
        cmd.Parameters.AddWithValue("vencOrig", c.VencimentoOriginal);
        cmd.Parameters.AddWithValue("venc", c.Vencimento);
        cmd.Parameters.AddWithValue("atribuidoId", (object?)c.AtribuidoId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("motivo", (object?)c.MotivoCancelamento ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarCompromissoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Compromisso c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE compromissos
            SET nome = @nome, valor_centavos = @valor, pago_centavos = @pago,
                vencimento = @venc, motivo_cancelamento = @motivo, revisao = @revisao
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("valor", c.ValorCentavos);
        cmd.Parameters.AddWithValue("pago", c.PagoCentavos);
        cmd.Parameters.AddWithValue("venc", c.Vencimento);
        cmd.Parameters.AddWithValue("motivo", (object?)c.MotivoCancelamento ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirPagamentoCasaAsync(NpgsqlConnection con, NpgsqlTransaction tx, PagamentoCasa p, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO pagamentos_casa (id, familia_id, compromisso_id, autor_id, classificacao, valor_centavos, data_pagamento, reembolso_id)
            VALUES (@id, @familiaId, @compromissoId, @autorId, @classificacao, @valor, @data, @reembolsoId)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", p.Id);
        cmd.Parameters.AddWithValue("familiaId", p.FamiliaId);
        cmd.Parameters.AddWithValue("compromissoId", p.CompromissoId);
        cmd.Parameters.AddWithValue("autorId", p.AutorId);
        cmd.Parameters.AddWithValue("classificacao", p.Classificacao);
        cmd.Parameters.AddWithValue("valor", p.ValorCentavos);
        cmd.Parameters.AddWithValue("data", p.DataPagamento);
        cmd.Parameters.AddWithValue("reembolsoId", (object?)p.ReembolsoId ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<PagamentoCasa>> ListarPagamentosCasaAsync(Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, compromisso_id, autor_id, classificacao, valor_centavos, data_pagamento, reembolso_id
            FROM pagamentos_casa WHERE familia_id = @familiaId
            ORDER BY data_pagamento DESC, id OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<PagamentoCasa>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
        {
            lista.Add(new PagamentoCasa(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetGuid(3),
                r.GetString(4), r.GetInt64(5), r.GetFieldValue<DateOnly>(6), r.IsDBNull(7) ? null : r.GetGuid(7)));
        }
        return lista;
    }

    public async Task<IReadOnlyList<Reembolso>> ListarReembolsosAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, beneficiario_id, pagamento_casa_id, conta_destino_pessoal_id, principal_centavos, quitado_centavos, revisao
            FROM reembolsos WHERE familia_id = @familiaId
            ORDER BY criado_em DESC, id
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        var lista = new List<Reembolso>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerReembolso(r));
        return lista;
    }

    public async Task<Reembolso?> BuscarReembolsoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid id, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, beneficiario_id, pagamento_casa_id, conta_destino_pessoal_id, principal_centavos, quitado_centavos, revisao
            FROM reembolsos WHERE id = @id AND familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerReembolso(r) : null;
    }

    public async Task InserirReembolsoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Reembolso rb, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO reembolsos (id, familia_id, beneficiario_id, pagamento_casa_id, conta_destino_pessoal_id, principal_centavos, quitado_centavos, revisao)
            VALUES (@id, @familiaId, @beneficiarioId, @pagamentoId, @contaDestinoId, @principal, @quitado, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", rb.Id);
        cmd.Parameters.AddWithValue("familiaId", rb.FamiliaId);
        cmd.Parameters.AddWithValue("beneficiarioId", rb.BeneficiarioId);
        cmd.Parameters.AddWithValue("pagamentoId", rb.PagamentoCasaId);
        cmd.Parameters.AddWithValue("contaDestinoId", (object?)rb.ContaDestinoPessoalId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("principal", rb.PrincipalCentavos);
        cmd.Parameters.AddWithValue("quitado", rb.QuitadoCentavos);
        cmd.Parameters.AddWithValue("revisao", rb.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarReembolsoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Reembolso rb, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE reembolsos SET quitado_centavos = @quitado, revisao = @revisao WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", rb.Id);
        cmd.Parameters.AddWithValue("quitado", rb.QuitadoCentavos);
        cmd.Parameters.AddWithValue("revisao", rb.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirDevolucaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, DevolucaoReembolso d, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO devolucoes_reembolso (id, reembolso_id, conta_casa_id, valor_centavos, data_devolucao)
            VALUES (@id, @reembolsoId, @contaCasaId, @valor, @data)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", d.Id);
        cmd.Parameters.AddWithValue("reembolsoId", d.ReembolsoId);
        cmd.Parameters.AddWithValue("contaCasaId", d.ContaCasaId);
        cmd.Parameters.AddWithValue("valor", d.ValorCentavos);
        cmd.Parameters.AddWithValue("data", d.DataDevolucao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<DevolucaoReembolso>> ListarDevolucoesAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid reembolsoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, reembolso_id, conta_casa_id, valor_centavos, data_devolucao
            FROM devolucoes_reembolso WHERE reembolso_id = @id
            ORDER BY data_devolucao DESC, id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", reembolsoId);
        var lista = new List<DevolucaoReembolso>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new DevolucaoReembolso(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetInt64(3), r.GetFieldValue<DateOnly>(4)));
        return lista;
    }

    // --- Recorrencias ---
    public async Task<IReadOnlyList<Recorrencia>> ListarRecorrenciasAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, nome, dia_ancora, cancelada, revisao
            FROM recorrencias WHERE familia_id = @familiaId
            ORDER BY nome, id
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        var lista = new List<Recorrencia>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new Recorrencia(r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetInt32(3), r.GetBoolean(4), r.GetInt64(5)));
        return lista;
    }

    public async Task<Recorrencia?> BuscarRecorrenciaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid id, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, nome, dia_ancora, cancelada, revisao
            FROM recorrencias WHERE id = @id AND familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? new Recorrencia(r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetInt32(3), r.GetBoolean(4), r.GetInt64(5)) : null;
    }

    public async Task InserirRecorrenciaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Recorrencia rec, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO recorrencias (id, familia_id, nome, dia_ancora, cancelada, revisao)
            VALUES (@id, @familiaId, @nome, @dia, @cancelada, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", rec.Id);
        cmd.Parameters.AddWithValue("familiaId", rec.FamiliaId);
        cmd.Parameters.AddWithValue("nome", rec.Nome);
        cmd.Parameters.AddWithValue("dia", rec.DiaAncora);
        cmd.Parameters.AddWithValue("cancelada", rec.Cancelada);
        cmd.Parameters.AddWithValue("revisao", rec.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarRecorrenciaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Recorrencia rec, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE recorrencias SET nome = @nome, dia_ancora = @dia, cancelada = @cancelada, revisao = @revisao WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", rec.Id);
        cmd.Parameters.AddWithValue("nome", rec.Nome);
        cmd.Parameters.AddWithValue("dia", rec.DiaAncora);
        cmd.Parameters.AddWithValue("cancelada", rec.Cancelada);
        cmd.Parameters.AddWithValue("revisao", rec.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<Compromisso>> ListarOcorrenciasRecorrenciaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid recorrenciaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, recorrencia_id, ordem_recorrencia, nome, valor_centavos, pago_centavos,
                   vencimento_original, vencimento, atribuido_id, motivo_cancelamento, revisao
            FROM compromissos WHERE recorrencia_id = @recId
            ORDER BY ordem_recorrencia, vencimento_original
            """, con, tx);
        cmd.Parameters.AddWithValue("recId", recorrenciaId);
        var lista = new List<Compromisso>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerCompromisso(r));
        return lista;
    }

    private static Compromisso LerCompromisso(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.IsDBNull(2) ? null : r.GetGuid(2), r.IsDBNull(3) ? null : r.GetInt32(3),
        r.GetString(4), r.GetInt64(5), r.GetInt64(6), r.GetFieldValue<DateOnly>(7), r.GetFieldValue<DateOnly>(8),
        r.IsDBNull(9) ? null : r.GetGuid(9), r.IsDBNull(10) ? null : r.GetString(10), r.GetInt64(11));

    private static Reembolso LerReembolso(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetGuid(3), r.IsDBNull(4) ? null : r.GetGuid(4),
        r.GetInt64(5), r.GetInt64(6), r.GetInt64(7));
}
