using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Tela Transferências (RF-08): entre contas do escopo, com taxa opcional e prévia do débito total.</summary>
public class TransferenciasViewModel : ViewModelBase, IPagina
{
    private List<Conta> _contas = [];
    private Conta? _origem, _destino;
    private string _valor = "", _taxa = "", _previa = "", _subtitulo = "";
    private PreviaTransferencia? _ultimaPrevia;
    private DateTime? _data = DateTime.Today;

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public Conta? Origem { get => _origem; set { if (Definir(ref _origem, value)) LimparPrevia(); } }
    public Conta? Destino { get => _destino; set { if (Definir(ref _destino, value)) LimparPrevia(); } }
    public string Valor { get => _valor; set { if (Definir(ref _valor, value)) LimparPrevia(); } }
    public string Taxa { get => _taxa; set { if (Definir(ref _taxa, value)) LimparPrevia(); } }
    public DateTime? Data { get => _data; set => Definir(ref _data, value); }
    public string Previa { get => _previa; set => Definir(ref _previa, value); }

    public AsyncRelayCommand PreviaCommand { get; }
    public AsyncRelayCommand TransferirCommand { get; }

    public TransferenciasViewModel()
    {
        PreviaCommand = new AsyncRelayCommand(PreviaAsync, () => Origem is not null && Destino is not null);
        // Só transfere depois de ver a prévia do débito total.
        TransferirCommand = new AsyncRelayCommand(TransferirAsync, () => _ultimaPrevia is not null);
    }

    public async Task CarregarAsync()
    {
        Subtitulo = $"Mover dinheiro entre contas · {Sessao.Escopo.Nome}";
        Contas = (await Sessao.Api.ListarAsync<Conta>($"{Sessao.Escopo.Caminho}/contas")).Where(c => !c.Arquivada).ToList();
        Origem = Contas.FirstOrDefault(c => c.Id == Origem?.Id) ?? Contas.FirstOrDefault();
        Destino = Contas.FirstOrDefault(c => c.Id == Destino?.Id) ?? Contas.Skip(1).FirstOrDefault();
    }

    private void LimparPrevia()
    {
        _ultimaPrevia = null;
        Previa = "";
    }

    private object? Corpo()
    {
        if (Origem is null || Destino is null) return null;
        if (Origem.Id == Destino.Id) { Ui.Mensagem("Escolha contas diferentes."); return null; }
        if (Ui.CentavosDe(Valor, "Valor") is not { } valor) return null;
        var taxa = string.IsNullOrWhiteSpace(Taxa) ? null : Dinheiro.ParaCentavos(Taxa);
        return new { origemId = Origem.Id, destinoId = Destino.Id, valorCentavos = valor, taxaCentavos = taxa };
    }

    private async Task PreviaAsync()
    {
        if (Corpo() is not { } corpo) return;
        PreviaTransferencia? previa = null;
        if (!await Ui.Executar(async () => previa = await Sessao.Api.PostAsync<PreviaTransferencia>($"{Sessao.Escopo.Caminho}/transferencias/previas", corpo)))
            return;
        Previa = $"Sai {Dinheiro.Formatar(previa!.DebitoCentavos)} de {Origem!.Nome} " +
                 $"({Dinheiro.Formatar(previa.ValorCentavos)} + taxa de {Dinheiro.Formatar(previa.TaxaCentavos)}) " +
                 $"e entra {Dinheiro.Formatar(previa.ValorCentavos)} em {Destino!.Nome}.";
        _ultimaPrevia = previa;
    }

    private async Task TransferirAsync()
    {
        if (_ultimaPrevia is not { } p || Origem is null || Destino is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Sessao.Escopo.Caminho}/transferencias", new
            {
                origemId = Origem.Id, destinoId = Destino.Id, valorCentavos = p.ValorCentavos, taxaCentavos = p.TaxaCentavos,
                data = Dinheiro.Data(Data), expectedRevision = p.OrigemRevision, destinoRevision = p.DestinoRevision
            }), null, "Transferência feita."))
        {
            Valor = Taxa = "";
            await Ui.Executar(CarregarAsync);
        }
    }
}
