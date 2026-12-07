using System.Globalization;
using System.Windows;
using PlanejamentoFamiliar.Wpf.Commands;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Tela Compromissos da Casa: cadastrar, pagar e cancelar contas da família.</summary>
public class CompromissosViewModel : ViewModelBase, IPagina
{
    private List<Compromisso> _todos = [];
    private List<Compromisso> _lista = [];
    private List<Conta> _contas = [];
    private Compromisso? _selecionado;
    private Conta? _conta;
    private string _subtitulo = "", _nome = "", _valor = "", _valorPago = "";
    private DateTime? _vencimento = DateTime.Today.AddDays(7);
    private bool _ehFamilia, _mostrarTodos;

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string Nome { get => _nome; set => Definir(ref _nome, value); }
    public string Valor { get => _valor; set => Definir(ref _valor, value); }
    public string ValorPago { get => _valorPago; set => Definir(ref _valorPago, value); }
    public DateTime? Vencimento { get => _vencimento; set => Definir(ref _vencimento, value); }
    public List<Compromisso> Lista { get => _lista; set => Definir(ref _lista, value); }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public Conta? Conta { get => _conta; set => Definir(ref _conta, value); }

    /// <summary>Compromissos só existem em família; a tela mostra um aviso no modo Pessoal.</summary>
    public bool EhFamilia
    {
        get => _ehFamilia;
        set { if (Definir(ref _ehFamilia, value)) Avisar(nameof(EhPessoal)); }
    }
    public bool EhPessoal => !EhFamilia;

    public bool MostrarTodos
    {
        get => _mostrarTodos;
        set { if (Definir(ref _mostrarTodos, value)) Filtrar(); }
    }

    /// <summary>Ao selecionar um compromisso, sugere pagar o valor que falta.</summary>
    public Compromisso? Selecionado
    {
        get => _selecionado;
        set
        {
            if (Definir(ref _selecionado, value) && value is not null)
                ValorPago = (Dinheiro.Centavos(value.AbertoCentavos) / 100m).ToString("0.00", new CultureInfo("pt-BR"));
        }
    }

    public AsyncRelayCommand CriarCommand { get; }
    public AsyncRelayCommand PagarCommand { get; }
    public AsyncRelayCommand CancelarCommand { get; }

    private Guid FamiliaId => Sessao.Escopo.FamiliaId!.Value;

    public CompromissosViewModel()
    {
        CriarCommand = new AsyncRelayCommand(CriarAsync);
        PagarCommand = new AsyncRelayCommand(PagarAsync, () => Selecionado is not null);
        CancelarCommand = new AsyncRelayCommand(CancelarAsync, () => Selecionado is not null);
    }

    public async Task CarregarAsync()
    {
        EhFamilia = Sessao.Escopo.EhFamilia;
        Subtitulo = EhFamilia ? $"Contas a pagar da {Sessao.Escopo.Nome}" : "Disponível só para famílias";
        if (!EhFamilia) return;

        Contas = (await Sessao.Api.ListarAsync<Conta>($"familias/{FamiliaId}/contas")).Where(c => !c.Arquivada).ToList();
        Conta = Contas.FirstOrDefault();
        _todos = await Sessao.Api.ListarAsync<Compromisso>($"familias/{FamiliaId}/compromissos?limit=100");
        Filtrar();
    }

    private void Filtrar() =>
        Lista = (MostrarTodos ? _todos : _todos.Where(c => c.EmAberto)).OrderBy(c => c.Vencimento).ToList();

    private async Task CriarAsync()
    {
        if (!Ui.Exigir(Nome, "Nome")) return;
        var valor = Ui.CentavosDe(Valor, "Valor");
        if (valor is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Compromisso>>($"familias/{FamiliaId}/compromissos", new
            {
                nome = Nome.Trim(),
                valorCentavos = valor,
                vencimento = Dinheiro.Data(Vencimento),
                atribuidoId = (Guid?)null
            }), null, "Compromisso cadastrado."))
        {
            Nome = "";
            Valor = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task PagarAsync()
    {
        if (Selecionado is not { } c) return;
        if (Conta is null) { Ui.Mensagem("A família precisa de uma conta da Casa. Crie em Contas."); return; }
        var valor = Ui.CentavosDe(ValorPago, "Valor pago");
        if (valor is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<object>>($"familias/{FamiliaId}/compromissos/{c.Id}/pagamentos", new
            {
                contaId = Conta.Id,
                valorCentavos = valor,
                data = Dinheiro.Data(DateTime.Today)
            }), null, "Pagamento registrado."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task CancelarAsync()
    {
        if (Selecionado is not { } c) return;
        var motivo = Pergunta.Mostrar(Application.Current.MainWindow, "Cancelar compromisso", $"Por que cancelar \"{c.Nome}\"?");
        if (string.IsNullOrWhiteSpace(motivo)) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Compromisso>>($"compromissos/{c.Id}/cancelamentos",
                new { familiaId = FamiliaId, motivo, expectedRevision = c.Revision }), null, "Compromisso cancelado."))
            await Ui.Executar(CarregarAsync);
    }
}
