using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Tela Histórico (RF-27): eventos de mudança, exclusão, permissão, estorno e correção do escopo atual.</summary>
public class HistoricoAuditoriaViewModel : ViewModelBase, IPagina
{
    private const int Lote = 50;
    private List<EventoAuditoria> _todos = [];
    private List<EventoAuditoria> _lista = [];
    private EventoAuditoria? _selecionado;
    private string _subtitulo = "", _filtro = "";
    private bool _temMais;

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public List<EventoAuditoria> Lista { get => _lista; set => Definir(ref _lista, value); }
    public EventoAuditoria? Selecionado { get => _selecionado; set { if (Definir(ref _selecionado, value)) Avisar(nameof(Detalhes)); } }
    public string Detalhes => Selecionado?.DetalhesJson ?? "Selecione um evento para ver os detalhes.";
    public string Total => _todos.Count.ToString();
    public bool TemMais { get => _temMais; set => Definir(ref _temMais, value); }

    public string Filtro
    {
        get => _filtro;
        set { if (Definir(ref _filtro, value)) Filtrar(); }
    }

    public AsyncRelayCommand CarregarMaisCommand { get; }

    public HistoricoAuditoriaViewModel() => CarregarMaisCommand = new AsyncRelayCommand(() => Ui.Executar(BuscarAsync), () => TemMais);

    public async Task CarregarAsync()
    {
        Subtitulo = Sessao.Escopo.EhFamilia ? $"O que mudou na Casa · {Sessao.Escopo.Nome}" : "O que mudou nas suas contas pessoais";
        _todos = [];
        await BuscarAsync();
    }

    private async Task BuscarAsync()
    {
        var familia = Sessao.Escopo.FamiliaId is { } id ? $"&familiaId={id}" : "";
        var lote = await Sessao.Api.ListarAsync<EventoAuditoria>($"auditoria?offset={_todos.Count}&limit={Lote}{familia}");
        _todos.AddRange(lote);
        TemMais = lote.Count == Lote;
        Avisar(nameof(Total));
        Filtrar();
    }

    private void Filtrar() => Lista = string.IsNullOrWhiteSpace(Filtro)
        ? [.. _todos]
        : _todos.Where(e => e.Acao.Contains(Filtro.Trim(), StringComparison.OrdinalIgnoreCase)
                         || e.DetalhesJson.Contains(Filtro.Trim(), StringComparison.OrdinalIgnoreCase)).ToList();
}
