using System.Buffers.Text;
using System.Security.Claims;
using System.Security.Cryptography;
using System.Text;
using System.Text.Encodings.Web;
using System.Text.Json;
using BackendApi.Models;
using BackendApi.Repositories;
using Microsoft.AspNetCore.Authentication;
using Microsoft.Extensions.Options;

namespace BackendApi.Infraestrutura;

public sealed class JwtService(IConfiguration configuracao)
{
    private readonly byte[] segredo = Encoding.UTF8.GetBytes(
        Environment.GetEnvironmentVariable("JWT_SECRET")
        ?? configuracao["Jwt:Secret"]
        ?? "luminous-wallet-chave-dev-local-trocar-em-producao");

    public TimeSpan TempoExpiracao { get; } = TimeSpan.FromHours(
        Math.Clamp(configuracao.GetValue("Jwt:HorasExpiracao", 8), 1, 168));

    public string GerarToken(Guid usuarioId, string email, Guid sessaoId, Guid dispositivoId, DateTimeOffset expiraEm)
    {
        var headerJson = """{"alg":"HS256","typ":"JWT"}""";
        var payloadObj = new
        {
            id = usuarioId.ToString(),
            sub = usuarioId.ToString(),
            email,
            sid = sessaoId.ToString(),
            did = dispositivoId.ToString(),
            iat = DateTimeOffset.UtcNow.ToUnixTimeSeconds(),
            exp = expiraEm.ToUnixTimeSeconds()
        };
        var payloadJson = JsonSerializer.Serialize(payloadObj);

        var headerB64 = Base64Url.EncodeToString(Encoding.UTF8.GetBytes(headerJson));
        var payloadB64 = Base64Url.EncodeToString(Encoding.UTF8.GetBytes(payloadJson));
        var conteudo = $"{headerB64}.{payloadB64}";
        var assinatura = Assinar(conteudo);
        return $"{conteudo}.{assinatura}";
    }

    public UsuarioAutenticado? ValidarToken(string token)
    {
        var partes = token.Split('.');
        if (partes.Length != 3)
            return null;

        var esperado = Assinar($"{partes[0]}.{partes[1]}");
        if (!CryptographicOperations.FixedTimeEquals(
                Encoding.UTF8.GetBytes(esperado),
                Encoding.UTF8.GetBytes(partes[2])))
            return null;

        try
        {
            var payloadBytes = Base64Url.DecodeFromChars(partes[1]);
            using var doc = JsonDocument.Parse(payloadBytes);
            var root = doc.RootElement;

            if (root.TryGetProperty("exp", out var expProp) && expProp.TryGetInt64(out var expUnix))
            {
                if (DateTimeOffset.FromUnixTimeSeconds(expUnix) <= DateTimeOffset.UtcNow)
                    return null;
            }

            var sub = root.TryGetProperty("id", out var idProp) ? idProp.GetString()
                : root.TryGetProperty("sub", out var subProp) ? subProp.GetString() : null;
            var sid = root.TryGetProperty("sid", out var sidProp) ? sidProp.GetString() : null;
            var email = root.TryGetProperty("email", out var emailProp) ? emailProp.GetString() ?? "" : "";

            if (!Guid.TryParse(sub, out var usuarioId) || !Guid.TryParse(sid, out var sessaoId))
                return null;

            return new UsuarioAutenticado(usuarioId, sessaoId, email);
        }
        catch
        {
            return null;
        }
    }

    private string Assinar(string conteudo)
    {
        using var hmac = new HMACSHA256(segredo);
        var hash = hmac.ComputeHash(Encoding.UTF8.GetBytes(conteudo));
        return Base64Url.EncodeToString(hash);
    }
}

public sealed class AutenticacaoJwtHandler(
    IOptionsMonitor<AuthenticationSchemeOptions> opcoes,
    ILoggerFactory logger,
    UrlEncoder encoder,
    JwtService jwtService,
    UsuarioRepository usuarioRepository)
    : AuthenticationHandler<AuthenticationSchemeOptions>(opcoes, logger, encoder)
{
    public const string NomeEsquema = "BearerJwt";

    protected override async Task<AuthenticateResult> HandleAuthenticateAsync()
    {
        var cabecalho = Request.Headers.Authorization.ToString();
        if (string.IsNullOrWhiteSpace(cabecalho) || !cabecalho.StartsWith("Bearer ", StringComparison.OrdinalIgnoreCase))
            return AuthenticateResult.NoResult();

        var token = cabecalho["Bearer ".Length..].Trim();
        var dados = jwtService.ValidarToken(token);
        if (dados is null)
            return AuthenticateResult.Fail("Token JWT inválido ou expirado.");

        var sessaoAtiva = await usuarioRepository.SessaoEstaAtivaAsync(dados.UsuarioId, dados.SessaoId, Context.RequestAborted);
        if (!sessaoAtiva)
            return AuthenticateResult.Fail("Sessão revogada ou expirada.");

        var claims = new[]
        {
            new Claim(ClaimTypes.NameIdentifier, dados.UsuarioId.ToString()),
            new Claim(ClaimTypes.Sid, dados.SessaoId.ToString()),
            new Claim(ClaimTypes.Email, dados.Email)
        };
        var identidade = new ClaimsIdentity(claims, NomeEsquema);
        return AuthenticateResult.Success(new AuthenticationTicket(new ClaimsPrincipal(identidade), NomeEsquema));
    }

    public static UsuarioAutenticado ExtrairAtor(ClaimsPrincipal user)
    {
        if (!Guid.TryParse(user.FindFirstValue(ClaimTypes.NameIdentifier), out var usuarioId) ||
            !Guid.TryParse(user.FindFirstValue(ClaimTypes.Sid), out var sessaoId))
        {
            throw ErroApi.NaoAutenticado();
        }
        var email = user.FindFirstValue(ClaimTypes.Email) ?? "";
        return new UsuarioAutenticado(usuarioId, sessaoId, email);
    }
}
