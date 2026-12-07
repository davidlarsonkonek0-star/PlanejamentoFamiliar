using System.Globalization;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace BackendApi.Infraestrutura;

public static class RegrasFinanceiras
{
    public static readonly JsonSerializerOptions OpcoesJson = new(JsonSerializerDefaults.Web);

    public static string Texto(string? valor, string campo, int maximo = 120)
    {
        var limpo = valor?.Trim();
        if (string.IsNullOrEmpty(limpo) || limpo.Length > maximo)
            throw ErroApi.Validacao(campo, $"Informe um texto entre 1 e {maximo} caracteres.");
        return limpo;
    }

    public static string? Observacao(string? valor, string campo = "observacao") =>
        string.IsNullOrWhiteSpace(valor) ? null : Texto(valor, campo, 2000);

    public static long Centavos(string? valor, string campo)
    {
        if (string.IsNullOrWhiteSpace(valor) || valor.Length > 20 ||
            !long.TryParse(valor.Trim(), NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out var centavos))
        {
            throw ErroApi.Validacao(campo, "Informe o valor em centavos inteiros (ex: \"10250\").");
        }
        return centavos;
    }

    public static long CentavosPositivo(string? valor, string campo)
    {
        var quantia = Centavos(valor, campo);
        if (quantia <= 0)
            throw ErroApi.Validacao(campo, "O valor deve ser maior que zero.");
        return quantia;
    }

    public static string FormatarCentavos(long centavos) => centavos.ToString(CultureInfo.InvariantCulture);

    public static long SomarSeguro(long a, long b)
    {
        try { return checked(a + b); }
        catch (OverflowException) { throw ErroApi.Validacao("valorCentavos", "O valor excede o limite permitido."); }
    }

    public static long NegarSeguro(long valor)
    {
        try { return checked(-valor); }
        catch (OverflowException) { throw ErroApi.Validacao("valorCentavos", "O valor excede o limite permitido."); }
    }

    public static DateOnly DataObrigatoria(DateOnly data, string campo)
    {
        if (data == default)
            throw ErroApi.Validacao(campo, "Informe uma data válida (YYYY-MM-DD).");
        return data;
    }

    /// <summary>
    /// Verifica a revisão apenas quando o cliente envia expectedRevision.
    /// Se for omitida, permite edição direta (estilo simplificado).
    /// </summary>
    public static void VerificarRevisaoOpcional(long? esperada, long atual)
    {
        if (esperada is null)
            return;
        if (esperada < 1)
            throw ErroApi.Validacao("expectedRevision", "A revisão esperada deve ser maior que zero.");
        if (esperada != atual)
            throw ErroApi.Conflito("REVISAO_CONFLITANTE", "O registro foi alterado por outra operação. Atualize antes de tentar novamente.", atual);
    }

    public static void ValidarPaginacao(int offset, int limit)
    {
        if (offset < 0 || limit is < 1 or > 100)
            throw ErroApi.Validacao("paginacao", "Informe offset >= 0 e limit entre 1 e 100.");
    }

    public static string GerarHashSha256(string texto) =>
        Convert.ToHexString(SHA256.HashData(Encoding.UTF8.GetBytes(texto)));

    public static string GerarImpressaoDigital(string escopo, string acao, object payload) =>
        GerarHashSha256(JsonSerializer.Serialize(new { escopo, acao, payload }, OpcoesJson));

    public static Guid? LerChaveIdempotenciaOpcional(HttpRequest requisicao)
    {
        if (!requisicao.Headers.TryGetValue("Idempotency-Key", out var valor) || string.IsNullOrWhiteSpace(valor))
            return null;

        if (!Guid.TryParse(valor.ToString(), out var chave) || chave == Guid.Empty)
            throw new ErroApi(400, "CHAVE_INVALIDA", "Se enviado, o cabeçalho Idempotency-Key deve ser um UUID válido.", "Idempotency-Key");

        return chave;
    }
}
