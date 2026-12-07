using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>Dados da tela Início: indicadores do escopo atual e últimos lançamentos.</summary>
public class InicioViewModel : ViewModelBase, IPagina
{
    private string _subtitulo = "";
    private string _rotulo1 = "", _valor1 = "", _rotulo2 = "", _valor2 = "", _rotulo3 = "", _valor3 = "";
    private string _receitas = "", _despesas = "", _resultado = "";
    private List<Lancamento> _ultimos = [];

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public string Rotulo1 { get => _rotulo1; set => Definir(ref _rotulo1, value); }
    public string Valor1 { get => _valor1; set => Definir(ref _valor1, value); }
    public string Rotulo2 { get => _rotulo2; set => Definir(ref _rotulo2, value); }
    public string Valor2 { get => _valor2; set => Definir(ref _valor2, value); }
    public string Rotulo3 { get => _rotulo3; set => Definir(ref _rotulo3, value); }
    public string Valor3 { get => _valor3; set => Definir(ref _valor3, value); }
    public string Receitas { get => _receitas; set => Definir(ref _receitas, value); }
    public string Despesas { get => _despesas; set => Definir(ref _despesas, value); }
    public string Resultado { get => _resultado; set => Definir(ref _resultado, value); }
    public List<Lancamento> Ultimos { get => _ultimos; set => Definir(ref _ultimos, value); }

    public async Task CarregarAsync()
    {
        var escopo = Sessao.Escopo;
        var hoje = DateTime.Today;
        var inicioMes = new DateTime(hoje.Year, hoje.Month, 1);
        Subtitulo = $"{escopo.Nome} · {hoje:MMMM 'de' yyyy}";

        var contas = await Sessao.Api.ListarAsync<Conta>($"{escopo.Caminho}/contas");

        if (escopo.EhFamilia)
        {
            var caixa = await Sessao.Api.GetAsync<Caixa>($"{escopo.Caminho}/caixa");
            Rotulo1 = "Saldo da Casa";
            Valor1 = Dinheiro.Formatar(caixa.SaldoCentavos);
            Rotulo2 = "Compromissos em aberto";
            Valor2 = Dinheiro.Formatar(caixa.CompromissosAbertosCentavos);
            Rotulo3 = "Reembolsos a devolver";
            Valor3 = Dinheiro.Formatar(caixa.ReembolsosDevidosCentavos);
        }
        else
        {
            var ativas = contas.Where(c => !c.Arquivada).ToList();
            Rotulo1 = "Saldo total";
            Valor1 = Dinheiro.Formatar(ativas.Sum(c => Dinheiro.Centavos(c.SaldoCentavos)));
            Rotulo2 = "Contas ativas";
            Valor2 = ativas.Count.ToString();
            Rotulo3 = "Contas no vermelho";
            Valor3 = ativas.Count(c => c.SaldoNegativo).ToString();
        }

        var filtroFamilia = escopo.EhFamilia ? $"&familiaId={escopo.FamiliaId}" : "";
        var relatorio = await Sessao.Api.GetAsync<Relatorio>(
            $"relatorios?criterio=CAIXA&de={Dinheiro.Data(inicioMes)}&ate={Dinheiro.Data(inicioMes.AddMonths(1).AddDays(-1))}{filtroFamilia}");
        var receitas = Dinheiro.Centavos(relatorio.ReceitasCentavos);
        var despesas = Dinheiro.Centavos(relatorio.DespesasCentavos);
        Receitas = Dinheiro.Formatar(receitas);
        Despesas = Dinheiro.Formatar(despesas);
        Resultado = Dinheiro.Formatar(receitas - despesas);

        var lancamentos = await Sessao.Api.ListarAsync<Lancamento>($"{escopo.Caminho}/lancamentos?limit=10");
        var nomes = contas.ToDictionary(c => c.Id, c => c.Nome);
        foreach (var l in lancamentos) l.ContaNome = nomes.GetValueOrDefault(l.ContaId, "");
        Ultimos = lancamentos;
    }
}
