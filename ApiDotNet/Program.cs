using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using BackendApi.Services;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Identity;
using Npgsql;

var apenasMigrar = args.Contains("--migrate-only", StringComparer.Ordinal);
var builder = WebApplication.CreateBuilder(args.Where(a => a != "--migrate-only").ToArray());

var connectionString = builder.Configuration.GetConnectionString("Wallet")
    ?? "Host=127.0.0.1;Port=5432;Database=luminous_simples;Username=luminous;Password=luminous";

// Banco de dados PostgreSQL + Repositorios
builder.Services.AddSingleton(_ => NpgsqlDataSource.Create(connectionString));
builder.Services.AddSingleton<BancoDados>();
builder.Services.AddSingleton<AuditoriaRepository>();
builder.Services.AddSingleton<UsuarioRepository>();
builder.Services.AddSingleton<FamiliaRepository>();
builder.Services.AddSingleton<CarteiraRepository>();
builder.Services.AddSingleton<CartaoRepository>();
builder.Services.AddSingleton<CasaRepository>();
builder.Services.AddSingleton<PlanejamentoRepository>();

// Servicos de negocio
builder.Services.AddSingleton(TimeProvider.System);
builder.Services.AddSingleton<IPasswordHasher<Usuario>, PasswordHasher<Usuario>>();
builder.Services.AddSingleton<JwtService>();
builder.Services.AddSingleton<ComandoService>();
builder.Services.AddSingleton<AutenticacaoService>();
builder.Services.AddSingleton<FamiliaService>();
builder.Services.AddSingleton<PermissaoService>();
builder.Services.AddSingleton<CarteiraService>();
builder.Services.AddSingleton<SincronizacaoService>();
builder.Services.AddSingleton<PortabilidadeService>();
builder.Services.AddSingleton<CartaoService>();
builder.Services.AddSingleton<CasaService>();
builder.Services.AddSingleton<PlanejamentoService>();

// Autenticacao JWT simples + CORS local + Controllers MVC + OpenAPI
builder.Services.AddAuthentication(AutenticacaoJwtHandler.NomeEsquema)
    .AddScheme<AuthenticationSchemeOptions, AutenticacaoJwtHandler>(AutenticacaoJwtHandler.NomeEsquema, _ => { });
builder.Services.AddAuthorization();
builder.Services.AddCors(opcoes =>
{
    opcoes.AddDefaultPolicy(politica => politica
        .AllowAnyOrigin()
        .AllowAnyHeader()
        .AllowAnyMethod());
});
builder.Services.AddControllers();
builder.Services.AddOpenApi("v1");

var app = builder.Build();

using (var scope = app.Services.CreateScope())
{
    var banco = scope.ServiceProvider.GetRequiredService<BancoDados>();
    await banco.AplicarMigracoesAsync();
}

if (apenasMigrar)
    return;

app.UseMiddleware<ErroMiddleware>();
app.UseCors();
app.UseDefaultFiles();
app.UseStaticFiles();
app.UseAuthentication();
app.UseAuthorization();

app.MapControllers();
app.MapGet("/homologacao/familias", () => Results.Redirect("/familias.html"));

if (app.Environment.IsDevelopment())
    app.MapOpenApi();

app.Run();
