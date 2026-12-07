using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace PlanejamentoFamiliar.Wpf.Api;

/// <summary>Erro devolvido pela API.</summary>
public sealed class ApiException(int status, string mensagem, string? codigo = null) : Exception(mensagem)
{
    public int Status { get; } = status;
    public string? Codigo { get; } = codigo;
}

/// <summary>Cliente HTTP simples da API Node (http://localhost:8080/api).</summary>
public sealed class ApiClient
{
    public static readonly JsonSerializerOptions Json = new(JsonSerializerDefaults.Web)
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.Never
    };

    private readonly HttpClient _http;
    public string? Token { get; private set; }

    public ApiClient(string urlBase)
    {
        var url = urlBase.TrimEnd('/') + "/api/";
        _http = new HttpClient { BaseAddress = new Uri(url), Timeout = TimeSpan.FromSeconds(15) };
    }

    public void DefinirToken(string? token)
    {
        Token = token;
        _http.DefaultRequestHeaders.Authorization = token is null ? null : new AuthenticationHeaderValue("Bearer", token);
    }

    public Task<T> GetAsync<T>(string caminho) => EnviarAsync<T>(HttpMethod.Get, caminho, null);
    public Task<T> PostAsync<T>(string caminho, object? corpo) => EnviarAsync<T>(HttpMethod.Post, caminho, corpo ?? new { });
    public Task<T> PatchAsync<T>(string caminho, object corpo) => EnviarAsync<T>(HttpMethod.Patch, caminho, corpo);
    public Task PostAsync(string caminho, object? corpo) => EnviarAsync<JsonElement?>(HttpMethod.Post, caminho, corpo ?? new { });
    public Task PutAsync(string caminho, object corpo) => EnviarAsync<JsonElement?>(HttpMethod.Put, caminho, corpo);
    public Task DeleteAsync(string caminho, object? corpo = null) => EnviarAsync<JsonElement?>(HttpMethod.Delete, caminho, corpo ?? new { });

    /// <summary>Baixa um arquivo (CSV, PDF) da API.</summary>
    public async Task<byte[]> BaixarAsync(string caminho)
    {
        try
        {
            using var resposta = await _http.GetAsync(caminho.TrimStart('/'));
            if (!resposta.IsSuccessStatusCode) throw new ApiException((int)resposta.StatusCode, $"Erro {(int)resposta.StatusCode} ao baixar o arquivo.");
            return await resposta.Content.ReadAsByteArrayAsync();
        }
        catch (HttpRequestException) { throw new ApiException(0, "Não foi possível conectar à API."); }
    }

    public async Task<List<T>> ListarAsync<T>(string caminho)
    {
        var json = await EnviarAsync<JsonElement>(HttpMethod.Get, caminho, null);
        var lista = json.ValueKind == JsonValueKind.Object && json.TryGetProperty("itens", out var itens) ? itens : json;
        return lista.ValueKind == JsonValueKind.Array ? lista.Deserialize<List<T>>(Json) ?? [] : [];
    }

    private async Task<T> EnviarAsync<T>(HttpMethod metodo, string caminho, object? corpo)
    {
        using var requisicao = new HttpRequestMessage(metodo, caminho.TrimStart('/'));
        if (corpo is not null)
        {
            requisicao.Content = JsonContent.Create(corpo, options: Json);
            if (metodo != HttpMethod.Get)
                requisicao.Headers.Add("Idempotency-Key", Guid.NewGuid().ToString());
        }

        HttpResponseMessage resposta;
        try
        {
            resposta = await _http.SendAsync(requisicao);
        }
        catch (HttpRequestException)
        {
            throw new ApiException(0, "Não foi possível conectar à API. Confira se o Docker está rodando e o endereço está certo.");
        }
        catch (TaskCanceledException)
        {
            throw new ApiException(0, "A API demorou demais para responder.");
        }

        using (resposta)
        {
            var texto = await resposta.Content.ReadAsStringAsync();
            if (!resposta.IsSuccessStatusCode)
            {
                string mensagem = $"Erro {(int)resposta.StatusCode} na API.";
                string? codigo = null;
                try
                {
                    using var doc = JsonDocument.Parse(texto);
                    if (doc.RootElement.TryGetProperty("erro", out var erro)) mensagem = erro.GetString() ?? mensagem;
                    if (doc.RootElement.TryGetProperty("codigo", out var cod)) codigo = cod.GetString();
                }
                catch (JsonException) { }
                throw new ApiException((int)resposta.StatusCode, mensagem, codigo);
            }

            if (string.IsNullOrWhiteSpace(texto)) return default!;
            return JsonSerializer.Deserialize<T>(texto, Json)!;
        }
    }
}
