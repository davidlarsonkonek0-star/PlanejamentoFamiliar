namespace PlanejamentoFamiliar.Wpf.Api;

/// <summary>Estado global simples do app: configuração, cliente da API, usuário e escopo atual.</summary>
public static class Sessao
{
    public static Configuracao Config { get; } = Configuracao.Carregar();
    public static ApiClient Api { get; private set; } = new(Config.UrlApi);
    public static Identidade? Usuario { get; private set; }
    public static Escopo Escopo { get; set; } = new("Pessoal", null, null);

    public static void TrocarServidor(string url)
    {
        Config.UrlApi = url.Trim();
        Api = new ApiClient(Config.UrlApi);
    }

    public static async Task EntrarAsync(string email, string senha)
    {
        Config.Dispositivos.TryGetValue(email, out var dispositivo);
        RespostaLogin resposta;
        try
        {
            resposta = await LoginAsync(email, senha, dispositivo == Guid.Empty ? null : dispositivo);
        }
        catch (ApiException erro) when (dispositivo != Guid.Empty && erro.Status is 400 or 404)
        {
            // O dispositivo salvo foi revogado ou é de outra pessoa: registra um novo.
            resposta = await LoginAsync(email, senha, null);
        }
        Api.DefinirToken(resposta.Token);
        Usuario = resposta.Identidade;
        Config.UltimoEmail = email;
        Config.Dispositivos[email] = resposta.DispositivoId;
        Config.Salvar();
    }

    private static Task<RespostaLogin> LoginAsync(string email, string senha, Guid? dispositivoId) =>
        Api.PostAsync<RespostaLogin>("auth/login", new
        {
            email,
            senha,
            nomeDispositivo = "Desktop " + Environment.MachineName,
            dispositivoId
        });

    public static Task CadastrarAsync(string nome, string email, string senha) =>
        Api.PostAsync<Identidade>("auth/cadastros", new { email, senha, nome = string.IsNullOrWhiteSpace(nome) ? null : nome });

    public static async Task SairAsync()
    {
        try { await Api.PostAsync("me/sessoes/atual/revogar", null); } catch (ApiException) { }
        Api.DefinirToken(null);
        Usuario = null;
        Escopo = new("Pessoal", null, null);
    }
}
