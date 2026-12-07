using System.Text.Json;
using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using Npgsql;

namespace BackendApi.Services;

public sealed record OperacaoOffline(Guid Chave, string Acao, Guid? Id, JsonElement Dados);
public sealed record LoteOffline(IReadOnlyList<OperacaoOffline> Operacoes);

public sealed class SincronizacaoService(BancoDados banco, CarteiraService carteira)
{
    public async Task<object> MudancasAsync(Guid usuarioId, long cursor, int limite, CancellationToken ct)
    {
        if (cursor < 0 || limite is < 1 or > 200)
            throw ErroApi.Validacao("cursor", "Informe cursor não negativo e limite entre 1 e 200.");

        await using var conexao = await banco.AbrirConexaoAsync(ct);
        await using var cmd = new NpgsqlCommand("""
            SELECT cursor, dados::text FROM mudancas_lancamentos_pessoais
            WHERE usuario_id = @usuario AND cursor > @cursor ORDER BY cursor LIMIT @limite
            """, conexao);
        cmd.Parameters.AddWithValue("usuario", usuarioId);
        cmd.Parameters.AddWithValue("cursor", cursor);
        cmd.Parameters.AddWithValue("limite", limite + 1);
        await using var reader = await cmd.ExecuteReaderAsync(ct);
        var itens = new List<LancamentoDTO>();
        while (itens.Count < limite && await reader.ReadAsync(ct))
        {
            cursor = reader.GetInt64(0);
            itens.Add(JsonSerializer.Deserialize<LancamentoDTO>(reader.GetString(1), RegrasFinanceiras.OpcoesJson)!);
        }
        return new { itens, proximoCursor = cursor.ToString(), temMais = itens.Count == limite && await reader.ReadAsync(ct) };
    }

    public async Task<object> AplicarAsync(Guid ator, LoteOffline lote, CancellationToken ct)
    {
        if (lote.Operacoes is null || lote.Operacoes.Count is < 1 or > 50)
            throw ErroApi.Validacao("operacoes", "Envie de 1 a 50 operações.");

        var resultados = new List<object>();
        foreach (var op in lote.Operacoes)
        {
            ct.ThrowIfCancellationRequested();
            if (op is null || op.Chave == Guid.Empty)
            {
                resultados.Add(new { status = 422, erro = "Cada operação precisa de uma chave UUID." });
                continue;
            }

            try
            {
                var resultado = op.Acao switch
                {
                    "CRIAR" => await carteira.CriarLancamentoAsync(ator, null, op.Chave, Dados<CriarLancamentoDTO>(op), ct),
                    "EDITAR" => await carteira.EditarLancamentoAsync(ator, null, Id(op), op.Chave,
                        ExigirRevisao(Dados<AtualizarLancamentoDTO>(op)), ct),
                    "EXCLUIR" or "RESTAURAR" => await carteira.AlterarLixeiraAsync(ator, null, Id(op), op.Chave,
                        ExigirRevisao(Dados<StatusLancamentoDTO>(op)), op.Acao == "RESTAURAR", ct),
                    _ => throw ErroApi.Validacao("acao", "Ação de sincronização desconhecida.")
                };
                resultados.Add(new { op.Chave, status = 200, resultado });
            }
            catch (ErroApi erro)
            {
                resultados.Add(new { op.Chave, status = erro.Status, erro = erro.Message, erro.Codigo, erro.RevisaoAtual });
            }
            catch (JsonException)
            {
                resultados.Add(new { op.Chave, status = 422, erro = "Dados da operação inválidos." });
            }
        }

        return new { resultados };
    }

    private static Guid Id(OperacaoOffline op) => op.Id is { } id && id != Guid.Empty
        ? id : throw ErroApi.Validacao("id", "Informe o ID do lançamento.");

    private static T Dados<T>(OperacaoOffline op) where T : class =>
        op.Dados.ValueKind == JsonValueKind.Object
            ? op.Dados.Deserialize<T>(RegrasFinanceiras.OpcoesJson)!
            : throw ErroApi.Validacao("dados", "Informe o objeto de dados.");

    private static AtualizarLancamentoDTO ExigirRevisao(AtualizarLancamentoDTO dto)
    {
        if (dto.ExpectedRevision is null) throw ErroApi.Validacao("expectedRevision", "Informe a revisão local.");
        return dto;
    }

    private static StatusLancamentoDTO ExigirRevisao(StatusLancamentoDTO dto)
    {
        if (dto.ExpectedRevision is null) throw ErroApi.Validacao("expectedRevision", "Informe a revisão local.");
        return dto;
    }
}
