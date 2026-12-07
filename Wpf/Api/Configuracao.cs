using System.IO;
using System.Text.Json;

namespace PlanejamentoFamiliar.Wpf.Api;

/// <summary>Preferências salvas em %LocalAppData%\Luminous Wallet\desktop.json.</summary>
public sealed class Configuracao
{
    public string UrlApi { get; set; } = "http://localhost:8080";
    public string? UltimoEmail { get; set; }
    /// <summary>Dispositivo registrado na API para cada e-mail (duas pessoas podem usar o mesmo PC).</summary>
    public Dictionary<string, Guid> Dispositivos { get; set; } = new(StringComparer.OrdinalIgnoreCase);
    public bool TemaEscuro { get; set; }
    public bool AltoContraste { get; set; }
    /// <summary>Tamanho da fonte/telas: 1 = normal, 1.15 = grande, 1.3 = maior.</summary>
    public double Escala { get; set; } = 1;

    private static string Arquivo => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Luminous Wallet", "desktop.json");

    public static Configuracao Carregar()
    {
        try { return JsonSerializer.Deserialize<Configuracao>(File.ReadAllText(Arquivo)) ?? new(); }
        catch { return new(); }
    }

    public void Salvar()
    {
        try
        {
            Directory.CreateDirectory(Path.GetDirectoryName(Arquivo)!);
            File.WriteAllText(Arquivo, JsonSerializer.Serialize(this));
        }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
    }
}
