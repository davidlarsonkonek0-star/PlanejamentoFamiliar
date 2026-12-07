using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;

namespace BackendApi.Repositories;

public sealed class UsuarioRepository(BancoDados banco)
{
    public async Task<Usuario?> BuscarPorEmailAsync(string email, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, email, senha_hash, nome, apelido, foto_tipo, foto_base64, revisao, criado_em
            FROM usuarios WHERE email = @email
            """, con);
        cmd.Parameters.AddWithValue("email", email);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerUsuario(r) : null;
    }

    public async Task<Usuario?> BuscarPorIdAsync(Guid id, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        return await BuscarPorIdAsync(con, null, id, ct);
    }

    public async Task<Usuario?> BuscarPorIdAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid id, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, email, senha_hash, nome, apelido, foto_tipo, foto_base64, revisao, criado_em
            FROM usuarios WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerUsuario(r) : null;
    }

    public async Task<bool> EmailExisteAsync(NpgsqlConnection con, NpgsqlTransaction tx, string email, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("SELECT 1 FROM usuarios WHERE email = @email", con, tx);
        cmd.Parameters.AddWithValue("email", email);
        return await cmd.ExecuteScalarAsync(ct) is not null;
    }

    public async Task InserirUsuarioAsync(NpgsqlConnection con, NpgsqlTransaction tx, Usuario u, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO usuarios (id, email, senha_hash, nome, apelido, foto_tipo, foto_base64, revisao, criado_em)
            VALUES (@id, @email, @senhaHash, @nome, @apelido, @fotoTipo, @fotoBase64, @revisao, @criadoEm)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", u.Id);
        cmd.Parameters.AddWithValue("email", u.Email);
        cmd.Parameters.AddWithValue("senhaHash", u.SenhaHash);
        cmd.Parameters.AddWithValue("nome", (object?)u.Nome ?? DBNull.Value);
        cmd.Parameters.AddWithValue("apelido", (object?)u.Apelido ?? DBNull.Value);
        cmd.Parameters.AddWithValue("fotoTipo", (object?)u.FotoTipo ?? DBNull.Value);
        cmd.Parameters.AddWithValue("fotoBase64", (object?)u.FotoBase64 ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", u.Revisao);
        cmd.Parameters.AddWithValue("criadoEm", u.CriadoEm);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<Usuario> AtualizarPerfilAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid id,
        string? nome, string? apelido, string? fotoTipo, string? fotoBase64, long novaRevisao, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE usuarios
            SET nome = @nome, apelido = @apelido, foto_tipo = @fotoTipo, foto_base64 = @fotoBase64, revisao = @revisao
            WHERE id = @id
            RETURNING id, email, senha_hash, nome, apelido, foto_tipo, foto_base64, revisao, criado_em
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("nome", (object?)nome ?? DBNull.Value);
        cmd.Parameters.AddWithValue("apelido", (object?)apelido ?? DBNull.Value);
        cmd.Parameters.AddWithValue("fotoTipo", (object?)fotoTipo ?? DBNull.Value);
        cmd.Parameters.AddWithValue("fotoBase64", (object?)fotoBase64 ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", novaRevisao);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        await r.ReadAsync(ct);
        return LerUsuario(r);
    }

    public async Task<Dispositivo?> BuscarDispositivoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId, Guid dispositivoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, usuario_id, nome, criado_em, revogado_em
            FROM dispositivos WHERE id = @id AND usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", dispositivoId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? new Dispositivo(r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetFieldValue<DateTimeOffset>(3), r.IsDBNull(4) ? null : r.GetFieldValue<DateTimeOffset>(4)) : null;
    }

    public async Task InserirDispositivoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Dispositivo d, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO dispositivos (id, usuario_id, nome, criado_em, revogado_em)
            VALUES (@id, @usuarioId, @nome, @criadoEm, @revogadoEm)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", d.Id);
        cmd.Parameters.AddWithValue("usuarioId", d.UsuarioId);
        cmd.Parameters.AddWithValue("nome", d.Nome);
        cmd.Parameters.AddWithValue("criadoEm", d.CriadoEm);
        cmd.Parameters.AddWithValue("revogadoEm", (object?)d.RevogadoEm ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirSessaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Sessao s, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO sessoes (id, usuario_id, dispositivo_id, criada_em, expira_em, revogada_em)
            VALUES (@id, @usuarioId, @dispositivoId, @criadaEm, @expiraEm, @revogadaEm)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", s.Id);
        cmd.Parameters.AddWithValue("usuarioId", s.UsuarioId);
        cmd.Parameters.AddWithValue("dispositivoId", s.DispositivoId);
        cmd.Parameters.AddWithValue("criadaEm", s.CriadaEm);
        cmd.Parameters.AddWithValue("expiraEm", s.ExpiraEm);
        cmd.Parameters.AddWithValue("revogadaEm", (object?)s.RevogadaEm ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<bool> SessaoEstaAtivaAsync(Guid usuarioId, Guid sessaoId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT 1
            FROM sessoes s
            JOIN dispositivos d ON d.id = s.dispositivo_id
            WHERE s.id = @sessaoId
              AND s.usuario_id = @usuarioId
              AND s.revogada_em IS NULL
              AND s.expira_em > NOW()
              AND d.revogado_em IS NULL
            """, con);
        cmd.Parameters.AddWithValue("sessaoId", sessaoId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        return await cmd.ExecuteScalarAsync(ct) is not null;
    }

    public async Task<IReadOnlyList<Dispositivo>> ListarDispositivosAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, usuario_id, nome, criado_em, revogado_em
            FROM dispositivos WHERE usuario_id = @usuarioId
            ORDER BY criado_em DESC OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Dispositivo>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new Dispositivo(r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetFieldValue<DateTimeOffset>(3), r.IsDBNull(4) ? null : r.GetFieldValue<DateTimeOffset>(4)));
        return lista;
    }

    public async Task<IReadOnlyList<Sessao>> ListarSessoesAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, usuario_id, dispositivo_id, criada_em, expira_em, revogada_em
            FROM sessoes WHERE usuario_id = @usuarioId
            ORDER BY criada_em DESC OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<Sessao>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new Sessao(r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetFieldValue<DateTimeOffset>(3), r.GetFieldValue<DateTimeOffset>(4), r.IsDBNull(5) ? null : r.GetFieldValue<DateTimeOffset>(5)));
        return lista;
    }

    public async Task<bool> RevogarDispositivoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId, Guid dispositivoId, DateTimeOffset agora, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE dispositivos SET revogado_em = COALESCE(revogado_em, @agora)
            WHERE id = @id AND usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", dispositivoId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("agora", agora);
        var afetados = await cmd.ExecuteNonQueryAsync(ct);
        if (afetados == 0) return false;

        await using var cmdSess = new NpgsqlCommand("""
            UPDATE sessoes SET revogada_em = COALESCE(revogada_em, @agora)
            WHERE dispositivo_id = @id AND usuario_id = @usuarioId
            """, con, tx);
        cmdSess.Parameters.AddWithValue("id", dispositivoId);
        cmdSess.Parameters.AddWithValue("usuarioId", usuarioId);
        cmdSess.Parameters.AddWithValue("agora", agora);
        await cmdSess.ExecuteNonQueryAsync(ct);
        return true;
    }

    public async Task<bool> RevogarSessaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId, Guid sessaoId, DateTimeOffset agora, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE sessoes SET revogada_em = COALESCE(revogada_em, @agora)
            WHERE id = @id AND usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", sessaoId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("agora", agora);
        return await cmd.ExecuteNonQueryAsync(ct) > 0;
    }

    private static Usuario LerUsuario(NpgsqlDataReader r) => new(
        r.GetGuid(0),
        r.GetString(1),
        r.GetString(2),
        r.IsDBNull(3) ? null : r.GetString(3),
        r.IsDBNull(4) ? null : r.GetString(4),
        r.IsDBNull(5) ? null : r.GetString(5),
        r.IsDBNull(6) ? null : r.GetString(6),
        r.GetInt64(7),
        r.GetFieldValue<DateTimeOffset>(8));
}
