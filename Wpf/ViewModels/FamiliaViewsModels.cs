using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Família (RF-01, RF-02): resumo da Casa, integrantes e papéis, descoberta por apelido,
/// código de entrada, saída e sucessão do responsável.
/// </summary>
public class FamiliaViewModel : ViewModelBase, IPagina
{
    private List<Integrante> _integrantes = [];
    private Integrante? _selecionado;
    private Caixa? _caixa;
    private string _nomeFamilia = "", _papel = "", _apelido = "", _codigo = "", _senhaSucessao = "";
    private bool _descobertaAtiva, _ehFamilia;
    private long _revisaoDescoberta;
    private Opcao _novoPapel = Papeis[1];

    public static IReadOnlyList<Opcao> Papeis { get; } = [new("Administrador", "ADMINISTRADOR"), new("Integrante", "INTEGRANTE")];

    public bool EhFamilia { get => _ehFamilia; set { if (Definir(ref _ehFamilia, value)) Avisar(nameof(SemFamilia)); } }
    public bool SemFamilia => !EhFamilia;
    public string NomeFamilia { get => _nomeFamilia; set => Definir(ref _nomeFamilia, value); }
    public string Papel { get => _papel; set => Definir(ref _papel, value); }
    public string MembrosAtivos => Integrantes.Count(i => i.Ativo).ToString();
    public string SaldoCaixa => _caixa is null ? "—" : Dinheiro.Formatar(_caixa.SaldoCentavos);
    public string CompromissosAbertos => _caixa is null ? "—" : Dinheiro.Formatar(_caixa.CompromissosAbertosCentavos);
    public string ReembolsosDevidos => _caixa is null ? "—" : Dinheiro.Formatar(_caixa.ReembolsosDevidosCentavos);
    public List<Integrante> Integrantes { get => _integrantes; set { Definir(ref _integrantes, value); Avisar(nameof(MembrosAtivos)); } }
    public Integrante? Selecionado { get => _selecionado; set => Definir(ref _selecionado, value); }
    public Opcao NovoPapel { get => _novoPapel; set => Definir(ref _novoPapel, value); }
    public string Apelido { get => _apelido; set => Definir(ref _apelido, value); }
    public bool DescobertaAtiva { get => _descobertaAtiva; set => Definir(ref _descobertaAtiva, value); }
    public string Codigo { get => _codigo; set => Definir(ref _codigo, value); }
    public string SenhaSucessao { get => _senhaSucessao; set => Definir(ref _senhaSucessao, value); }
    public bool EhResponsavel => Sessao.Escopo.Papel == "RESPONSAVEL";
    public bool EhAdmin => Sessao.Escopo.EhAdmin;

    public AsyncRelayCommand AlterarPapelCommand { get; }
    public AsyncRelayCommand SalvarDescobertaCommand { get; }
    public AsyncRelayCommand GerarCodigoCommand { get; }
    public AsyncRelayCommand SucessaoCommand { get; }
    public AsyncRelayCommand SairCommand { get; }

    private string Caminho => $"familias/{Sessao.Escopo.FamiliaId}";

    public FamiliaViewModel()
    {
        AlterarPapelCommand = new AsyncRelayCommand(AlterarPapelAsync, () => Selecionado is not null && EhResponsavel);
        SalvarDescobertaCommand = new AsyncRelayCommand(SalvarDescobertaAsync, () => EhAdmin);
        GerarCodigoCommand = new AsyncRelayCommand(GerarCodigoAsync, () => EhAdmin);
        SucessaoCommand = new AsyncRelayCommand(SucessaoAsync, () => Selecionado is not null && EhResponsavel);
        SairCommand = new AsyncRelayCommand(SairAsync);
    }

    public async Task CarregarAsync()
    {
        EhFamilia = Sessao.Escopo.EhFamilia;
        if (!EhFamilia) return;
        NomeFamilia = Sessao.Escopo.Nome;
        Papel = "Seu papel: " + Textos.Papel(Sessao.Escopo.Papel ?? "");
        Integrantes = await Sessao.Api.ListarAsync<Integrante>($"{Caminho}/integrantes/rotulos");
        _caixa = await Sessao.Api.GetAsync<Caixa>($"{Caminho}/caixa");
        Avisar(nameof(SaldoCaixa)); Avisar(nameof(CompromissosAbertos)); Avisar(nameof(ReembolsosDevidos));
        if (EhAdmin)
        {
            var descoberta = await Sessao.Api.GetAsync<ConfiguracaoDescoberta>($"{Caminho}/descoberta");
            DescobertaAtiva = descoberta.Ativa;
            Apelido = descoberta.Apelido ?? "";
            _revisaoDescoberta = descoberta.Revision;
        }
    }

    private async Task AlterarPapelAsync()
    {
        if (Selecionado is not { } alvo) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<Integrante>>($"{Caminho}/integrantes/{alvo.IdentidadeId}",
                new { papel = NovoPapel.Codigo }), null, "Papel alterado."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task SalvarDescobertaAsync()
    {
        if (DescobertaAtiva && !Ui.Exigir(Apelido, "Apelido público")) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<Envelope<ConfiguracaoDescoberta>>($"{Caminho}/descoberta",
                new { ativa = DescobertaAtiva, apelido = string.IsNullOrWhiteSpace(Apelido) ? null : Apelido.Trim(), expectedRevision = _revisaoDescoberta }),
                null, "Descoberta salva."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task GerarCodigoAsync()
    {
        var codigo = Guid.NewGuid();
        CodigoEntrada? info = null;
        if (await Ui.Executar(async () => info = (await Sessao.Api.PostAsync<Envelope<CodigoEntrada>>($"{Caminho}/codigos-entrada", new { codigo })).Recurso))
            Codigo = $"{Sessao.Escopo.FamiliaId}:{info?.Codigo ?? codigo}  (vale até {info?.ExpiraEm.LocalDateTime:dd/MM HH:mm})";
    }

    private async Task SucessaoAsync()
    {
        if (Selecionado is not { } alvo || !Ui.Exigir(SenhaSucessao, "Sua senha")) return;
        if (!Ui.Confirmar($"Propor {alvo.Nome} como novo responsável? Ele precisa confirmar com a senha dele.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Caminho}/sucessao", new { sucessorId = alvo.IdentidadeId, senha = SenhaSucessao }),
                null, "Sucessão proposta."))
            SenhaSucessao = "";
    }

    private async Task SairAsync()
    {
        if (!Ui.Confirmar($"Sair da família \"{Sessao.Escopo.Nome}\"? Você perde o acesso à Casa.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Caminho}/saida", null), null, "Você saiu da família."))
            Ui.RecarregarEscopos();
    }
}
