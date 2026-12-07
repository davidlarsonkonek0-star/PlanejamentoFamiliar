using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Planejamento (RF-15, RF-18): projeção de 30/60/90 dias com saldo seguro
/// e, na Casa, contas que se repetem todo mês (recorrências).
/// </summary>
public class PlanejamentoViewModel : ViewModelBase, IPagina
{
    private Projecao? _projecao;
    private List<Recorrencia> _recorrencias = [];
    private Recorrencia? _recorrencia;
    private Compromisso? _ocorrencia;
    private string _subtitulo = "", _nome = "", _valor = "", _quantidade = "12", _motivo = "", _novoValor = "";
    private DateTime? _primeiro = DateTime.Today.AddDays(5);
    private bool _ehFamilia;

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string SaldoAtual => _projecao is null ? "—" : Dinheiro.Formatar(_projecao.SaldoAtualCentavos);
    public List<ProjecaoDia> Horizontes => _projecao?.Horizontes ?? [];
    public bool EhFamilia { get => _ehFamilia; set { if (Definir(ref _ehFamilia, value)) Avisar(nameof(SemFamilia)); } }
    public bool SemFamilia => !EhFamilia;
    public List<Recorrencia> Recorrencias { get => _recorrencias; set => Definir(ref _recorrencias, value); }
    public List<Compromisso> Ocorrencias => Recorrencia?.Ocorrencias ?? [];
    public Recorrencia? Recorrencia { get => _recorrencia; set { if (Definir(ref _recorrencia, value)) Avisar(nameof(Ocorrencias)); } }
    public Compromisso? Ocorrencia { get => _ocorrencia; set { if (Definir(ref _ocorrencia, value)) NovoValor = value?.Valor.Replace("R$", "").Trim() ?? ""; } }
    public string Nome { get => _nome; set => Definir(ref _nome, value); }
    public string Valor { get => _valor; set => Definir(ref _valor, value); }
    public string Quantidade { get => _quantidade; set => Definir(ref _quantidade, value); }
    public DateTime? Primeiro { get => _primeiro; set => Definir(ref _primeiro, value); }
    public string Motivo { get => _motivo; set => Definir(ref _motivo, value); }
    public string NovoValor { get => _novoValor; set => Definir(ref _novoValor, value); }

    public AsyncRelayCommand CriarCommand { get; }
    public AsyncRelayCommand CancelarCommand { get; }
    public AsyncRelayCommand EditarOcorrenciaCommand { get; }

    private string Caminho => $"familias/{Sessao.Escopo.FamiliaId}/recorrencias";

    public PlanejamentoViewModel()
    {
        CriarCommand = new AsyncRelayCommand(CriarAsync);
        CancelarCommand = new AsyncRelayCommand(CancelarAsync, () => Recorrencia is { Cancelada: false });
        EditarOcorrenciaCommand = new AsyncRelayCommand(EditarOcorrenciaAsync, () => Ocorrencia?.EmAberto == true);
    }

    public async Task CarregarAsync()
    {
        EhFamilia = Sessao.Escopo.EhFamilia;
        Subtitulo = $"Para onde o saldo vai · {Sessao.Escopo.Nome}";
        _projecao = await Sessao.Api.GetAsync<Projecao>($"{Sessao.Escopo.Caminho}/projecao");
        Avisar(nameof(SaldoAtual)); Avisar(nameof(Horizontes));
        var selecionada = Recorrencia?.Id;
        Recorrencias = EhFamilia ? await Sessao.Api.ListarAsync<Recorrencia>(Caminho) : [];
        Recorrencia = Recorrencias.FirstOrDefault(r => r.Id == selecionada) ?? Recorrencias.FirstOrDefault();
    }

    private async Task CriarAsync()
    {
        if (!Ui.Exigir(Nome, "Nome") || Ui.CentavosDe(Valor, "Valor") is not { } valor) return;
        if (!int.TryParse(Quantidade, out var qtd) || qtd is < 1 or > 60) { Ui.Mensagem("Quantidade de meses vai de 1 a 60."); return; }
        if (await Ui.Executar(() => Sessao.Api.PostAsync(Caminho, new
            {
                nome = Nome.Trim(), valorCentavos = valor, primeiroVencimento = Dinheiro.Data(Primeiro), quantidade = qtd
            }), null, "Recorrência criada."))
        {
            Nome = Valor = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task CancelarAsync()
    {
        if (Recorrencia is not { } r || !Ui.Exigir(Motivo, "Motivo do cancelamento")) return;
        if (!Ui.Confirmar($"Cancelar as ocorrências futuras de \"{r.Nome}\"?")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Caminho}/{r.Id}/cancelamentos", new
            {
                motivo = Motivo.Trim(), expectedRevision = r.Revision,
                ocorrenciaRevisions = r.Ocorrencias.ToDictionary(o => o.Id, o => o.Revision)
            }), null, "Recorrência cancelada."))
        {
            Motivo = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task EditarOcorrenciaAsync()
    {
        if (Recorrencia is not { } r || Ocorrencia is not { } o || Ui.CentavosDe(NovoValor, "Novo valor") is not { } valor) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<System.Text.Json.JsonElement>($"{Caminho}/{r.Id}/ocorrencias/{o.Id}", new
            {
                valorCentavos = valor, expectedRevision = r.Revision,
                ocorrenciaRevisions = r.Ocorrencias.ToDictionary(x => x.Id, x => x.Revision)
            }), null, "Ocorrência atualizada."))
            await Ui.Executar(CarregarAsync);
    }
}
