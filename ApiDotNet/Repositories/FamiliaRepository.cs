using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using Npgsql;
using NpgsqlTypes;

namespace BackendApi.Repositories;

public sealed class FamiliaRepository(BancoDados banco)
{
    public async Task<Familia?> BuscarFamiliaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, nome, fuso_horario, responsavel_id, descoberta_ativa, apelido_descoberta, revisao_descoberta, revisao, criada_em
            FROM familias WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerFamilia(r) : null;
    }

    public async Task InserirFamiliaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Familia f, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO familias (id, nome, fuso_horario, responsavel_id, descoberta_ativa, apelido_descoberta, revisao_descoberta, revisao, criada_em)
            VALUES (@id, @nome, @fuso, @resp, @descAtiva, @descApelido, @revDesc, @rev, @criadaEm)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", f.Id);
        cmd.Parameters.AddWithValue("nome", f.Nome);
        cmd.Parameters.AddWithValue("fuso", f.FusoHorario);
        cmd.Parameters.AddWithValue("resp", f.ResponsavelId);
        cmd.Parameters.AddWithValue("descAtiva", f.DescobertaAtiva);
        cmd.Parameters.AddWithValue("descApelido", (object?)f.ApelidoDescoberta ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revDesc", f.RevisaoDescoberta);
        cmd.Parameters.AddWithValue("rev", f.Revisao);
        cmd.Parameters.AddWithValue("criadaEm", f.CriadaEm);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarDescobertaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, bool ativa, string? apelido, long novaRevisao, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE familias
            SET descoberta_ativa = @ativa, apelido_descoberta = @apelido, revisao_descoberta = @rev
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", familiaId);
        cmd.Parameters.AddWithValue("ativa", ativa);
        cmd.Parameters.AddWithValue("apelido", (object?)apelido ?? DBNull.Value);
        cmd.Parameters.AddWithValue("rev", novaRevisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task AtualizarResponsavelAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid novoResponsavelId, long novaRevisao, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE familias SET responsavel_id = @resp, revisao = @rev WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", familiaId);
        cmd.Parameters.AddWithValue("resp", novoResponsavelId);
        cmd.Parameters.AddWithValue("rev", novaRevisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<ContextoFamiliaDTO>> ListarFamiliasUsuarioAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT f.id, f.nome, f.fuso_horario, f.responsavel_id, f.revisao, v.papel
            FROM familias f
            JOIN vinculos_familiares v ON v.familia_id = f.id
            WHERE v.usuario_id = @usuarioId AND v.ativo = TRUE
            ORDER BY f.nome, f.id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);

        var lista = new List<ContextoFamiliaDTO>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
        {
            var fam = new FamiliaDTO(r.GetGuid(0), r.GetString(1), r.GetString(2), r.GetGuid(3), r.GetInt64(4));
            lista.Add(new ContextoFamiliaDTO(fam, r.GetString(5)));
        }
        return lista;
    }

    public async Task<IReadOnlyList<FamiliaDescobertaDTO>> BuscarDescobertaAsync(string termo, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, apelido_descoberta
            FROM familias
            WHERE descoberta_ativa = TRUE
              AND apelido_descoberta IS NOT NULL
              AND (@termo = '' OR strpos(lower(apelido_descoberta), lower(@termo)) > 0)
            ORDER BY lower(apelido_descoberta), id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("termo", termo);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);

        var lista = new List<FamiliaDescobertaDTO>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new FamiliaDescobertaDTO(r.GetGuid(0), r.GetString(1)));
        return lista;
    }

    public async Task<VinculoFamiliar?> BuscarVinculoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid usuarioId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, usuario_id, papel, ativo, revisao, criado_em
            FROM vinculos_familiares WHERE familia_id = @familiaId AND usuario_id = @usuarioId
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerVinculo(r) : null;
    }

    public async Task SalvarVinculoAsync(NpgsqlConnection con, NpgsqlTransaction tx, VinculoFamiliar v, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO vinculos_familiares (id, familia_id, usuario_id, papel, ativo, revisao, criado_em)
            VALUES (@id, @familiaId, @usuarioId, @papel, @ativo, @revisao, @criadoEm)
            ON CONFLICT (familia_id, usuario_id) DO UPDATE
            SET papel = EXCLUDED.papel, ativo = EXCLUDED.ativo, revisao = EXCLUDED.revisao
            """, con, tx);
        cmd.Parameters.AddWithValue("id", v.Id);
        cmd.Parameters.AddWithValue("familiaId", v.FamiliaId);
        cmd.Parameters.AddWithValue("usuarioId", v.UsuarioId);
        cmd.Parameters.AddWithValue("papel", v.Papel);
        cmd.Parameters.AddWithValue("ativo", v.Ativo);
        cmd.Parameters.AddWithValue("revisao", v.Revisao);
        cmd.Parameters.AddWithValue("criadoEm", v.CriadoEm);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<VinculoFamiliar>> ListarIntegrantesAtivosAsync(Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, usuario_id, papel, ativo, revisao, criado_em
            FROM vinculos_familiares
            WHERE familia_id = @familiaId AND ativo = TRUE
            ORDER BY criado_em, id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<VinculoFamiliar>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(LerVinculo(r));
        return lista;
    }

    public async Task<IReadOnlyList<RotuloIntegranteDTO>> ListarRotulosIntegrantesAsync(Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT v.usuario_id, v.papel, v.ativo, COALESCE(NULLIF(u.nome, ''), u.email)
            FROM vinculos_familiares v
            JOIN usuarios u ON u.id = v.usuario_id
            WHERE v.familia_id = @familiaId AND v.ativo = TRUE
            ORDER BY v.criado_em, v.id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<RotuloIntegranteDTO>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct))
            lista.Add(new RotuloIntegranteDTO(r.GetGuid(0), r.GetString(1), r.GetBoolean(2), r.GetString(3)));
        return lista;
    }

    public async Task<CodigoEntradaFamilia?> BuscarCodigoEntradaAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT familia_id, codigo_hash, expira_em, revisao
            FROM codigos_entrada WHERE familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? new CodigoEntradaFamilia(r.GetGuid(0), r.GetString(1), r.GetFieldValue<DateTimeOffset>(2), r.GetInt64(3)) : null;
    }

    public async Task SalvarCodigoEntradaAsync(NpgsqlConnection con, NpgsqlTransaction tx, CodigoEntradaFamilia c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO codigos_entrada (familia_id, codigo_hash, expira_em, revisao, atualizado_em)
            VALUES (@familiaId, @hash, @expiraEm, @revisao, NOW())
            ON CONFLICT (familia_id) DO UPDATE
            SET codigo_hash = EXCLUDED.codigo_hash, expira_em = EXCLUDED.expira_em, revisao = EXCLUDED.revisao, atualizado_em = NOW()
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", c.FamiliaId);
        cmd.Parameters.AddWithValue("hash", c.CodigoHash);
        cmd.Parameters.AddWithValue("expiraEm", c.ExpiraEm);
        cmd.Parameters.AddWithValue("revisao", c.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<int> ContarPedidosDiretosUltimaHoraAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid usuarioId, DateTimeOffset desde, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT COUNT(*) FROM solicitacoes_entrada
            WHERE usuario_id = @usuarioId AND canal = 'DIRETA' AND criada_em > @desde
            """, con, tx);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("desde", desde);
        return Convert.ToInt32(await cmd.ExecuteScalarAsync(ct));
    }

    public async Task<bool> ExisteSolicitacaoPendenteOuRecusadaComCodigoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid usuarioId, string? codigoHash, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT 1 FROM solicitacoes_entrada
            WHERE familia_id = @familiaId AND usuario_id = @usuarioId
              AND (estado = 'PENDENTE' OR (@hash IS NOT NULL AND codigo_hash = @hash AND estado = 'RECUSADA'))
            LIMIT 1
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.Add(new NpgsqlParameter("hash", NpgsqlDbType.Varchar) { Value = (object?)codigoHash ?? DBNull.Value });
        return await cmd.ExecuteScalarAsync(ct) is not null;
    }

    public async Task InserirSolicitacaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, SolicitacaoEntrada s, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO solicitacoes_entrada (id, familia_id, usuario_id, canal, codigo_hash, estado, criada_em, decidida_em, decidida_por_id, revisao)
            VALUES (@id, @familiaId, @usuarioId, @canal, @codigoHash, @estado, @criadaEm, @decididaEm, @decididaPorId, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", s.Id);
        cmd.Parameters.AddWithValue("familiaId", s.FamiliaId);
        cmd.Parameters.AddWithValue("usuarioId", s.UsuarioId);
        cmd.Parameters.AddWithValue("canal", s.Canal);
        cmd.Parameters.AddWithValue("codigoHash", (object?)s.CodigoHash ?? DBNull.Value);
        cmd.Parameters.AddWithValue("estado", s.Estado);
        cmd.Parameters.AddWithValue("criadaEm", s.CriadaEm);
        cmd.Parameters.AddWithValue("decididaEm", (object?)s.DecididaEm ?? DBNull.Value);
        cmd.Parameters.AddWithValue("decididaPorId", (object?)s.DecididaPorId ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", s.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<SolicitacaoEntrada?> BuscarSolicitacaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid solicitacaoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT s.id, s.familia_id, COALESCE(f.apelido_descoberta, f.nome), s.usuario_id, u.email,
                   s.canal, s.codigo_hash, s.estado, s.criada_em, s.decidida_em, s.decidida_por_id, s.revisao
            FROM solicitacoes_entrada s
            JOIN familias f ON f.id = s.familia_id
            JOIN usuarios u ON u.id = s.usuario_id
            WHERE s.id = @id AND s.familia_id = @familiaId
            FOR UPDATE OF s
            """, con, tx);
        cmd.Parameters.AddWithValue("id", solicitacaoId);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerSolicitacao(r) : null;
    }

    public async Task AtualizarSolicitacaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid id, string estado, DateTimeOffset decididaEm, Guid decididaPorId, long novaRevisao, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE solicitacoes_entrada
            SET estado = @estado, decidida_em = @decididaEm, decidida_por_id = @decididaPor, revisao = @revisao
            WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("estado", estado);
        cmd.Parameters.AddWithValue("decididaEm", decididaEm);
        cmd.Parameters.AddWithValue("decididaPor", decididaPorId);
        cmd.Parameters.AddWithValue("revisao", novaRevisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<IReadOnlyList<SolicitacaoEntrada>> ListarSolicitacoesPorFamiliaAsync(Guid familiaId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT s.id, s.familia_id, COALESCE(f.apelido_descoberta, f.nome), s.usuario_id, u.email,
                   s.canal, s.codigo_hash, s.estado, s.criada_em, s.decidida_em, s.decidida_por_id, s.revisao
            FROM solicitacoes_entrada s
            JOIN familias f ON f.id = s.familia_id
            JOIN usuarios u ON u.id = s.usuario_id
            WHERE s.familia_id = @familiaId
            ORDER BY s.criada_em DESC, s.id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<SolicitacaoEntrada>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerSolicitacao(r));
        return lista;
    }

    public async Task<IReadOnlyList<SolicitacaoEntrada>> ListarSolicitacoesPorUsuarioAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT s.id, s.familia_id, COALESCE(f.apelido_descoberta, f.nome), s.usuario_id, u.email,
                   s.canal, s.codigo_hash, s.estado, s.criada_em, s.decidida_em, s.decidida_por_id, s.revisao
            FROM solicitacoes_entrada s
            JOIN familias f ON f.id = s.familia_id
            JOIN usuarios u ON u.id = s.usuario_id
            WHERE s.usuario_id = @usuarioId
            ORDER BY s.criada_em DESC, s.id
            OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<SolicitacaoEntrada>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerSolicitacao(r));
        return lista;
    }

    public async Task<bool> ExisteConviteAtivoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, string email, DateTimeOffset agora, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT 1 FROM convites_familia
            WHERE familia_id = @familiaId AND email = @email AND usado_por_id IS NULL AND expira_em > @agora
            LIMIT 1
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("email", email);
        cmd.Parameters.AddWithValue("agora", agora);
        return await cmd.ExecuteScalarAsync(ct) is not null;
    }

    public async Task InserirConviteAsync(NpgsqlConnection con, NpgsqlTransaction tx, ConviteFamilia c, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO convites_familia (id, familia_id, email, papel, codigo_hash, expira_em, usado_por_id)
            VALUES (@id, @familiaId, @email, @papel, @hash, @expiraEm, @usadoPor)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", c.Id);
        cmd.Parameters.AddWithValue("familiaId", c.FamiliaId);
        cmd.Parameters.AddWithValue("email", c.Email);
        cmd.Parameters.AddWithValue("papel", c.Papel);
        cmd.Parameters.AddWithValue("hash", c.CodigoHash);
        cmd.Parameters.AddWithValue("expiraEm", c.ExpiraEm);
        cmd.Parameters.AddWithValue("usadoPor", (object?)c.UsadoPorId ?? DBNull.Value);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<ConviteFamilia?> BuscarConviteAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid conviteId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, email, papel, codigo_hash, expira_em, usado_por_id
            FROM convites_familia WHERE id = @id AND familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", conviteId);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct)
            ? new ConviteFamilia(r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetString(3), r.GetString(4), r.GetFieldValue<DateTimeOffset>(5), r.IsDBNull(6) ? null : r.GetGuid(6))
            : null;
    }

    public async Task MarcarConviteUsadoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid conviteId, Guid usuarioId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("UPDATE convites_familia SET usado_por_id = @usuarioId WHERE id = @id", con, tx);
        cmd.Parameters.AddWithValue("id", conviteId);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task InserirSucessaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, SucessaoFamilia s, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO sucessoes (id, familia_id, responsavel_id, sucessor_id, expira_em, confirmada, revisao_familia)
            VALUES (@id, @familiaId, @resp, @suc, @expiraEm, @confirmada, @rev)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", s.Id);
        cmd.Parameters.AddWithValue("familiaId", s.FamiliaId);
        cmd.Parameters.AddWithValue("resp", s.ResponsavelId);
        cmd.Parameters.AddWithValue("suc", s.SucessorId);
        cmd.Parameters.AddWithValue("expiraEm", s.ExpiraEm);
        cmd.Parameters.AddWithValue("confirmada", s.Confirmada);
        cmd.Parameters.AddWithValue("rev", s.RevisaoFamilia);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task<SucessaoFamilia?> BuscarSucessaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid familiaId, Guid sucessaoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, responsavel_id, sucessor_id, expira_em, confirmada, revisao_familia
            FROM sucessoes WHERE id = @id AND familia_id = @familiaId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", sucessaoId);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerSucessao(r) : null;
    }

    public async Task<IReadOnlyList<SucessaoFamilia>> ListarSucessoesPendentesAsync(Guid familiaId, Guid usuarioId, long revisaoFamilia, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, responsavel_id, sucessor_id, expira_em, confirmada, revisao_familia
            FROM sucessoes
            WHERE familia_id = @familiaId
              AND confirmada = FALSE
              AND revisao_familia = @rev
              AND expira_em > NOW()
              AND (responsavel_id = @usuarioId OR sucessor_id = @usuarioId)
            ORDER BY expira_em DESC
            """, con);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("rev", revisaoFamilia);
        cmd.Parameters.AddWithValue("usuarioId", usuarioId);
        var lista = new List<SucessaoFamilia>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerSucessao(r));
        return lista;
    }

    public async Task ConfirmarSucessaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid sucessaoId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("UPDATE sucessoes SET confirmada = TRUE WHERE id = @id", con, tx);
        cmd.Parameters.AddWithValue("id", sucessaoId);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    // --- Permissoes ---
    public async Task<IReadOnlyList<PermissaoConta>> ListarPermissoesConcedidasAsync(Guid titularId, int offset, int limit, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, conta_id, titular_id, autorizado_id, vinculo_titular_id, vinculo_autorizado_id, acao, revogada_em, revisao
            FROM permissoes_contas WHERE titular_id = @titularId
            ORDER BY criada_em DESC OFFSET @offset LIMIT @limit
            """, con);
        cmd.Parameters.AddWithValue("titularId", titularId);
        cmd.Parameters.AddWithValue("offset", offset);
        cmd.Parameters.AddWithValue("limit", limit + 1);
        var lista = new List<PermissaoConta>();
        await using var r = await cmd.ExecuteReaderAsync(ct);
        while (await r.ReadAsync(ct)) lista.Add(LerPermissao(r));
        return lista;
    }

    public async Task<PermissaoConta?> BuscarPermissaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid id, Guid titularId, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT id, familia_id, conta_id, titular_id, autorizado_id, vinculo_titular_id, vinculo_autorizado_id, acao, revogada_em, revisao
            FROM permissoes_contas WHERE id = @id AND titular_id = @titularId
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("titularId", titularId);
        await using var r = await cmd.ExecuteReaderAsync(ct);
        return await r.ReadAsync(ct) ? LerPermissao(r) : null;
    }

    public async Task<bool> ExistePermissaoAtivaAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid familiaId, Guid contaId,
        Guid titularId, Guid autorizadoId, Guid vinculoTitular, Guid vinculoAutorizado, string? acaoExata, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            SELECT 1 FROM permissoes_contas
            WHERE familia_id = @familiaId AND conta_id = @contaId AND titular_id = @titularId AND autorizado_id = @autorizadoId
              AND vinculo_titular_id = @vTit AND vinculo_autorizado_id = @vAut
              AND revogada_em IS NULL
              AND (@acao IS NULL OR acao = @acao)
            LIMIT 1
            """, con, tx);
        cmd.Parameters.AddWithValue("familiaId", familiaId);
        cmd.Parameters.AddWithValue("contaId", contaId);
        cmd.Parameters.AddWithValue("titularId", titularId);
        cmd.Parameters.AddWithValue("autorizadoId", autorizadoId);
        cmd.Parameters.AddWithValue("vTit", vinculoTitular);
        cmd.Parameters.AddWithValue("vAut", vinculoAutorizado);
        cmd.Parameters.Add(new NpgsqlParameter("acao", NpgsqlDbType.Varchar) { Value = (object?)acaoExata ?? DBNull.Value });
        return await cmd.ExecuteScalarAsync(ct) is not null;
    }

    public async Task InserirPermissaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, PermissaoConta p, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            INSERT INTO permissoes_contas (id, familia_id, conta_id, titular_id, autorizado_id, vinculo_titular_id, vinculo_autorizado_id, acao, revogada_em, revisao)
            VALUES (@id, @familiaId, @contaId, @titularId, @autorizadoId, @vTit, @vAut, @acao, @revogadaEm, @revisao)
            """, con, tx);
        cmd.Parameters.AddWithValue("id", p.Id);
        cmd.Parameters.AddWithValue("familiaId", p.FamiliaId);
        cmd.Parameters.AddWithValue("contaId", p.ContaId);
        cmd.Parameters.AddWithValue("titularId", p.TitularId);
        cmd.Parameters.AddWithValue("autorizadoId", p.AutorizadoId);
        cmd.Parameters.AddWithValue("vTit", p.VinculoTitularId);
        cmd.Parameters.AddWithValue("vAut", p.VinculoAutorizadoId);
        cmd.Parameters.AddWithValue("acao", p.Acao);
        cmd.Parameters.AddWithValue("revogadaEm", (object?)p.RevogadaEm ?? DBNull.Value);
        cmd.Parameters.AddWithValue("revisao", p.Revisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    public async Task RevogarPermissaoAsync(NpgsqlConnection con, NpgsqlTransaction tx, Guid id, DateTimeOffset agora, long novaRevisao, CancellationToken ct = default)
    {
        await using var cmd = new NpgsqlCommand("""
            UPDATE permissoes_contas SET revogada_em = @agora, revisao = @rev WHERE id = @id
            """, con, tx);
        cmd.Parameters.AddWithValue("id", id);
        cmd.Parameters.AddWithValue("agora", agora);
        cmd.Parameters.AddWithValue("rev", novaRevisao);
        await cmd.ExecuteNonQueryAsync(ct);
    }

    private static Familia LerFamilia(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetString(1), r.GetString(2), r.GetGuid(3),
        r.GetBoolean(4), r.IsDBNull(5) ? null : r.GetString(5), r.GetInt64(6), r.GetInt64(7),
        r.GetFieldValue<DateTimeOffset>(8));

    private static VinculoFamiliar LerVinculo(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetString(3), r.GetBoolean(4), r.GetInt64(5),
        r.GetFieldValue<DateTimeOffset>(6));

    private static SolicitacaoEntrada LerSolicitacao(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetString(2), r.GetGuid(3), r.GetString(4),
        r.GetString(5), r.IsDBNull(6) ? null : r.GetString(6), r.GetString(7),
        r.GetFieldValue<DateTimeOffset>(8), r.IsDBNull(9) ? null : r.GetFieldValue<DateTimeOffset>(9),
        r.IsDBNull(10) ? null : r.GetGuid(10), r.GetInt64(11));

    private static SucessaoFamilia LerSucessao(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetGuid(3),
        r.GetFieldValue<DateTimeOffset>(4), r.GetBoolean(5), r.GetInt64(6));

    private static PermissaoConta LerPermissao(NpgsqlDataReader r) => new(
        r.GetGuid(0), r.GetGuid(1), r.GetGuid(2), r.GetGuid(3), r.GetGuid(4),
        r.GetGuid(5), r.GetGuid(6), r.GetString(7),
        r.IsDBNull(8) ? null : r.GetFieldValue<DateTimeOffset>(8), r.GetInt64(9));
}
