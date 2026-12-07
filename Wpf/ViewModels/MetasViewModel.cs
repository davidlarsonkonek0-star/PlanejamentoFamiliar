using PlanejamentoFamiliar.Wpf.Commands;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Tela Metas e orçamentos: criar meta, guardar dinheiro e definir limite por categoria.</summary>
public class MetasViewModel : ViewModelBase, IPagina
{
    private static DateTime MesAtual => new(DateTime.Today.Year, DateTime.Today.Month, 1);

    private List<Meta> _metas = [];
    private List<Categoria> _categorias = [];
    private List<Orcamento> _orcamentos = [];
    private Meta? _metaSelecionada;
    private Categoria? _categoria;
    private string _subtitulo = "", _nomeMeta = "", _alvoMeta = "", _valorAporte = "", _limite = "";
    private DateTime? _dataMeta = DateTime.Today.AddMonths(6);

    public string TituloOrcamento { get; } = $"Orçamento de {MesAtual:MMMM 'de' yyyy}";
    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string NomeMeta { get => _nomeMeta; set => Definir(ref _nomeMeta, value); }
    public string AlvoMeta { get => _alvoMeta; set => Definir(ref _alvoMeta, value); }
    public DateTime? DataMeta { get => _dataMeta; set => Definir(ref _dataMeta, value); }
    public string ValorAporte { get => _valorAporte; set => Definir(ref _valorAporte, value); }
    public string Limite { get => _limite; set => Definir(ref _limite, value); }
    public List<Meta> Metas { get => _metas; set => Definir(ref _metas, value); }
    public Meta? MetaSelecionada { get => _metaSelecionada; set => Definir(ref _metaSelecionada, value); }
    public List<Categoria> Categorias { get => _categorias; set => Definir(ref _categorias, value); }
    public Categoria? Categoria { get => _categoria; set => Definir(ref _categoria, value); }
    public List<Orcamento> Orcamentos { get => _orcamentos; set => Definir(ref _orcamentos, value); }

    public AsyncRelayCommand CriarMetaCommand { get; }
    public AsyncRelayCommand AporteCommand { get; }
    public AsyncRelayCommand OrcamentoCommand { get; }

    private string Caminho => Sessao.Escopo.Caminho;

    public MetasViewModel()
    {
        CriarMetaCommand = new AsyncRelayCommand(CriarMetaAsync);
        AporteCommand = new AsyncRelayCommand(AporteAsync, () => MetaSelecionada is not null);
        OrcamentoCommand = new AsyncRelayCommand(OrcamentoAsync);
    }

    public async Task CarregarAsync()
    {
        Subtitulo = $"Planejamento · {Sessao.Escopo.Nome}";
        Metas = await Sessao.Api.ListarAsync<Meta>($"{Caminho}/metas");
        var categorias = await Sessao.Api.ListarAsync<Categoria>($"{Caminho}/categorias");
        Categorias = categorias.Where(c => c.Natureza == "DESPESA" && !c.Arquivada).ToList();
        Orcamentos = await Sessao.Api.ListarAsync<Orcamento>($"{Caminho}/orcamentos?mes={Dinheiro.Data(MesAtual)}");
    }

    private async Task CriarMetaAsync()
    {
        if (!Ui.Exigir(NomeMeta, "Nome da meta")) return;
        var alvo = Ui.CentavosDe(AlvoMeta, "Quanto quer juntar");
        if (alvo is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Meta>>($"{Caminho}/metas", new
            {
                nome = NomeMeta.Trim(),
                alvoCentavos = alvo,
                dataAlvo = DataMeta is null ? null : Dinheiro.Data(DataMeta),
                modalidade = "RESERVA_LOGICA"
            }), null, "Meta criada."))
        {
            NomeMeta = "";
            AlvoMeta = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task AporteAsync()
    {
        if (MetaSelecionada is not { } meta) return;
        var valor = Ui.CentavosDe(ValorAporte, "Guardar");
        if (valor is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<object>>($"{Caminho}/metas/{meta.Id}/aportes", new
            {
                valorCentavos = valor,
                data = Dinheiro.Data(DateTime.Today),
                origemId = (Guid?)null,
                destinoId = (Guid?)null
            }), null, "Valor guardado na meta."))
        {
            ValorAporte = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task OrcamentoAsync()
    {
        if (Categoria is null)
        {
            Ui.Mensagem("Escolha uma categoria de despesa. Você pode criar categorias na tela Lançamentos.");
            return;
        }
        var limite = Ui.CentavosDe(Limite, "Limite no mês");
        if (limite is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Orcamento>>($"{Caminho}/orcamentos", new
            {
                categoriaId = Categoria.Id,
                mes = Dinheiro.Data(MesAtual),
                limiteCentavos = limite,
                alertaPercentual = 80
            }), null, "Limite salvo."))
        {
            Limite = "";
            await Ui.Executar(CarregarAsync);
        }
    }
}
