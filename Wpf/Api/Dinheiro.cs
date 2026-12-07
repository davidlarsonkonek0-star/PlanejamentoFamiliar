using System.Globalization;

namespace PlanejamentoFamiliar.Wpf.Api;

/// <summary>Converte entre centavos (texto, como a API usa) e reais.</summary>
public static class Dinheiro
{
    private static readonly CultureInfo Br = CultureInfo.GetCultureInfo("pt-BR");

    public static long Centavos(string? centavos) => long.TryParse(centavos, out var v) ? v : 0;

    public static string Formatar(string? centavos) => Formatar(Centavos(centavos));
    public static string Formatar(long centavos) => (centavos / 100m).ToString("C", Br);

    /// <summary>"45,90" ou "45.90" ou "R$ 1.234,56" → "4590". Retorna null se for inválido.</summary>
    public static string? ParaCentavos(string? texto)
    {
        if (string.IsNullOrWhiteSpace(texto)) return null;
        var limpo = texto.Replace("R$", "").Replace(" ", "").Trim();
        if (limpo.Contains(',')) limpo = limpo.Replace(".", "").Replace(',', '.');
        if (!decimal.TryParse(limpo, NumberStyles.Number, CultureInfo.InvariantCulture, out var reais) || reais < 0) return null;
        return ((long)Math.Round(reais * 100m)).ToString(CultureInfo.InvariantCulture);
    }

    public static string Data(DateTime? data) => (data ?? DateTime.Today).ToString("yyyy-MM-dd");
}
