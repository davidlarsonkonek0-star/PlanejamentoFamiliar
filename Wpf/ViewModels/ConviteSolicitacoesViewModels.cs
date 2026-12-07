using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Convites e pedidos (RF-01): achar família pelo apelido, pedir entrada direta ou por código,
/// aceitar convite e, para administradores, convidar e decidir os pedidos recebidos.
/// </summary>
public class ConvitesSolicitacoesViewModel : ViewModelBase, IPagina
{
    private List<FamiliaDescoberta> _encontradas = [];
    private List<SolicitacaoEntrada> _minhas = [], _recebidas = [];
    private FamiliaDescoberta? _familiaEncontrada;
    private SolicitacaoEntrada? _minhaSelecionada, _recebidaSelecionada;
    private string _busca = "", _codigo = "", _emailConvite = "", _conviteGerado = "";
    private Opcao _papelConvite = FamiliaViewModel.Papeis[1];
    private bool _ehAdminFamilia;

    public string Busca { get => _busca; set => Definir(ref _busca, value); }
    public string Codigo { get => _codigo; set => Definir(ref _codigo, value); }
    public string EmailConvite { get => _emailConvite; set => Definir(ref _emailConvite, value); }
    public string ConviteGerado { get => _conviteGerado; set => Definir(ref _conviteGerado, value); }
    public Opcao PapelConvite { get => _papelConvite; set => Definir(ref _papelConvite, value); }
    public IReadOnlyList<Opcao> Papeis => FamiliaViewModel.Papeis;
    public List<FamiliaDescoberta> Encontradas { get => _encontradas; set => Definir(ref _encontradas, value); }
    public FamiliaDescoberta? FamiliaEncontrada { get => _familiaEncontrada; set => Definir(ref _familiaEncontrada, value); }
    public List<SolicitacaoEntrada> Minhas { get => _minhas; set => Definir(ref _minhas, value); }
    public SolicitacaoEntrada? MinhaSelecionada { get => _minhaSelecionada; set => Definir(ref _minhaSelecionada, value); }
    public List<SolicitacaoEntrada> Recebidas { get => _recebidas; set => Definir(ref _recebidas, value); }
    public SolicitacaoEntrada? RecebidaSelecionada { get => _recebidaSelecionada; set => Definir(ref _recebidaSelecionada, value); }
    public bool EhAdminFamilia { get => _ehAdminFamilia; set => Definir(ref _ehAdminFamilia, value); }
    public string NomeFamilia => Sessao.Escopo.Nome;

    public AsyncRelayCommand BuscarCommand { get; }
    public AsyncRelayCommand PedirDiretoCommand { get; }
    public AsyncRelayCommand UsarCodigoCommand { get; }
    public AsyncRelayCommand CancelarPedidoCommand { get; }
    public AsyncRelayCommand ConvidarCommand { get; }
    public AsyncRelayCommand AprovarCommand { get; }
    public AsyncRelayCommand RecusarCommand { get; }

    public ConvitesSolicitacoesViewModel()
    {
        BuscarCommand = new AsyncRelayCommand(BuscarAsync);
        PedirDiretoCommand = new AsyncRelayCommand(PedirDiretoAsync, () => FamiliaEncontrada is not null);
        UsarCodigoCommand = new AsyncRelayCommand(UsarCodigoAsync);
        CancelarPedidoCommand = new AsyncRelayCommand(CancelarPedidoAsync, () => MinhaSelecionada?.Pendente == true);
        ConvidarCommand = new AsyncRelayCommand(ConvidarAsync);
        AprovarCommand = new AsyncRelayCommand(() => DecidirAsync("APROVAR"), () => RecebidaSelecionada?.Pendente == true);
        RecusarCommand = new AsyncRelayCommand(() => DecidirAsync("RECUSAR"), () => RecebidaSelecionada?.Pendente == true);
    }

    public async Task CarregarAsync()
    {
        EhAdminFamilia = Sessao.Escopo.EhFamilia && Sessao.Escopo.EhAdmin;
        Avisar(nameof(NomeFamilia));
        Minhas = await Sessao.Api.ListarAsync<SolicitacaoEntrada>("me/solicitacoes-entrada");
        Recebidas = EhAdminFamilia
            ? await Sessao.Api.ListarAsync<SolicitacaoEntrada>($"familias/{Sessao.Escopo.FamiliaId}/solicitacoes-entrada")
            : [];
    }

    private async Task BuscarAsync()
    {
        await Ui.Executar(async () =>
            Encontradas = await Sessao.Api.ListarAsync<FamiliaDescoberta>($"familias/descoberta?busca={Uri.EscapeDataString(Busca.Trim())}"));
        if (Encontradas.Count == 0) Ui.Aviso("Nenhuma família encontrada com esse apelido.");
    }

    private async Task PedirDiretoAsync()
    {
        if (FamiliaEncontrada is not { } f) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"familias/{f.Id}/solicitacoes-entrada/diretas", null), null, "Pedido enviado."))
            await Ui.Executar(CarregarAsync);
    }

    /// <summary>
    /// Aceita os dois formatos que a tela Família gera: "família:código" (código de entrada)
    /// ou "família:convite:código" (convite por e-mail).
    /// </summary>
    private async Task UsarCodigoAsync()
    {
        var partes = Codigo.Split(':', StringSplitOptions.TrimEntries);
        var ids = partes.Select(p => Guid.TryParse(p.Split(' ')[0], out var g) ? g : Guid.Empty).ToArray();
        if (ids.Length is < 2 or > 3 || ids.Any(g => g == Guid.Empty))
        {
            Ui.Mensagem("Cole o código completo que você recebeu (ex.: família:código).");
            return;
        }
        var ok = ids.Length == 2
            ? await Ui.Executar(() => Sessao.Api.PostAsync($"familias/{ids[0]}/solicitacoes-entrada", new { codigo = ids[1] }), null, "Pedido enviado.")
            : await Ui.Executar(() => Sessao.Api.PostAsync($"familias/{ids[0]}/convites/{ids[1]}/aceites", new { codigo = ids[2] }), null, "Convite aceito.");
        if (!ok) return;
        Codigo = "";
        if (ids.Length == 3) Ui.RecarregarEscopos(); else await Ui.Executar(CarregarAsync);
    }

    private async Task CancelarPedidoAsync()
    {
        if (MinhaSelecionada is not { } s) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"familias/{s.FamiliaId}/solicitacoes-entrada/{s.Id}/cancelamentos",
                new { expectedRevision = s.Revision }), null, "Pedido cancelado."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task ConvidarAsync()
    {
        if (!Ui.Exigir(EmailConvite, "E-mail")) return;
        var codigo = Guid.NewGuid();
        Envelope<Convite>? criado = null;
        if (await Ui.Executar(async () => criado = await Sessao.Api.PostAsync<Envelope<Convite>>($"familias/{Sessao.Escopo.FamiliaId}/convites",
                new { email = EmailConvite.Trim(), papel = PapelConvite.Codigo, codigo }), null, "Convite criado."))
        {
            var c = criado!.Recurso;
            ConviteGerado = $"{Sessao.Escopo.FamiliaId}:{c.Id}:{c.Codigo ?? codigo}";
            EmailConvite = "";
        }
    }

    private async Task DecidirAsync(string acao)
    {
        if (RecebidaSelecionada is not { } s) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync($"familias/{s.FamiliaId}/solicitacoes-entrada/{s.Id}/decisoes",
                new { acao, expectedRevision = s.Revision }), null, acao == "APROVAR" ? "Pedido aprovado." : "Pedido recusado."))
            await Ui.Executar(CarregarAsync);
    }
}
