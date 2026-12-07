using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Reembolso com o nome de quem deve receber.</summary>
public sealed record ReembolsoTela(Reembolso Dados, string Beneficiario)
{
    public string Principal => Dinheiro.Formatar(Dados.PrincipalCentavos);
    public string Quitado => Dinheiro.Formatar(Dados.QuitadoCentavos);
    public string Devido => Dinheiro.Formatar(Dados.DevidoCentavos);
    public bool EmAberto => Dinheiro.Centavos(Dados.DevidoCentavos) > 0;
}

/// <summary>
/// Tela Gastos da Casa (RF-09, RF-10, RF-28): gasto doméstico pago com conta pessoal, como contribuição
/// ou para reembolso, dividido entre parte pessoal e da Casa; e quitação dos reembolsos pelos administradores.
/// </summary>
public class GastosCasaViewModel : ViewModelBase, IPagina
{
    private List<Conta> _contasPessoais = [], _contasCasa = [];
    private List<Compromisso> _compromissos = [];
    private List<ReembolsoTela> _reembolsos = [];
    private Conta? _contaPessoal, _contaCasa;
    private Compromisso? _compromisso;
    private ReembolsoTela? _reembolso;
    private Opcao _classificacao = Classificacoes[1];
    private Opcao _divisao = Divisoes[0];
    private string _descricao = "", _valor = "", _parte = "", _valorQuitacao = "";
    private bool _ehFamilia;

    public static IReadOnlyList<Opcao> Classificacoes { get; } =
        [new("Contribuição (não volta)", "CONTRIBUICAO"), new("Quero ser reembolsado", "REEMBOLSAVEL")];
    public static IReadOnlyList<Opcao> Divisoes { get; } =
        [new("Tudo é da Casa", "TUDO"), new("Parte pessoal em R$", "VALOR"), new("% que é da Casa", "PERCENTUAL")];

    public bool EhFamilia { get => _ehFamilia; set { if (Definir(ref _ehFamilia, value)) Avisar(nameof(SemFamilia)); } }
    public bool SemFamilia => !EhFamilia;
    public bool EhAdmin => Sessao.Escopo.EhAdmin;
    public List<Conta> ContasPessoais { get => _contasPessoais; set => Definir(ref _contasPessoais, value); }
    public List<Conta> ContasCasa { get => _contasCasa; set => Definir(ref _contasCasa, value); }
    public List<Compromisso> Compromissos { get => _compromissos; set => Definir(ref _compromissos, value); }
    public List<ReembolsoTela> Reembolsos { get => _reembolsos; set => Definir(ref _reembolsos, value); }
    public Conta? ContaPessoal { get => _contaPessoal; set => Definir(ref _contaPessoal, value); }
    public Conta? ContaCasa { get => _contaCasa; set => Definir(ref _contaCasa, value); }
    public Compromisso? Compromisso { get => _compromisso; set { if (Definir(ref _compromisso, value) && value is not null) Descricao = value.Nome; } }
    public Opcao Classificacao { get => _classificacao; set => Definir(ref _classificacao, value); }
    public Opcao Divisao { get => _divisao; set { if (Definir(ref _divisao, value)) Avisar(nameof(TemDivisao)); } }
    public bool TemDivisao => Divisao.Codigo != "TUDO";
    public string Descricao { get => _descricao; set => Definir(ref _descricao, value); }
    public string Valor { get => _valor; set => Definir(ref _valor, value); }
    public string Parte { get => _parte; set => Definir(ref _parte, value); }
    public string ValorQuitacao { get => _valorQuitacao; set => Definir(ref _valorQuitacao, value); }
    public string TotalDevido => Dinheiro.Formatar(Reembolsos.Sum(r => Dinheiro.Centavos(r.Dados.DevidoCentavos)));

    public ReembolsoTela? Reembolso
    {
        get => _reembolso;
        set { if (Definir(ref _reembolso, value)) ValorQuitacao = value?.Devido.Replace("R$", "").Trim() ?? ""; }
    }

    public AsyncRelayCommand PagarCommand { get; }
    public AsyncRelayCommand QuitarCommand { get; }

    private string Caminho => $"familias/{Sessao.Escopo.FamiliaId}";

    public GastosCasaViewModel()
    {
        PagarCommand = new AsyncRelayCommand(PagarAsync, () => ContaPessoal is not null);
        QuitarCommand = new AsyncRelayCommand(QuitarAsync, () => Reembolso?.EmAberto == true && ContaCasa is not null && EhAdmin);
    }

    public async Task CarregarAsync()
    {
        EhFamilia = Sessao.Escopo.EhFamilia;
        Avisar(nameof(EhAdmin));
        if (!EhFamilia) return;
        ContasPessoais = (await Sessao.Api.ListarAsync<Conta>("me/contas")).Where(c => !c.Arquivada).ToList();
        ContaPessoal ??= ContasPessoais.FirstOrDefault();
        ContasCasa = (await Sessao.Api.ListarAsync<Conta>($"{Caminho}/contas")).Where(c => !c.Arquivada).ToList();
        ContaCasa ??= ContasCasa.FirstOrDefault();
        Compromissos = (await Sessao.Api.ListarAsync<Compromisso>($"{Caminho}/compromissos")).Where(c => c.EmAberto).ToList();
        var nomes = (await Sessao.Api.ListarAsync<Integrante>($"{Caminho}/integrantes/rotulos")).ToDictionary(i => i.IdentidadeId, i => i.Nome);
        Reembolsos = (await Sessao.Api.ListarAsync<Reembolso>($"{Caminho}/reembolsos"))
            .Select(r => new ReembolsoTela(r, nomes.GetValueOrDefault(r.BeneficiarioId, "—"))).ToList();
        Avisar(nameof(TotalDevido));
    }

    private async Task PagarAsync()
    {
        if (ContaPessoal is not { } conta || Ui.CentavosDe(Valor, "Valor pago") is not { } valor) return;
        if (Compromisso is null && !Ui.Exigir(Descricao, "Descrição")) return;
        string? partePessoal = null;
        decimal? percentual = null;
        if (Divisao.Codigo == "VALOR" && Ui.CentavosDe(Parte, "Parte pessoal") is not { } p) return;
        if (Divisao.Codigo == "VALOR") partePessoal = Dinheiro.ParaCentavos(Parte);
        if (Divisao.Codigo == "PERCENTUAL")
        {
            if (!decimal.TryParse(Parte.Replace("%", "").Trim(), out var pct)) { Ui.Mensagem("Informe o percentual da Casa (ex.: 60)."); return; }
            percentual = pct;
        }
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Caminho}/pagamentos", new
            {
                contaId = conta.Id, compromissoId = Compromisso?.Id, descricao = Descricao.Trim(), classificacao = Classificacao.Codigo,
                valorCentavos = valor, data = Dinheiro.Data(DateTime.Today), contaRevision = conta.Revision,
                expectedRevision = Compromisso?.Revision, partePessoalCentavos = partePessoal, percentualCasa = percentual
            }), null, Classificacao.Codigo == "REEMBOLSAVEL" ? "Gasto registrado. O reembolso ficou pendente." : "Contribuição registrada."))
        {
            Valor = Parte = Descricao = "";
            Compromisso = null;
            ContaPessoal = null;
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task QuitarAsync()
    {
        if (Reembolso is not { } r || ContaCasa is not { } caixa || Ui.CentavosDe(ValorQuitacao, "Valor") is not { } valor) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"{Caminho}/reembolsos/{r.Dados.Id}/quitacoes", new
            {
                contaId = caixa.Id, valorCentavos = valor, data = Dinheiro.Data(DateTime.Today),
                expectedRevision = r.Dados.Revision, contaRevision = caixa.Revision
            }), null, "Reembolso pago."))
        {
            ContaCasa = null;
            await Ui.Executar(CarregarAsync);
        }
    }
}
