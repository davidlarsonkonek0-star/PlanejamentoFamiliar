using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Tela Categorias (RF-30): criar por tipo e escopo, renomear e arquivar mantendo o histórico.</summary>
public class CategoriasViewModel : ViewModelBase, IPagina
{
    private List<Categoria> _todas = [];
    private List<Categoria> _lista = [];
    private Categoria? _selecionada;
    private string _subtitulo = "", _nome = "", _novoNome = "";
    private Opcao _natureza = Naturezas[1];
    private bool _mostrarArquivadas;
    private int _receitas, _despesas, _arquivadas;

    public static IReadOnlyList<Opcao> Naturezas { get; } = [new("Receita", "RECEITA"), new("Despesa", "DESPESA")];

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string Nome { get => _nome; set => Definir(ref _nome, value); }
    public string NovoNome { get => _novoNome; set => Definir(ref _novoNome, value); }
    public Opcao Natureza { get => _natureza; set => Definir(ref _natureza, value); }
    public List<Categoria> Lista { get => _lista; set => Definir(ref _lista, value); }
    public int Receitas { get => _receitas; set => Definir(ref _receitas, value); }
    public int Despesas { get => _despesas; set => Definir(ref _despesas, value); }
    public int Arquivadas { get => _arquivadas; set => Definir(ref _arquivadas, value); }

    public Categoria? Selecionada
    {
        get => _selecionada;
        set { if (Definir(ref _selecionada, value)) NovoNome = value?.Nome ?? ""; }
    }

    public bool MostrarArquivadas
    {
        get => _mostrarArquivadas;
        set { if (Definir(ref _mostrarArquivadas, value)) Filtrar(); }
    }

    public AsyncRelayCommand CriarCommand { get; }
    public AsyncRelayCommand RenomearCommand { get; }
    public AsyncRelayCommand ArquivarCommand { get; }

    public CategoriasViewModel()
    {
        CriarCommand = new AsyncRelayCommand(CriarAsync);
        RenomearCommand = new AsyncRelayCommand(RenomearAsync, () => Selecionada is not null);
        ArquivarCommand = new AsyncRelayCommand(ArquivarAsync, () => Selecionada is not null);
    }

    public async Task CarregarAsync()
    {
        Subtitulo = Sessao.Escopo.EhFamilia ? $"Categorias da Casa · {Sessao.Escopo.Nome}" : "Suas categorias pessoais";
        _todas = await Sessao.Api.ListarAsync<Categoria>($"{Sessao.Escopo.Caminho}/categorias");
        Receitas = _todas.Count(c => !c.Arquivada && c.Natureza == "RECEITA");
        Despesas = _todas.Count(c => !c.Arquivada && c.Natureza == "DESPESA");
        Arquivadas = _todas.Count(c => c.Arquivada);
        Filtrar();
    }

    private void Filtrar() => Lista = (MostrarArquivadas ? _todas : _todas.Where(c => !c.Arquivada))
        .OrderBy(c => c.Natureza).ThenBy(c => c.Nome).ToList();

    private async Task CriarAsync()
    {
        if (!Ui.Exigir(Nome, "Nome")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Categoria>>($"{Sessao.Escopo.Caminho}/categorias",
                new { nome = Nome.Trim(), natureza = Natureza.Codigo }), null, "Categoria criada."))
        {
            Nome = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task RenomearAsync()
    {
        if (Selecionada is not { } c || !Ui.Exigir(NovoNome, "Novo nome")) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<Categoria>>($"{Sessao.Escopo.Caminho}/categorias/{c.Id}",
                new { nome = NovoNome.Trim(), expectedRevision = c.Revision }), null, "Categoria renomeada."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task ArquivarAsync()
    {
        if (Selecionada is not { } c) return;
        var arquivar = !c.Arquivada;
        if (arquivar && !Ui.Confirmar($"Arquivar \"{c.Nome}\"? Os lançamentos antigos continuam com ela.")) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<Categoria>>($"{Sessao.Escopo.Caminho}/categorias/{c.Id}",
                new { arquivada = arquivar, expectedRevision = c.Revision }), null, arquivar ? "Categoria arquivada." : "Categoria reativada."))
            await Ui.Executar(CarregarAsync);
    }
}
