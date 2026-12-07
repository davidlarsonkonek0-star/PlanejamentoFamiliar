using System.Windows;
using System.Windows.Controls;
using System.Windows.Threading;
using PlanejamentoFamiliar.Wpf.Commands;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// ViewModel da janela principal: login/cadastro, escolha da carteira (Pessoal ou família),
/// menu, tema e aviso rápido (toast). A página aberta é um ViewModel; o XAML escolhe a tela
/// certa para ele pelos DataTemplates em MainWindow.xaml.
/// </summary>
/// <summary>Item do menu lateral; Grupo separa a base comum e as áreas de cada trabalho.</summary>
public record ItemMenu(string Texto, string Codigo, string Grupo);

public class MainViewModel : ViewModelBase
{
    private readonly DispatcherTimer _timerToast = new() { Interval = TimeSpan.FromSeconds(3) };
    private bool _carregandoEscopos;

    // ---------- Login ----------
    private string _urlApi = Sessao.Config.UrlApi;
    private string _email = Sessao.Config.UltimoEmail ?? "";
    private string _nome = "";
    private bool _modoCadastro;
    private bool _logado;

    public string UrlApi { get => _urlApi; set => Definir(ref _urlApi, value); }
    public string Email { get => _email; set => Definir(ref _email, value); }
    public string Nome { get => _nome; set => Definir(ref _nome, value); }

    public bool ModoCadastro
    {
        get => _modoCadastro;
        set
        {
            if (!Definir(ref _modoCadastro, value)) return;
            Avisar(nameof(TextoEntrar));
            Avisar(nameof(TextoAlternar));
            Avisar(nameof(SubtituloLogin));
        }
    }

    public string TextoEntrar => ModoCadastro ? "Criar conta e entrar" : "Entrar";
    public string TextoAlternar => ModoCadastro ? "Já tenho conta" : "Criar uma conta";
    public string SubtituloLogin => ModoCadastro ? "Crie seu acesso (senha com 8+ caracteres)" : "Entre para ver sua carteira";

    /// <summary>Troca entre a tela de login e o aplicativo.</summary>
    public bool Logado
    {
        get => _logado;
        set { if (Definir(ref _logado, value)) Avisar(nameof(Deslogado)); }
    }
    public bool Deslogado => !Logado;

    // ---------- Aplicativo ----------
    private List<Escopo> _escopos = [];
    private Escopo? _escopo;
    private ItemMenu _menu;
    private IPagina? _pagina;
    private string _textoUsuario = "";
    private bool _temaEscuro = Sessao.Config.TemaEscuro;

    /// <summary>
    /// Menu agrupado como no documento do trabalho: base comum, Trabalho A (Casa) e Trabalho B (Planejamento).
    /// </summary>
    public IReadOnlyList<ItemMenu> Menu { get; } =
    [
        new("Início", "inicio", "BASE"), new("Contas", "contas", "BASE"), new("Lançamentos", "lancamentos", "BASE"),
        new("Transferências", "transferencias", "BASE"),
        new("Categorias", "categorias", "BASE"),
        new("Família", "familia", "CASA"), new("Convites e pedidos", "convites", "CASA"), new("Permissões", "permissoes", "CASA"),
        new("Compromissos da Casa", "compromissos", "CASA"), new("Gastos e reembolsos", "gastos", "CASA"), new("Histórico", "historico", "CASA"),
        new("Cartões e faturas", "cartoes", "PLANEJAMENTO"), new("Planejamento", "planejamento", "PLANEJAMENTO"),
        new("Metas e orçamentos", "metas", "PLANEJAMENTO"), new("Relatórios e dados", "relatorios", "PLANEJAMENTO"),
        new("Meu perfil", "perfil", "VOCÊ"), new("Configurações", "configuracoes", "VOCÊ")
    ];

    public List<Escopo> Escopos { get => _escopos; set => Definir(ref _escopos, value); }
    public string TextoUsuario { get => _textoUsuario; set => Definir(ref _textoUsuario, value); }
    public IPagina? Pagina { get => _pagina; set => Definir(ref _pagina, value); }

    public Escopo? Escopo
    {
        get => _escopo;
        set
        {
            if (!Definir(ref _escopo, value) || _carregandoEscopos || value is null) return;
            Sessao.Escopo = value;
            _ = AbrirPaginaAsync();
        }
    }

    public ItemMenu MenuSelecionado
    {
        get => _menu;
        set { if (Definir(ref _menu, value) && Logado) _ = AbrirPaginaAsync(); }
    }

    public bool TemaEscuro
    {
        get => _temaEscuro;
        set
        {
            if (!Definir(ref _temaEscuro, value)) return;
            Sessao.Config.TemaEscuro = value;
            Sessao.Config.Salvar();
            App.AplicarTema(value, AltoContraste);
        }
    }

    private bool _altoContraste = Sessao.Config.AltoContraste;
    public bool AltoContraste
    {
        get => _altoContraste;
        set
        {
            if (!Definir(ref _altoContraste, value)) return;
            Sessao.Config.AltoContraste = value;
            Sessao.Config.Salvar();
            App.AplicarTema(TemaEscuro, value);
        }
    }

    private double _escala = Sessao.Config.Escala is >= 1 and <= 1.5 ? Sessao.Config.Escala : 1;
    /// <summary>Zoom das telas (fonte ampliável). A MainWindow aplica com um LayoutTransform.</summary>
    public double Escala
    {
        get => _escala;
        set
        {
            if (!Definir(ref _escala, value)) return;
            Sessao.Config.Escala = value;
            Sessao.Config.Salvar();
        }
    }

    // ---------- Toast ----------
    private string _textoToast = "";
    private bool _toastVisivel;
    public string TextoToast { get => _textoToast; set => Definir(ref _textoToast, value); }
    public bool ToastVisivel { get => _toastVisivel; set => Definir(ref _toastVisivel, value); }

    // ---------- Comandos ----------
    public RelayCommand AlternarCommand { get; }
    public AsyncRelayCommand EntrarCommand { get; }
    public AsyncRelayCommand SairCommand { get; }
    public AsyncRelayCommand NovaFamiliaCommand { get; }

    public MainViewModel()
    {
        _menu = Menu[0];
        _timerToast.Tick += (_, _) => { ToastVisivel = false; _timerToast.Stop(); };
        AlternarCommand = new RelayCommand(() => ModoCadastro = !ModoCadastro);
        // O PasswordBox não aceita Binding (por segurança), então a tela o envia como parâmetro.
        EntrarCommand = new AsyncRelayCommand(p => EntrarAsync(p as PasswordBox));
        SairCommand = new AsyncRelayCommand(SairAsync);
        NovaFamiliaCommand = new AsyncRelayCommand(NovaFamiliaAsync);
    }

    private async Task EntrarAsync(PasswordBox? campoSenha)
    {
        if (!Ui.Exigir(UrlApi, "Endereço da API") || !Ui.Exigir(Email, "E-mail")) return;
        var email = Email.Trim();
        var senha = campoSenha?.Password ?? "";
        Sessao.TrocarServidor(UrlApi);

        var ok = await Ui.Executar(async () =>
        {
            if (ModoCadastro) await Sessao.CadastrarAsync(Nome.Trim(), email, senha);
            await Sessao.EntrarAsync(email, senha);
        });
        if (!ok) return;

        campoSenha?.Clear();
        TextoUsuario = Sessao.Usuario?.Email ?? "";
        Logado = true;
        await CarregarEscoposAsync(null);
    }

    private async Task SairAsync()
    {
        await Sessao.SairAsync();
        Pagina = null;
        Logado = false;
    }

    private async Task CarregarEscoposAsync(Guid? selecionar)
    {
        var escopos = new List<Escopo> { new("Pessoal", null, null) };
        await Ui.Executar(async () =>
        {
            var familias = await Sessao.Api.ListarAsync<ContextoFamilia>("familias");
            escopos.AddRange(familias.Select(f => new Escopo(f.Familia.Nome, f.Familia.Id, f.Papel)));
        });

        _carregandoEscopos = true;
        Escopos = escopos;
        Escopo = escopos.FirstOrDefault(x => x.FamiliaId == selecionar)
            ?? escopos.FirstOrDefault(x => x.EhFamilia) ?? escopos[0];
        _carregandoEscopos = false;
        Sessao.Escopo = Escopo!;
        await AbrirPaginaAsync();
    }

    private async Task NovaFamiliaAsync()
    {
        var nome = Pergunta.Mostrar(Application.Current.MainWindow, "Nova família", "Nome da família (ex.: Casa Silva)");
        if (string.IsNullOrWhiteSpace(nome)) return;
        Envelope<Familia>? criada = null;
        if (await Ui.Executar(async () => criada = await Sessao.Api.PostAsync<Envelope<Familia>>("familias",
                new { nome, fusoHorario = "America/Sao_Paulo" }), null, "Família criada."))
            await CarregarEscoposAsync(criada?.Recurso.Id);
    }

    private async Task AbrirPaginaAsync()
    {
        IPagina pagina = MenuSelecionado.Codigo switch
        {
            "contas" => new ContasViewModel(),
            "lancamentos" => new LancamentosViewModel(),
            "categorias" => new CategoriasViewModel(),
            "transferencias" => new TransferenciasViewModel(),
            "gastos" => new GastosCasaViewModel(),
            "familia" => new FamiliaViewModel(),
            "convites" => new ConvitesSolicitacoesViewModel(),
            "permissoes" => new MembrosPermissoesViewModel(),
            "compromissos" => new CompromissosViewModel(),
            "historico" => new HistoricoAuditoriaViewModel(),
            "cartoes" => new CartoesFaturasViewModel(),
            "planejamento" => new PlanejamentoViewModel(),
            "metas" => new MetasViewModel(),
            "relatorios" => new RelatoriosViewModel(),
            "perfil" => new MeuPerfilViewModel(),
            "configuracoes" => new ConfiguracoesViewModel(this),
            _ => new InicioViewModel()
        };
        Pagina = pagina;
        await Ui.Executar(pagina.CarregarAsync);
    }

    /// <summary>Recarrega o seletor de carteira (ex.: depois de entrar ou sair de uma família).</summary>
    public Task RecarregarEscoposAsync() => CarregarEscoposAsync(Sessao.Escopo.FamiliaId);

    public void MostrarAviso(string texto)
    {
        TextoToast = texto;
        ToastVisivel = true;
        _timerToast.Stop();
        _timerToast.Start();
    }
}
