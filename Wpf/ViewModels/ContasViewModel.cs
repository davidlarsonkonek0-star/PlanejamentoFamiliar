using System.Windows;
using PlanejamentoFamiliar.Wpf.Commands;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Opção do ComboBox de tipo de conta (texto na tela + código da API).</summary>
public record TipoConta(string Texto, string Codigo)
{
    public override string ToString() => Texto;
}

/// <summary>Tela Contas: criar, listar e arquivar contas do escopo atual.</summary>
public class ContasViewModel : ViewModelBase, IPagina
{
    private List<Conta> _todas = [];
    private List<Conta> _lista = [];
    private Conta? _selecionada;
    private string _subtitulo = "";
    private string _nome = "";
    private string _saldo = "0,00";
    private bool _mostrarArquivadas;

    private static readonly IReadOnlyList<TipoConta> TodosTipos =
        [new("Corrente", "CORRENTE"), new("Poupança", "POUPANCA"), new("Carteira", "CARTEIRA")];

    private TipoConta _tipo = TodosTipos[0];
    public IReadOnlyList<TipoConta> Tipos => TodosTipos;

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string Nome { get => _nome; set => Definir(ref _nome, value); }
    public string Saldo { get => _saldo; set => Definir(ref _saldo, value); }
    public TipoConta Tipo { get => _tipo; set => Definir(ref _tipo, value); }
    public List<Conta> Lista { get => _lista; set => Definir(ref _lista, value); }
    public Conta? Selecionada { get => _selecionada; set => Definir(ref _selecionada, value); }

    public bool MostrarArquivadas
    {
        get => _mostrarArquivadas;
        set { if (Definir(ref _mostrarArquivadas, value)) Filtrar(); }
    }

    public AsyncRelayCommand CriarCommand { get; }
    public AsyncRelayCommand ArquivarCommand { get; }

    public ContasViewModel()
    {
        CriarCommand = new AsyncRelayCommand(CriarAsync);
        // O botão "Arquivar" só fica ativo com uma conta selecionada.
        ArquivarCommand = new AsyncRelayCommand(ArquivarAsync, () => Selecionada is not null);
    }

    public async Task CarregarAsync()
    {
        Subtitulo = Sessao.Escopo.EhFamilia ? $"Contas da Casa · {Sessao.Escopo.Nome}" : "Suas contas pessoais";
        _todas = await Sessao.Api.ListarAsync<Conta>($"{Sessao.Escopo.Caminho}/contas");
        Filtrar();
    }

    private void Filtrar() => Lista = MostrarArquivadas ? _todas : _todas.Where(c => !c.Arquivada).ToList();

    private async Task CriarAsync()
    {
        if (!Ui.Exigir(Nome, "Nome")) return;
        var saldo = Dinheiro.ParaCentavos(Saldo) ?? "0";
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Conta>>($"{Sessao.Escopo.Caminho}/contas",
                new { nome = Nome.Trim(), tipo = Tipo.Codigo, saldoInicialCentavos = saldo }), null, "Conta criada."))
        {
            Nome = "";
            Saldo = "0,00";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task ArquivarAsync()
    {
        if (Selecionada is not { } conta) return;
        if (!Ui.Confirmar($"Arquivar a conta \"{conta.Nome}\"?")) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<Conta>>($"{Sessao.Escopo.Caminho}/contas/{conta.Id}",
                new { arquivada = true, expectedRevision = conta.Revision }), null, "Conta arquivada."))
            await Ui.Executar(CarregarAsync);
    }
}
