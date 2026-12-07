using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Tela Permissões (RF-04): o titular empresta uma conta pessoal para um integrante da família
/// ler ou editar, e pode revogar a concessão quando quiser.
/// </summary>
public class MembrosPermissoesViewModel : ViewModelBase, IPagina
{
    private List<Permissao> _lista = [];
    private List<Conta> _contas = [];
    private List<Integrante> _integrantes = [];
    private Permissao? _selecionada;
    private Conta? _conta;
    private Integrante? _autorizado;
    private Opcao _acao = Acoes[0];
    private bool _ehFamilia, _mostrarRevogadas;
    private List<Permissao> _todas = [];

    public static IReadOnlyList<Opcao> Acoes { get; } = [new("Somente leitura", "LEITURA"), new("Leitura e edição", "EDICAO")];

    public bool EhFamilia { get => _ehFamilia; set { if (Definir(ref _ehFamilia, value)) Avisar(nameof(SemFamilia)); } }
    public bool SemFamilia => !EhFamilia;
    public List<Permissao> Lista { get => _lista; set => Definir(ref _lista, value); }
    public Permissao? Selecionada { get => _selecionada; set => Definir(ref _selecionada, value); }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public Conta? Conta { get => _conta; set => Definir(ref _conta, value); }
    public List<Integrante> Integrantes { get => _integrantes; set => Definir(ref _integrantes, value); }
    public Integrante? Autorizado { get => _autorizado; set => Definir(ref _autorizado, value); }
    public Opcao Acao { get => _acao; set => Definir(ref _acao, value); }
    public string Ativas => _todas.Count(p => p.RevogadaEm is null).ToString();
    public string Revogadas => _todas.Count(p => p.RevogadaEm is not null).ToString();

    public bool MostrarRevogadas
    {
        get => _mostrarRevogadas;
        set { if (Definir(ref _mostrarRevogadas, value)) Filtrar(); }
    }

    public AsyncRelayCommand ConcederCommand { get; }
    public AsyncRelayCommand RevogarCommand { get; }

    public MembrosPermissoesViewModel()
    {
        ConcederCommand = new AsyncRelayCommand(ConcederAsync, () => Conta is not null && Autorizado is not null);
        RevogarCommand = new AsyncRelayCommand(RevogarAsync, () => Selecionada?.RevogadaEm is null && Selecionada is not null);
    }

    public async Task CarregarAsync()
    {
        EhFamilia = Sessao.Escopo.EhFamilia;
        if (!EhFamilia) return;
        Contas = (await Sessao.Api.ListarAsync<Conta>("me/contas")).Where(c => !c.Arquivada).ToList();
        Integrantes = (await Sessao.Api.ListarAsync<Integrante>($"familias/{Sessao.Escopo.FamiliaId}/integrantes/rotulos"))
            .Where(i => i.Ativo && i.IdentidadeId != Sessao.Usuario?.Id).ToList();
        _todas = (await Sessao.Api.ListarAsync<Permissao>("me/permissoes")).Where(p => p.FamiliaId == Sessao.Escopo.FamiliaId).ToList();
        foreach (var p in _todas)
        {
            p.ContaNome = Contas.FirstOrDefault(c => c.Id == p.ContaId)?.Nome ?? "(conta arquivada)";
            p.AutorizadoNome = Integrantes.FirstOrDefault(i => i.IdentidadeId == p.AutorizadoId)?.Nome ?? p.AutorizadoId.ToString()[..8];
        }
        Avisar(nameof(Ativas)); Avisar(nameof(Revogadas));
        Filtrar();
    }

    private void Filtrar() => Lista = MostrarRevogadas ? _todas : _todas.Where(p => p.RevogadaEm is null).ToList();

    private async Task ConcederAsync()
    {
        if (Conta is null || Autorizado is null) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync<Envelope<Permissao>>("me/permissoes",
                new { familiaId = Sessao.Escopo.FamiliaId, contaId = Conta.Id, autorizadoId = Autorizado.IdentidadeId, acao = Acao.Codigo }),
                null, "Acesso concedido."))
            await Ui.Executar(CarregarAsync);
    }

    private async Task RevogarAsync()
    {
        if (Selecionada is not { } p) return;
        if (!Ui.Confirmar($"Revogar o acesso de {p.AutorizadoNome} à conta {p.ContaNome}?")) return;
        if (await Ui.Executar(() => Sessao.Api.DeleteAsync($"me/permissoes/{p.Id}", new { expectedRevision = p.Revision }), null, "Acesso revogado."))
            await Ui.Executar(CarregarAsync);
    }
}
