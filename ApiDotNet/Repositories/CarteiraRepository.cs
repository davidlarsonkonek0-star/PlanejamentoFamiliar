using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;
using NpgsqlTypes;

namespace BackendApi.Repositories;

public sealed class CarteiraRepository(BancoDados banco)
{
    public async Task<IReadOnlyList<Conta>> ListarContasAsync(string escopoTipo, Guid donoId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, tipo, moeda, saldo_inicial_centavos, saldo_centavos, arquivada, revisao
            FROM contas
            WHERE escopo_tipo = @escopo AND {coluna} = @donoId
            ORDER BY nome, id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Conta>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerConta(r));
        return lista;
    }

    public async Task<IReadOnlyList<Conta>> ListarTodasContasAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, tipo, moeda, saldo_inicial_centavos, saldo_centavos, arquivada, revisao
            FROM contas
            WHERE escopo_tipo = @escopo AND {coluna} = @donoId
            ORDER BY nome, id
            """, con, tx);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        var lista = new List<Conta>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerConta(r));
        return lista;
    }

    public async Task<Conta?> BuscarContaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, Guid contaId, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, tipo, moeda, saldo_inicial_centavos, saldo_centavos, arquivada, revisao
            FROM contas
            WHERE id = @id AND escopo_tipo = @escopo AND {coluna} = @donoId
            {(tx is null ? "" : "FOR UPDATE")}
            """, con, tx);
        cmd.Parameters.AddWithValue("id", contaId);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerConta(r) : null;
    }

    public async Task InserirContaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Conta c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO contas (id, escopo_tipo, usuario_id, familia_id, nome, tipo, moeda, saldo_inicial_centavos, saldo_centavos, arquivada, revisao)
            VALUES (@id, @escopo, @usuarioId, @familiaId, @nome, @tipo, @moeda, @inicial, @saldo, @arquivada, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("escopo", c.EscopoTipo);
        cmd.Parameters.AddWithValue("usuarioId", (object?)c.UsuarioId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("familiaId", (object?)c.FamiliaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("tipo", c.Tipo);
        cmd.Parameters.AddWithValue("moeda", c.Moeda);
        cmd.Parameters.AddWithValue("inicial", c.SaldoInicialCentavos);
        cmd.Parameters.AddWithValue("saldo", c.SaldoCentavos);
        cmd.Parameters.AddWithValue("arquivada", c.Arquivada);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarContaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Conta c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE contas
            SET nome = @nome, arquivada = @arquivada, saldo_centavos = @saldo, revisao = @revisao
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("arquivada", c.Arquivada);
        cmd.Parameters.AddWithValue("saldo", c.SaldoCentavos);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    // --- Categorias ---
    public async Task<IReadOnlyList<Categoria>> ListarCategoriasAsync(string escopoTipo, Guid donoId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, natureza, arquivada, revisao
            FROM categorias
            WHERE escopo_tipo = @escopo AND {coluna} = @donoId
            ORDER BY nome, id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Categoria>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerCategoria(r));
        return lista;
    }

    public async Task<Categoria?> BuscarCategoriaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, Guid categoriaId, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, nome, natureza, arquivada, revisao
            FROM categorias WHERE id = @id AND escopo_tipo = @escopo AND {coluna} = @donoId
            {(tx is null ? "" : "FOR UPDATE")}
            """, con, tx);
        cmd.Parameters.AddWithValue("id", categoriaId);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerCategoria(r) : null;
    }

    public async Task InserirCategoriaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Categoria c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO categorias (id, escopo_tipo, usuario_id, familia_id, nome, natureza, arquivada, revisao)
            VALUES (@id, @escopo, @usuarioId, @familiaId, @nome, @natureza, @arquivada, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("escopo", c.EscopoTipo);
        cmd.Parameters.AddWithValue("usuarioId", (object?)c.UsuarioId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("familiaId", (object?)c.FamiliaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("natureza", c.Natureza);
        cmd.Parameters.AddWithValue("arquivada", c.Arquivada);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarCategoriaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Categoria c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE categorias SET nome = @nome, arquivada = @arquivada, revisao = @revisao WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("nome", c.Nome);
        cmd.Parameters.AddWithValue("arquivada", c.Arquivada);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    // --- Lancamentos ---
    public async Task<IReadOnlyList<Lancamento>> ListarLancamentosAsync(string escopoTipo, Guid donoId, FiltroLancamentoDTO f, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, conta_id, categoria_id, natureza, valor_centavos,
                   competencia, efetivacao, observacao, motivo, autor_id, vinculo_operacao_id, excluido, revisao
            FROM lancamentos
            WHERE escopo_tipo = @escopo
              AND {coluna} = @donoId
              AND excluido = @lixeira
              AND (@contaId IS NULL OR conta_id = @contaId)
              AND (@natureza IS NULL OR natureza = @natureza)
              AND (@de IS NULL OR competencia >= @de)
              AND (@ate IS NULL OR competencia <= @ate)
              AND (@busca IS NULL OR strpos(lower(COALESCE(observacao, '')), lower(@busca)) > 0)
            ORDER BY competencia DESC, id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        cmd.Parameters.AddWithValue("lixeira", f.Lixeira);
        cmd.Parameters.Add(new NpgsqlParameter("contaId", NpgsqlDbType.Uuid) { Value = (object?)f.ContaId ?? DBNull.Value });
        cmd.Parameters.Add(new NpgsqlParameter("natureza", NpgsqlDbType.Varchar) { Value = (object?)f.Natureza ?? DBNull.Value });
        cmd.Parameters.Add(new NpgsqlParameter("de", NpgsqlDbType.Date) { Value = (object?)f.De ?? DBNull.Value });
        cmd.Parameters.Add(new NpgsqlParameter("ate", NpgsqlDbType.Date) { Value = (object?)f.Ate ?? DBNull.Value });
        cmd.Parameters.Add(new NpgsqlParameter("busca", NpgsqlDbType.Varchar) { Value = string.IsNullOrWhiteSpace(f.Busca) ? DBNull.Value : f.Busca.Trim() });
        cmd.Parameters.AddWithValue("offset", f.Offset);
        cmd.Parameters.AddWithValue("limit", f.Limit + 1);

        var lista = new List<Lancamento>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerLancamento(r));
        return lista;
    }

    public async Task<IReadOnlyList<Lancamento>> ListarLancamentosPeriodoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, conta_id, categoria_id, natureza, valor_centavos,
                   competencia, efetivacao, observacao, motivo, autor_id, vinculo_operacao_id, excluido, revisao
            FROM lancamentos
            WHERE escopo_tipo = @escopo AND {coluna} = @donoId AND excluido = FALSE
            """, con, tx);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        var lista = new List<Lancamento>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerLancamento(r));
        return lista;
    }

    public async Task<Lancamento?> BuscarLancamentoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, string escopoTipo, Guid donoId, Guid id, CancellationToken ct = default)
    {
        var coluna = escopoTipo == "PESSOAL" ? "usuario_id" : "familia_id";
        await using var cmd = new NpgsqlCommand($"""
            SELECT id, escopo_tipo, usuario_id, familia_id, conta_id, categoria_id, natureza, valor_centavos,
                   competencia, efetivacao, observacao, motivo, autor_id, vinculo_operacao_id, excluido, revisao
            FROM lancamentos
            WHERE id = @id AND escopo_tipo = @escopo AND {coluna} = @donoId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("escopo", escopoTipo);
        cmd.Parameters.AddWithValue("donoId", donoId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerLancamento(r) : null;
    }

    public async Task<Lancamento?> BuscarLancamentoPorIdAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid id, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, escopo_tipo, usuario_id, familia_id, conta_id, categoria_id, natureza, valor_centavos,
                   competencia, efetivacao, observacao, motivo, autor_id, vinculo_operacao_id, excluido, revisao
            FROM lancamentos WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerLancamento(r) : null;
    }

    public async Task InserirLancamentoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Lancamento l, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO lancamentos (
                id, escopo_tipo, usuario_id, familia_id, conta_id, categoria_id, natureza, valor_centavos,
                competencia, efetivacao, observacao, motivo, autor_id, vinculo_operacao_id, excluido, revisao
            ) VALUES (
                @id, @escopo, @usuarioId, @familiaId, @contaId, @categoriaId, @natureza, @valor,
                @competencia, @efetivacao, @observacao, @motivo, @autorId, @vinculoId, @excluido, @revisao
            )
            """, con, tx);
        cmd.Parameters.AddWithValue("id", l.Id);
        cmd.Parameters.AddWithValue("escopo", l.EscopoTipo);
        cmd.Parameters.AddWithValue("usuarioId", (object?)l.UsuarioId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("familiaId", (object?)l.FamiliaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("contaId", l.ContaId);
        cmd.Parameters.AddWithValue("categoriaId", (object?)l.CategoriaId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("natureza", l.Natureza);
        cmd.Parameters.AddWithValue("valor", l.ValorCentavos);
        cmd.Parameters.AddWithValue("competencia", l.Competencia);
        cmd.Parameters.AddWithValue("efetivacao", (object?)l.Efetivacao ?? DBNull.Value);
        cmd.Parameters.AddWithValue("observacao", (object?)l.Observacao ?? DBNull.Value);
        cmd.Parameters.AddWithValue("motivo", (object?)l.Motivo ?? DBNull.Value);
        cmd.Parameters.AddWithValue("autorId", l.AutorId);
        cmd.Parameters.AddWithValue("vinculoId", (object?)l.VinculoOperacaoId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("excluido", l.Excluido);
        cmd.Parameters.AddWithValue("revisao", l.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarLancamentoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Lancamento l, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE lancamentos
            SET valor_centavos = @valor, competencia = @competencia, efetivacao = @efetivacao,
                observacao = @observacao, motivo = @motivo, excluido = @excluido, revisao = @revisao
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", l.Id);
        cmd.Parameters.AddWithValue("valor", l.ValorCentavos);
        cmd.Parameters.AddWithValue("competencia", l.Competencia);
        cmd.Parameters.AddWithValue("efetivacao", (object?)l.Efetivacao ?? DBNull.Value);
        cmd.Parameters.AddWithValue("observacao", (object?)l.Observacao ?? DBNull.Value);
        cmd.Parameters.AddWithValue("motivo", (object?)l.Motivo ?? DBNull.Value);
        cmd.Parameters.AddWithValue("excluido", l.Excluido);
        cmd.Parameters.AddWithValue("revisao", l.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    // --- Comentarios ---
    public async Task<IReadOnlyList<ComentarioLancamento>> ListarComentariosAsync(Guid lancamentoId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, lancamento_id, autor_id, texto, instante, editado_em
            FROM comentarios_lancamentos
            WHERE lancamento_id = @id
            ORDER BY instante, id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("id", lancamentoId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<ComentarioLancamento>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new ComentarioLancamento(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetString(3), r.GetFieldValue<DateTimeOffset>(4),
                r.IsDBNull(5) ? null : r.GetFieldValue<DateTimeOffset>(5)));
        return lista;
    }

    public async Task InserirComentarioAsync(NpgsqlConnection con, NpgsqlTransaction tx, ComentarioLancamento c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO comentarios_lancamentos (id, lancamento_id, autor_id, texto, instante)
            VALUES (@id, @lancamentoId, @autorId, @texto, @instante)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("lancamentoId", c.LancamentoId);
        cmd.Parameters.AddWithValue("autorId", c.AutorId);
        cmd.Parameters.AddWithValue("texto", c.Texto);
        cmd.Parameters.AddWithValue("instante", c.Instante);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<DateTimeOffset?> EditarComentarioAsync(NpgsqlConnection con, NpgsqlTransaction tx,
        Guid lancamentoId, Guid comentarioId, Guid autorId, string texto, DateTimeOffset agora, CancellationToken ct)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE comentarios_lancamentos SET texto = @texto, editado_em = @agora
            WHERE id = @id AND lancamento_id = @lancamento AND autor_id = @autor
            RETURNING instante
            """, con, tx);
        cmd.Parameters.AddWithValue("id", comentarioId);
        cmd.Parameters.AddWithValue("lancamento", lancamentoId);
        cmd.Parameters.AddWithValue("autor", autorId);
        cmd.Parameters.AddWithValue("texto", texto);
        cmd.Parameters.AddWithValue("agora", agora);
        await using var reader = await cmd.ExecuteReaderAsync(ct);
        return await reader.ReadAsync(ct) ? reader.GetFieldValue<DateTimeOffset>(0) : null;
    }

    private static Conta LerConta(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1),
        r.IsDBNull(2) ? null : r.GetGuid(2),
        r.IsDBNull(3) ? null : r.GetGuid(3),
        r.GetString(4), r.GetString(5), r.GetString(6),
        r.GetInt64(7), r.GetInt64(8), r.GetBoolean(9), r.GetInt64(10));

    private static Categoria LerCategoria(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1),
        r.IsDBNull(2) ? null : r.GetGuid(2),
        r.IsDBNull(3) ? null : r.GetGuid(3),
        r.GetString(4), r.GetString(5), r.GetBoolean(6), r.GetInt64(7));

    private static Lancamento LerLancamento(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1),
        r.IsDBNull(2) ? null : r.GetGuid(2),
        r.IsDBNull(3) ? null : r.GetGuid(3),
        r.GetGuid(4),
        r.IsDBNull(5) ? null : r.GetGuid(5),
        r.GetString(6), r.GetInt64(7),
        r.GetFieldValue<DateOnly>(8),
        r.IsDBNull(9) ? null : r.GetFieldValue<DateOnly>(9),
        r.IsDBNull(10) ? null : r.GetString(10),
        r.IsDBNull(11) ? null : r.GetString(11),
        r.GetGuid(12),
        r.IsDBNull(13) ? null : r.GetGuid(13),
        r.GetBoolean(14), r.GetInt64(15));
}
