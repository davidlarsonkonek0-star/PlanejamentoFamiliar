using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Meu perfil (RF-29): nome e apelido que a família vê, dispositivos conectados
/// e sessões abertas, com revogação.
/// </summary>
public class MeuPerfilViewModel : ViewModelBase, IPagina
{
    private string _nome = "", _apelido = "", _email = "";
    private long _revisao;
    private List<Dispositivo> _dispositivos = [];
    private List<SessaoAcesso> _sessoes = [];
    private Dispositivo? _dispositivo;
    private SessaoAcesso? _sessao;

    public string Email { get => _email; set => Definir(ref _email, value); }
    public string Nome { get => _nome; set { if (Definir(ref _nome, value)) Avisar(nameof(Iniciais)); } }
    public string Apelido { get => _apelido; set => Definir(ref _apelido, value); }
    public string Iniciais => string.Concat((string.IsNullOrWhiteSpace(Nome) ? Email : Nome)
        .Split(' ', StringSplitOptions.RemoveEmptyEntries).Take(2).Select(p => char.ToUpper(p[0])));
    public List<Dispositivo> Dispositivos { get => _dispositivos; set => Definir(ref _dispositivos, value); }
    public List<SessaoAcesso> Sessoes { get => _sessoes; set => Definir(ref _sessoes, value); }
    public Dispositivo? Dispositivo { get => _dispositivo; set => Definir(ref _dispositivo, value); }
    public SessaoAcesso? SessaoSelecionada { get => _sessao; set => Definir(ref _sessao, value); }

    public AsyncRelayCommand SalvarCommand { get; }
    public AsyncRelayCommand RevogarDispositivoCommand { get; }
    public AsyncRelayCommand RevogarSessaoCommand { get; }

    public MeuPerfilViewModel()
    {
        SalvarCommand = new AsyncRelayCommand(SalvarAsync);
        RevogarDispositivoCommand = new AsyncRelayCommand(RevogarDispositivoAsync, () => Dispositivo is { RevogadoEm: null });
        RevogarSessaoCommand = new AsyncRelayCommand(RevogarSessaoAsync, () => SessaoSelecionada is { Situacao: "Ativa" });
    }

    public async Task CarregarAsync()
    {
        Email = Sessao.Usuario?.Email ?? "";
        var perfil = await Sessao.Api.GetAsync<Perfil>("me/perfil");
        Nome = perfil.Nome ?? "";
        Apelido = perfil.Apelido ?? "";
        _revisao = perfil.Revision;
        var acessos = await Sessao.Api.GetAsync<Acessos>("me/dispositivos");
        Dispositivos = acessos.Dispositivos.Itens;
        Sessoes = acessos.Sessoes.Itens.OrderByDescending(s => s.CriadaEm).ToList();
    }

    private async Task SalvarAsync()
    {
        if (await Ui.Executar(() => Sessao.Api.PutAsync("me/perfil", new
            {
                nome = string.IsNullOrWhiteSpace(Nome) ? null : Nome.Trim(),
                apelido = string.IsNullOrWhiteSpace(Apelido) ? null : Apelido.Trim(),
                expectedRevision = _revisao
            }), null, "Perfil salvo."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task RevogarDispositivoAsync()
    {
        if (Dispositivo is not { } d || !Ui.Confirmar($"Desconectar \"{d.Nome}\"? Ele precisará entrar de novo.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/dispositivos/{d.Id}/revogar", null), null, "Dispositivo desconectado."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task RevogarSessaoAsync()
    {
        if (SessaoSelecionada is not { } s || !Ui.Confirmar("Encerrar esta sessão?")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/sessoes/{s.Id}/revogar", null), null, "Sessão encerrada."))
            await Ui.Executar(CarregarAsync);
    }
}
