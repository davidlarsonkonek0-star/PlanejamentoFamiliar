using System.Reflection;
using Npgsql;

namespace BackendApi.Infraestrutura;

public sealed class BancoDados(NpgsqlDataSource fonte)
{
    public Task<NpgsqlConnection> AbrirConexaoAsync(CancellationToken ct = default) =>
        fonte.OpenConnectionAsync(ct).AsTask();

    public async Task<T> ExecutarEmTransacaoAsync<T>(Func<NpgsqlConnection, NpgsqlTransaction, Task<T>> acao, CancellationToken ct = default)
    {
        await using var conexao = await fonte.OpenConnectionAsync(ct);
        await using var transacao = await conexao.BeginTransactionAsync(ct);
        var resultado = await acao(conexao, transacao);
        await transacao.CommitAsync(ct);
        return resultado;
    }

    public async Task AplicarMigracoesAsync(CancellationToken ct = default)
    {
        var assembly = Assembly.GetExecutingAssembly();
        var recursos = assembly.GetManifestResourceNames()
            .Where(n => n.EndsWith(".sql", StringComparison.OrdinalIgnoreCase))
            .OrderBy(n => n, StringComparer.Ordinal)
            .ToArray();

        await using var conexao = await fonte.OpenConnectionAsync(ct);
        await using var transacao = await conexao.BeginTransactionAsync(ct);

        await using (var cmdBootstrap = new NpgsqlCommand("""
            CREATE TABLE IF NOT EXISTS historico_migracoes (
                nome TEXT PRIMARY KEY,
                aplicada_em TIMESTAMPTZ NOT NULL DEFAULT NOW()
            );
            """, conexao, transacao))
        {
            await cmdBootstrap.ExecuteNonQueryAsync(ct);
        }

        foreach (var recurso in recursos)
        {
            var nome = Path.GetFileName(recurso);
            await using var cmdCheck = new NpgsqlCommand("SELECT 1 FROM historico_migracoes WHERE nome = @nome", conexao, transacao);
            cmdCheck.Parameters.AddWithValue("nome", nome);
            if (await cmdCheck.ExecuteScalarAsync(ct) is not null)
                continue;

            await using var stream = assembly.GetManifestResourceStream(recurso)!;
            using var reader = new StreamReader(stream);
            var sql = await reader.ReadToEndAsync(ct);

            await using var cmdSql = new NpgsqlCommand(sql, conexao, transacao);
            await cmdSql.ExecuteNonQueryAsync(ct);

            await using var cmdReg = new NpgsqlCommand("INSERT INTO historico_migracoes (nome) VALUES (@nome)", conexao, transacao);
            cmdReg.Parameters.AddWithValue("nome", nome);
            await cmdReg.ExecuteNonQueryAsync(ct);
        }

        await transacao.CommitAsync(ct);
    }

    public async Task<bool> VerificarSaudeAsync(CancellationToken ct = default)
    {
        try
        {
            await using var conexao = await fonte.OpenConnectionAsync(ct);
            await using var cmd = new NpgsqlCommand("SELECT 1", conexao);
            await cmd.ExecuteScalarAsync(ct);
            return true;
        }
        catch
        {
            return false;
        }
    }
}
