using System.Windows;
using PlanejamentoFamiliar.Wpf.Commands;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Opção de ComboBox: texto mostrado na tela + código que vai para a API.</summary>
public record Opcao(string Texto, string Codigo)
{
    public override string ToString() => Texto;
}

/// <summary>Tela Lançamentos: lançar receita/despesa, buscar, excluir e criar categoria.</summary>
public class LancamentosViewModel : ViewModelBase, IPagina
{
    private List<Conta> _contas = [];
    private List<Categoria> _todasCategorias = [];
    private List<Categoria> _categorias = [];
    private List<Lancamento> _lista = [];
    private Opcao _natureza;
    private Conta? _conta;
    private Categoria? _categoria;
    private Lancamento? _selecionado;
    private string _subtitulo = "", _valor = "", _observacao = "", _busca = "";
    private DateTime? _data = DateTime.Today;
    private bool _efetivado = true;

    public IReadOnlyList<Opcao> Naturezas { get; } = [new("Despesa", "DESPESA"), new("Receita", "RECEITA")];

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public List<Categoria> Categorias { get => _categorias; set => Definir(ref _categorias, value); }
    public List<Lancamento> Lista { get => _lista; set => Definir(ref _lista, value); }
    public Conta? Conta { get => _conta; set => Definir(ref _conta, value); }
    public Categoria? Categoria { get => _categoria; set => Definir(ref _categoria, value); }
    public Lancamento? Selecionado
    {
        get => _selecionado;
        set
        {
            if (!Definir(ref _selecionado, value)) return;
            Avisar(nameof(TemSelecionado));
            NovoValor = value is null ? "" : Dinheiro.Formatar(value.ValorCentavos).Replace("R$", "").Trim();
            NovaObservacao = value?.Observacao ?? "";
            _ = Ui.Executar(CarregarComentariosAsync);
        }
    }

    // ---------- Detalhe do selecionado: correção (RF-07) e comentários (RF-22) ----------
    private string _novoValor = "", _novaObservacao = "", _comentario = "";
    private List<Comentario> _comentarios = [];
    public bool TemSelecionado => Selecionado is not null;
    public string NovoValor { get => _novoValor; set => Definir(ref _novoValor, value); }
    public string NovaObservacao { get => _novaObservacao; set => Definir(ref _novaObservacao, value); }
    public string Comentario { get => _comentario; set => Definir(ref _comentario, value); }
    public List<Comentario> Comentarios { get => _comentarios; set => Definir(ref _comentarios, value); }
    public string Valor { get => _valor; set => Definir(ref _valor, value); }
    public string Observacao { get => _observacao; set => Definir(ref _observacao, value); }
    public string Busca { get => _busca; set => Definir(ref _busca, value); }
    public DateTime? Data { get => _data; set => Definir(ref _data, value); }
    public bool Efetivado { get => _efetivado; set => Definir(ref _efetivado, value); }

    /// <summary>Ao trocar Despesa/Receita, a lista de categorias acompanha.</summary>
    public Opcao Natureza
    {
        get => _natureza;
        set { if (Definir(ref _natureza, value)) AtualizarCategorias(); }
    }

    public AsyncRelayCommand CriarCommand { get; }
    public AsyncRelayCommand BuscarCommand { get; }
    public AsyncRelayCommand ExcluirCommand { get; }
    public AsyncRelayCommand NovaCategoriaCommand { get; }
    public AsyncRelayCommand CorrigirCommand { get; }
    public AsyncRelayCommand ComentarCommand { get; }

    private string Caminho => Sessao.Escopo.Caminho;

    public LancamentosViewModel()
    {
        _natureza = Naturezas[0];
        CriarCommand = new AsyncRelayCommand(CriarAsync);
        BuscarCommand = new AsyncRelayCommand(() => Ui.Executar(CarregarListaAsync));
        ExcluirCommand = new AsyncRelayCommand(ExcluirAsync, () => Selecionado is not null);
        NovaCategoriaCommand = new AsyncRelayCommand(NovaCategoriaAsync);
        CorrigirCommand = new AsyncRelayCommand(CorrigirAsync, () => Selecionado is not null);
        ComentarCommand = new AsyncRelayCommand(ComentarAsync, () => Selecionado is not null);
    }

    public async Task CarregarAsync()
    {
        Subtitulo = $"Receitas e despesas · {Sessao.Escopo.Nome}";
        Contas = (await Sessao.Api.ListarAsync<Conta>($"{Caminho}/contas")).Where(c => !c.Arquivada).ToList();
        _todasCategorias = (await Sessao.Api.ListarAsync<Categoria>($"{Caminho}/categorias")).Where(c => !c.Arquivada).ToList();
        Conta = Contas.FirstOrDefault(c => c.Id == Conta?.Id) ?? Contas.FirstOrDefault();
        AtualizarCategorias();
        await CarregarListaAsync();
    }

    private async Task CarregarListaAsync()
    {
        var busca = string.IsNullOrWhiteSpace(Busca) ? "" : "&busca=" + Uri.EscapeDataString(Busca.Trim());
        var lista = await Sessao.Api.ListarAsync<Lancamento>($"{Caminho}/lancamentos?limit=100{busca}");
        var contas = Contas.ToDictionary(c => c.Id, c => c.Nome);
        var categorias = _todasCategorias.ToDictionary(c => c.Id, c => c.Nome);
        foreach (var l in lista)
        {
            l.ContaNome = contas.GetValueOrDefault(l.ContaId, "");
            l.CategoriaNome = l.CategoriaId is { } id ? categorias.GetValueOrDefault(id, "") : "";
        }
        Lista = lista.OrderByDescending(l => l.Competencia).ToList();
    }

    private void AtualizarCategorias()
    {
        Categorias = _todasCategorias.Where(c => c.Natureza == Natureza.Codigo).ToList();
        Categoria = null;
    }

    private async Task CriarAsync()
    {
        if (Conta is null) { Ui.Mensagem("Crie ou escolha uma conta primeiro."); return; }
        var valor = Ui.CentavosDe(Valor, "Valor");
        if (valor is null) return;
        var data = Dinheiro.Data(Data);
        var corpo = new
        {
            contaId = Conta.Id,
            natureza = Natureza.Codigo,
            valorCentavos = valor,
            competencia = data,
            efetivacao = Efetivado ? data : null,
            categoriaId = Categoria?.Id,
            observacao = string.IsNullOrWhiteSpace(Observacao) ? null : Observacao.Trim()
        };
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Lancamento>>($"{Caminho}/lancamentos", corpo), null, "Lançamento registrado."))
        {
            Valor = "";
            Observacao = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task ExcluirAsync()
    {
        if (Selecionado is not { } l) return;
        if (!Ui.Confirmar($"Excluir o lançamento de {l.Valor} ({l.Data})? Ele vai para a lixeira.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Lancamento>>($"{Caminho}/lancamentos/{l.Id}/exclusoes",
                new { motivo = "Excluído pelo app desktop", expectedRevision = l.Revision }), null, "Lançamento excluído."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task NovaCategoriaAsync()
    {
        var tipo = Natureza.Codigo == "RECEITA" ? "receita" : "despesa";
        var nome = Pergunta.Mostrar(Application.Current.MainWindow, "Nova categoria", $"Nome da categoria de {tipo}");
        if (string.IsNullOrWhiteSpace(nome)) return;
        Envelope<Categoria>? criada = null;
        if (await Ui.Executar(async () => criada = await Sessao.Api.PostAsync<Envelope<Categoria>>($"{Caminho}/categorias",
                new { nome, natureza = Natureza.Codigo }), null, "Categoria criada."))
        {
            _todasCategorias.Add(criada!.Recurso);
            AtualizarCategorias();
            Categoria = Categorias.FirstOrDefault(c => c.Id == criada.Recurso.Id);
        }
    }

    private async Task CarregarComentariosAsync()
    {
        Comentarios = Selecionado is { } l ? await Sessao.Api.ListarAsync<Comentario>($"lancamentos/{l.Id}/comentarios") : [];
        foreach (var c in Comentarios) c.Autor = c.AutorId == Sessao.Usuario?.Id ? "Você" : c.AutorId.ToString()[..8];
    }

    private async Task CorrigirAsync()
    {
        if (Selecionado is not { } l || Ui.CentavosDe(NovoValor, "Valor") is not { } valor) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<Lancamento>>($"{Caminho}/lancamentos/{l.Id}", new
            {
                valorCentavos = valor, observacao = string.IsNullOrWhiteSpace(NovaObservacao) ? null : NovaObservacao.Trim(),
                expectedRevision = l.Revision
            }), null, "Lançamento corrigido. A versão anterior fica no Histórico."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task ComentarAsync()
    {
        if (Selecionado is not { } l || !Ui.Exigir(Comentario, "Comentário")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"lancamentos/{l.Id}/comentarios", new { texto = Comentario.Trim() })))
        {
            Comentario = "";
            await Ui.Executar(CarregarComentariosAsync);
        }
    }
}
