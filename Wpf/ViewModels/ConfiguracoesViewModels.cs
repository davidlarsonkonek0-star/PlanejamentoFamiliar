using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

public sealed record OpcaoEscala(string Texto, double Valor)
{
    public override string ToString() => Texto;
}

/// <summary>
/// Tela Configurações (RF-25 no desktop): tema, alto contraste, fonte ampliável e servidor da API.
/// O foco por teclado já vem nos estilos (Tab percorre tudo e o campo focado fica destacado).
/// </summary>
public class ConfiguracoesViewModel : ViewModelBase, IPagina
{
    private readonly MainViewModel _principal;
    private string _urlApi = Sessao.Config.UrlApi;

    public static IReadOnlyList<OpcaoEscala> Escalas { get; } = [new("Normal", 1), new("Grande", 1.15), new("Maior", 1.3)];

    public ConfiguracoesViewModel(MainViewModel principal)
    {
        _principal = principal;
        TestarCommand = new AsyncRelayCommand(TestarAsync);
    }

    public bool TemaEscuro { get => _principal.TemaEscuro; set { _principal.TemaEscuro = value; Avisar(); } }
    public bool AltoContraste { get => _principal.AltoContraste; set { _principal.AltoContraste = value; Avisar(); } }

    public OpcaoEscala Escala
    {
        get => Escalas.FirstOrDefault(e => Math.Abs(e.Valor - _principal.Escala) < 0.01) ?? Escalas[0];
        set { _principal.Escala = value.Valor; Avisar(); }
    }

    public string UrlApi { get => _urlApi; set => Definir(ref _urlApi, value); }
    public string Versao => $"Luminous Wallet Desktop {typeof(App).Assembly.GetName().Version?.ToString(3)}";
    public AsyncRelayCommand TestarCommand { get; }

    public Task CarregarAsync() => Task.CompletedTask;

    private async Task TestarAsync()
    {
        var api = new ApiClient(UrlApi);
        if (await Ui.Executar(() => api.GetAsync<System.Text.Json.JsonElement>("saude")))
        {
            Sessao.Config.UrlApi = UrlApi.Trim();
            Sessao.Config.Salvar();
            Ui.Mensagem("A API respondeu. O novo endereço vale a partir do próximo login.");
        }
    }
}
