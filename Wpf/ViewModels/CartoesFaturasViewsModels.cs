using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Cartões e faturas (RF-11, RF-12, RF-13): cartões com limite e ciclo, compras parceladas,
/// faturas com itens, pagamento parcial/total, encargos, fechamento e cancelamento do restante.
/// </summary>
public class CartoesFaturasViewModel : ViewModelBase, IPagina
{
    private List<Cartao> _cartoes = [];
    private List<Fatura> _faturas = [];
    private List<Conta> _contas = [];
    private Cartao? _cartao;
    private Fatura? _fatura;
    private ItemFatura? _item;
    private Conta? _contaPagamento;
    private string _nome = "", _limite = "", _diaFechamento = "5", _diaVencimento = "15";
    private string _descricaoCompra = "", _valorCompra = "", _parcelas = "1", _valorPagamento = "", _descricaoEncargo = "", _valorEncargo = "";
    private string _motivoCancelamento = "", _valorEstorno = "", _motivoEstorno = "", _novoValorParcela = "", _aPartirDaParcela = "";
    private DateTime? _dataCompra = DateTime.Today;

    public List<Cartao> Cartoes { get => _cartoes; set { Definir(ref _cartoes, value); AvisarResumo(); } }
    public List<Fatura> Faturas { get => _faturas; set => Definir(ref _faturas, value); }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public Conta? ContaPagamento { get => _contaPagamento; set => Definir(ref _contaPagamento, value); }
    public ItemFatura? Item
    {
        get => _item;
        set
        {
            if (!Definir(ref _item, value)) return;
            ValorEstorno = value is null || value.EmAbertoCentavos <= 0 ? "" : SemMoeda(value.EmAbertoCentavos);
            NovoValorParcela = value is null ? "" : SemMoeda(Dinheiro.Centavos(value.PrincipalCentavos));
            APartirDaParcela = value is null ? "" : (value.Numero + (Fatura?.Situacao == "ABERTA" ? 0 : 1)).ToString();
        }
    }

    private static string SemMoeda(long centavos) => Dinheiro.Formatar(centavos).Replace("R$", "").Trim();
    public List<ItemFatura> Itens => Fatura?.Itens ?? [];

    public Cartao? Cartao
    {
        get => _cartao;
        set { if (Definir(ref _cartao, value)) _ = Ui.Executar(CarregarFaturasAsync); }
    }

    public Fatura? Fatura
    {
        get => _fatura;
        set
        {
            if (!Definir(ref _fatura, value)) return;
            Avisar(nameof(Itens));
            ValorPagamento = value is null ? "" : value.EmAberto.Replace("R$", "").Trim();
        }
    }

    public string TotalCartoes => Cartoes.Count.ToString();
    public string LimiteTotal => Dinheiro.Formatar(Cartoes.Sum(c => Dinheiro.Centavos(c.LimiteCentavos)));
    public string LimiteDisponivel => Dinheiro.Formatar(Cartoes.Sum(c => Dinheiro.Centavos(c.LimiteDisponivelCentavos)));

    public string Nome { get => _nome; set => Definir(ref _nome, value); }
    public string Limite { get => _limite; set => Definir(ref _limite, value); }
    public string DiaFechamento { get => _diaFechamento; set => Definir(ref _diaFechamento, value); }
    public string DiaVencimento { get => _diaVencimento; set => Definir(ref _diaVencimento, value); }
    public string DescricaoCompra { get => _descricaoCompra; set => Definir(ref _descricaoCompra, value); }
    public string ValorCompra { get => _valorCompra; set => Definir(ref _valorCompra, value); }
    public string Parcelas { get => _parcelas; set => Definir(ref _parcelas, value); }
    public DateTime? DataCompra { get => _dataCompra; set => Definir(ref _dataCompra, value); }
    public string ValorPagamento { get => _valorPagamento; set => Definir(ref _valorPagamento, value); }
    public string DescricaoEncargo { get => _descricaoEncargo; set => Definir(ref _descricaoEncargo, value); }
    public string ValorEncargo { get => _valorEncargo; set => Definir(ref _valorEncargo, value); }
    public string MotivoCancelamento { get => _motivoCancelamento; set => Definir(ref _motivoCancelamento, value); }
    public string ValorEstorno { get => _valorEstorno; set => Definir(ref _valorEstorno, value); }
    public string MotivoEstorno { get => _motivoEstorno; set => Definir(ref _motivoEstorno, value); }
    public string NovoValorParcela { get => _novoValorParcela; set => Definir(ref _novoValorParcela, value); }
    public string APartirDaParcela { get => _aPartirDaParcela; set => Definir(ref _aPartirDaParcela, value); }

    public AsyncRelayCommand CriarCartaoCommand { get; }
    public AsyncRelayCommand ArquivarCartaoCommand { get; }
    public AsyncRelayCommand CompraCommand { get; }
    public AsyncRelayCommand PagarCommand { get; }
    public AsyncRelayCommand EncargoCommand { get; }
    public AsyncRelayCommand FecharCommand { get; }
    public AsyncRelayCommand CancelarRestanteCommand { get; }
    public AsyncRelayCommand EstornarCommand { get; }
    public AsyncRelayCommand EditarParcelasCommand { get; }

    public CartoesFaturasViewModel()
    {
        CriarCartaoCommand = new AsyncRelayCommand(CriarCartaoAsync);
        ArquivarCartaoCommand = new AsyncRelayCommand(ArquivarCartaoAsync, () => Cartao is not null);
        CompraCommand = new AsyncRelayCommand(CompraAsync, () => Cartao is not null);
        PagarCommand = new AsyncRelayCommand(PagarAsync, () => Fatura is not null && ContaPagamento is not null);
        EncargoCommand = new AsyncRelayCommand(EncargoAsync, () => Fatura is not null);
        FecharCommand = new AsyncRelayCommand(FecharAsync,
            () => Fatura is { Situacao: "ABERTA" } f && f.Fechamento <= DateOnly.FromDateTime(DateTime.Today));
        CancelarRestanteCommand = new AsyncRelayCommand(CancelarRestanteAsync, () => Item is not null);
        EstornarCommand = new AsyncRelayCommand(EstornarAsync, () => Fatura is not null && Item is { EmAbertoCentavos: > 0 });
        EditarParcelasCommand = new AsyncRelayCommand(EditarParcelasAsync, () => Cartao is not null && Item is not null);
    }

    private void AvisarResumo()
    {
        Avisar(nameof(TotalCartoes)); Avisar(nameof(LimiteTotal)); Avisar(nameof(LimiteDisponivel));
    }

    public async Task CarregarAsync()
    {
        var selecionado = Cartao?.Id;
        Contas = (await Sessao.Api.ListarAsync<Conta>("me/contas")).Where(c => !c.Arquivada).ToList();
        ContaPagamento ??= Contas.FirstOrDefault();
        Cartoes = (await Sessao.Api.ListarAsync<Cartao>("me/cartoes")).Where(c => !c.Arquivado).ToList();
        // Atribui direto (sem o setter) para esperar as faturas recarregarem, mesmo quando o cartão não mudou.
        _cartao = Cartoes.FirstOrDefault(c => c.Id == selecionado) ?? Cartoes.FirstOrDefault();
        Avisar(nameof(Cartao));
        await CarregarFaturasAsync();
    }

    private async Task CarregarFaturasAsync()
    {
        var selecionada = Fatura?.Id;
        Faturas = Cartao is null ? [] : (await Sessao.Api.ListarAsync<Fatura>($"me/cartoes/{Cartao.Id}/faturas"))
            .OrderByDescending(f => f.Vencimento).ToList();
        Fatura = Faturas.FirstOrDefault(f => f.Id == selecionada) ?? Faturas.FirstOrDefault(f => f.Situacao != "QUITADA") ?? Faturas.FirstOrDefault();
    }

    private async Task CriarCartaoAsync()
    {
        if (!Ui.Exigir(Nome, "Nome do cartão") || Ui.CentavosDe(Limite, "Limite") is not { } limite) return;
        if (!int.TryParse(DiaFechamento, out var fecha) || !int.TryParse(DiaVencimento, out var vence) || fecha is < 1 or > 28 || vence is < 1 or > 28)
        {
            Ui.Mensagem("Os dias de fechamento e vencimento vão de 1 a 28.");
            return;
        }
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Cartao>>("me/cartoes",
                new { nome = Nome.Trim(), limiteCentavos = limite, diaFechamento = fecha, diaVencimento = vence }), null, "Cartão criado."))
        {
            Nome = Limite = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task ArquivarCartaoAsync()
    {
        if (Cartao is not { } c || !Ui.Confirmar($"Arquivar o cartão {c.Nome}? As faturas continuam no histórico.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/cartoes/{c.Id}/arquivamentos", new { expectedRevision = c.Revision }), null, "Cartão arquivado."))
        {
            Cartao = null;
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task CompraAsync()
    {
        if (Cartao is not { } c || !Ui.Exigir(DescricaoCompra, "Descrição") || Ui.CentavosDe(ValorCompra, "Valor") is not { } valor) return;
        if (!int.TryParse(Parcelas, out var parcelas) || parcelas is < 1 or > 48) { Ui.Mensagem("Parcelas vão de 1 a 48."); return; }
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/cartoes/{c.Id}/compras", new
            {
                descricao = DescricaoCompra.Trim(), principalCentavos = valor, dataCompra = Dinheiro.Data(DataCompra), parcelas
            }), null, parcelas == 1 ? "Compra lançada." : $"Compra lançada em {parcelas}x."))
        {
            DescricaoCompra = ValorCompra = "";
            Parcelas = "1";
            await Ui.Executar(CarregarAsync);
        }
    }

    private async Task PagarAsync()
    {
        if (Fatura is not { } f || ContaPagamento is not { } conta || Ui.CentavosDe(ValorPagamento, "Valor do pagamento") is not { } valor) return;
        var encargos = Math.Min(Dinheiro.Centavos(valor), Dinheiro.Centavos(f.EncargosEmAbertoCentavos));
        var principal = Dinheiro.Centavos(valor) - encargos;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/faturas/{f.Id}/pagamentos", new
            {
                contaId = conta.Id, principalCentavos = principal.ToString(), encargosCentavos = encargos.ToString(),
                data = Dinheiro.Data(DateTime.Today), expectedRevision = f.Revision, contaRevision = conta.Revision
            }), null, "Pagamento registrado."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task EncargoAsync()
    {
        if (Fatura is not { } f || !Ui.Exigir(DescricaoEncargo, "Descrição do encargo") || Ui.CentavosDe(ValorEncargo, "Valor do encargo") is not { } valor) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/faturas/{f.Id}/encargos", new
            {
                descricao = DescricaoEncargo.Trim(), valorCentavos = valor, data = Dinheiro.Data(DateTime.Today), expectedRevision = f.Revision
            }), null, "Encargo lançado."))
        {
            DescricaoEncargo = ValorEncargo = "";
            await Ui.Executar(CarregarFaturasAsync);
        }
    }

    private async Task FecharAsync()
    {
        if (Fatura is not { } f || !Ui.Confirmar($"Fechar a fatura de {f.Mes}? Novas compras irão para a próxima.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/faturas/{f.Id}/fechamentos", new { expectedRevision = f.Revision }), null, "Fatura fechada."))
            await Ui.Executar(CarregarFaturasAsync);
    }

    private async Task CancelarRestanteAsync()
    {
        if (Cartao is not { } c || Item is not { } item || !Ui.Exigir(MotivoCancelamento, "Motivo")) return;
        if (!Ui.Confirmar($"Cancelar \"{item.Descricao}\" da parcela {item.Numero} em diante?")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/cartoes/{c.Id}/compras/{item.CompraId}/parcelas/cancelamentos",
                new { aPartirDaParcela = item.Numero, motivo = MotivoCancelamento.Trim() }), null, "Parcelas canceladas."))
        {
            MotivoCancelamento = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    // RF-12: estorno (total ou parcial) de um item da fatura; o limite do cartão volta na hora.
    private async Task EstornarAsync()
    {
        if (Fatura is not { } f || Item is not { } item || Ui.CentavosDe(ValorEstorno, "Valor do estorno") is not { } valor
            || !Ui.Exigir(MotivoEstorno, "Motivo do estorno")) return;
        if (Dinheiro.Centavos(valor) > item.EmAbertoCentavos)
        {
            Ui.Mensagem($"O estorno passa do que está em aberto neste item ({item.EmAberto}).");
            return;
        }
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"me/faturas/{f.Id}/estornos", new
            {
                parcelaId = item.Id, motivo = MotivoEstorno.Trim(), valorCentavos = valor,
                data = Dinheiro.Data(DateTime.Today), expectedRevision = f.Revision
            }), null, "Estorno registrado."))
        {
            MotivoEstorno = "";
            await Ui.Executar(CarregarAsync);
        }
    }

    // RF-13: muda o valor das parcelas futuras de uma compra (só as que estão em faturas abertas e sem pagamento).
    private async Task EditarParcelasAsync()
    {
        if (Cartao is not { } c || Item is not { } item || Ui.CentavosDe(NovoValorParcela, "Novo valor da parcela") is not { } valor) return;
        if (!int.TryParse(APartirDaParcela, out var aPartir) || aPartir < 1) { Ui.Mensagem("Informe a partir de qual parcela mudar."); return; }
        if (!Ui.Confirmar($"Mudar \"{item.Descricao}\" para {Dinheiro.Formatar(valor)} por parcela, da parcela {aPartir} em diante?")) return;
        if (await Ui.Executar(() => Sessao.Api.PatchAsync<System.Text.Json.JsonElement?>(
                $"me/cartoes/{c.Id}/compras/{item.CompraId}/parcelas/futuras",
                new { aPartirDaParcela = aPartir, valorPorParcelaCentavos = valor }), null, "Parcelas futuras atualizadas."))
            await Ui.Executar(CarregarAsync);
    }
}
