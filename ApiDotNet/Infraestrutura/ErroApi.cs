using System.Text.Json;

namespace BackendApi.Infraestrutura;

public sealed class ErroApi(int status, string codigo, string mensagem, string? campo = null, long? revisaoAtual = null)
    : Exception(mensagem)
{
    public int Status { get; } = status;
    public string Codigo { get; } = codigo;
    public string? Campo { get; } = campo;
    public long? RevisaoAtual { get; } = revisaoAtual;

    public static ErroApi Validacao(string campo, string mensagem) => new(422, "VALIDACAO", mensagem, campo);
    public static ErroApi SemPermissao() => new(403, "SEM_PERMISSAO", "Você não tem permissão para esta operação.");
    public static ErroApi NaoEncontrado(string mensagem = "Recurso não encontrado.") => new(404, "NAO_ENCONTRADO", mensagem);
    public static ErroApi NaoAutenticado(string mensagem = "Autentique-se para continuar.") => new(401, "SESSAO_INVALIDA", mensagem);
    public static ErroApi Conflito(string codigo, string mensagem, long? revisaoAtual = null) => new(409, codigo, mensagem, revisaoAtual: revisaoAtual);
}

public sealed class ErroMiddleware(RequestDelegate proximo, ILogger<ErroMiddleware> logger)
{
    public async Task InvokeAsync(HttpContext contexto)
    {
        try
        {
            await proximo(contexto);
        }
        catch (ErroApi erro)
        {
            await EscreverResposta(contexto, erro.Status, erro.Codigo, erro.Message, erro.Campo, erro.RevisaoAtual);
        }
        catch (BadHttpRequestException)
        {
            await EscreverResposta(contexto, 400, "REQUISICAO_INVALIDA", "Corpo JSON ou parâmetros inválidos.", null, null);
        }
        catch (JsonException)
        {
            await EscreverResposta(contexto, 400, "JSON_INVALIDO", "Formato JSON inválido.", null, null);
        }
        catch (Exception ex)
        {
            logger.LogError(ex, "Erro inesperado ao processar {Metodo} {Caminho}", contexto.Request.Method, contexto.Request.Path);
            await EscreverResposta(contexto, 500, "ERRO_INTERNO", "Erro interno no servidor.", null, null);
        }
    }

    private static Task EscreverResposta(HttpContext contexto, int status, string codigo, string mensagem, string? campo, long? revisaoAtual)
    {
        if (contexto.Response.HasStarted)
            return Task.CompletedTask;

        contexto.Response.StatusCode = status;
        contexto.Response.ContentType = "application/json; charset=utf-8";
        return contexto.Response.WriteAsJsonAsync(new
        {
            erro = mensagem,
            message = mensagem,
            codigo,
            code = codigo,
            campo,
            revisaoAtual,
            currentRevision = revisaoAtual
        });
    }
}
