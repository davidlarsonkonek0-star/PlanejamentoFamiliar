using System.IO;
using System.Text;
using Microsoft.Win32;
using PlanejamentoFamiliar.Wpf.Api;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

public sealed record Periodo(string Texto, DateOnly De, DateOnly Ate)
{
    public override string ToString() => Texto;
}

public sealed record BackupArquivo(string Backup);

/// <summary>
/// Tela Relatórios e dados (RF-19, RF-20, RF-21): análise por competência ou caixa com taxa de poupança
/// e comparativo, PDF, CSV (exportar/importar) e backup criptografado com restauração confirmada.
/// </summary>
public class RelatoriosViewModel : ViewModelBase, IPagina
{
    private RelatorioCompleto? _atual, _anterior;
    private Opcao _criterio = Criterios[1];
    private Periodo _periodo;
    private List<Conta> _contas = [];
    private Conta? _conta;
    private string _subtitulo = "", _senhaBackup = "";
    private bool _ehPessoal;

    public static IReadOnlyList<Opcao> Criterios { get; } = [new("Competência (quando aconteceu)", "COMPETENCIA"), new("Caixa (quando o dinheiro saiu)", "CAIXA")];
    public IReadOnlyList<Periodo> Periodos { get; }

    public string Subtitulo { get => _subtitulo; set => Definir(ref _subtitulo, value); }
    public Opcao Criterio { get => _criterio; set { if (Definir(ref _criterio, value)) _ = Ui.Executar(GerarAsync); } }
    public Periodo Periodo { get => _periodo; set { if (Definir(ref _periodo, value)) _ = Ui.Executar(GerarAsync); } }
    public List<Conta> Contas { get => _contas; set => Definir(ref _contas, value); }
    public Conta? Conta { get => _conta; set => Definir(ref _conta, value); }
    public string SenhaBackup { get => _senhaBackup; set => Definir(ref _senhaBackup, value); }
    public bool EhPessoal { get => _ehPessoal; set { if (Definir(ref _ehPessoal, value)) Avisar(nameof(EhCasa)); } }
    public bool EhCasa => !EhPessoal;

    public string Receitas => Dinheiro.Formatar(_atual?.ReceitasCentavos);
    public string Despesas => Dinheiro.Formatar(_atual?.DespesasCentavos);
    public string Saldo => Dinheiro.Formatar(_atual?.Saldo ?? 0);
    public string TaxaPoupanca => _atual?.TaxaPoupancaPercentual is { } t ? $"{t:0.#}%" : "—";
    public string Faturas => Dinheiro.Formatar(_atual?.PrincipalFaturasCentavos);
    public string Encargos => Dinheiro.Formatar(Dinheiro.Centavos(_atual?.EncargosCartaoCentavos) + Dinheiro.Centavos(_atual?.TaxasCentavos));
    public string ReembolsosRecebidos => Dinheiro.Formatar(_atual?.ReembolsosRecebidosCentavos);
    public string ReembolsosPagos => Dinheiro.Formatar(_atual?.ReembolsosPagosCentavos);
    public string Comparativo => _atual is null || _anterior is null ? "" : CompararDespesas();

    public AsyncRelayCommand PdfCommand { get; }
    public AsyncRelayCommand ExportarCsvCommand { get; }
    public AsyncRelayCommand ImportarCsvCommand { get; }
    public AsyncRelayCommand BackupCommand { get; }
    public AsyncRelayCommand RestaurarCommand { get; }

    public RelatoriosViewModel()
    {
        var hoje = DateOnly.FromDateTime(DateTime.Today);
        var mes = new DateOnly(hoje.Year, hoje.Month, 1);
        Periodos =
        [
            new("Este mês", mes, mes.AddMonths(1).AddDays(-1)),
            new("Mês passado", mes.AddMonths(-1), mes.AddDays(-1)),
            new("Últimos 3 meses", mes.AddMonths(-2), mes.AddMonths(1).AddDays(-1)),
            new($"Ano de {hoje.Year}", new DateOnly(hoje.Year, 1, 1), new DateOnly(hoje.Year, 12, 31))
        ];
        _periodo = Periodos[0];
        PdfCommand = new AsyncRelayCommand(PdfAsync);
        ExportarCsvCommand = new AsyncRelayCommand(ExportarCsvAsync, () => Conta is not null);
        ImportarCsvCommand = new AsyncRelayCommand(ImportarCsvAsync, () => Conta is not null);
        BackupCommand = new AsyncRelayCommand(BackupAsync, () => Conta is not null);
        RestaurarCommand = new AsyncRelayCommand(RestaurarAsync, () => Conta is not null);
    }

    public async Task CarregarAsync()
    {
        EhPessoal = !Sessao.Escopo.EhFamilia;
        Subtitulo = $"Como o dinheiro se moveu · {Sessao.Escopo.Nome}";
        Contas = (await Sessao.Api.ListarAsync<Conta>("me/contas")).Where(c => !c.Arquivada).ToList();
        Conta ??= Contas.FirstOrDefault();
        await GerarAsync();
    }

    private string Filtro(DateOnly de, DateOnly ate)
    {
        var familia = Sessao.Escopo.FamiliaId is { } id ? $"&familiaId={id}" : "";
        return $"criterio={Criterio.Codigo}&de={de:yyyy-MM-dd}&ate={ate:yyyy-MM-dd}{familia}";
    }

    private async Task GerarAsync()
    {
        var dias = Periodo.Ate.DayNumber - Periodo.De.DayNumber + 1;
        _atual = await Sessao.Api.GetAsync<RelatorioCompleto>($"relatorios?{Filtro(Periodo.De, Periodo.Ate)}");
        _anterior = await Sessao.Api.GetAsync<RelatorioCompleto>($"relatorios?{Filtro(Periodo.De.AddDays(-dias), Periodo.De.AddDays(-1))}");
        foreach (var nome in new[] { nameof(Receitas), nameof(Despesas), nameof(Saldo), nameof(TaxaPoupanca), nameof(Faturas),
                     nameof(Encargos), nameof(ReembolsosRecebidos), nameof(ReembolsosPagos), nameof(Comparativo) })
            Avisar(nome);
    }

    private string CompararDespesas()
    {
        long agora = Dinheiro.Centavos(_atual!.DespesasCentavos), antes = Dinheiro.Centavos(_anterior!.DespesasCentavos);
        if (antes == 0) return "Sem despesas no período anterior para comparar.";
        var variacao = 100.0 * (agora - antes) / antes;
        return variacao switch
        {
            > 0.5 => $"Você gastou {variacao:0}% a mais que no período anterior ({Dinheiro.Formatar(antes)}).",
            < -0.5 => $"Você gastou {-variacao:0}% a menos que no período anterior ({Dinheiro.Formatar(antes)}).",
            _ => "Gastos iguais aos do período anterior."
        };
    }

    private static string? EscolherArquivoParaSalvar(string nome, string filtro)
    {
        var dialogo = new SaveFileDialog { FileName = nome, Filter = filtro };
        return dialogo.ShowDialog() == true ? dialogo.FileName : null;
    }

    private async Task PdfAsync()
    {
        if (EscolherArquivoParaSalvar($"relatorio-{Periodo.De:yyyy-MM}.pdf", "PDF|*.pdf") is not { } arquivo) return;
        await Ui.Executar(async () => await File.WriteAllBytesAsync(arquivo,
            await Sessao.Api.BaixarAsync($"relatorios/exportacoes/pdf?{Filtro(Periodo.De, Periodo.Ate)}")), null, "PDF salvo.");
    }

    private async Task ExportarCsvAsync()
    {
        if (Conta is not { } c || EscolherArquivoParaSalvar($"{c.Nome}.csv", "CSV|*.csv") is not { } arquivo) return;
        await Ui.Executar(async () => await File.WriteAllBytesAsync(arquivo,
            await Sessao.Api.BaixarAsync($"me/lancamentos/exportacoes/csv?contaId={c.Id}")), null, "CSV salvo.");
    }

    private async Task ImportarCsvAsync()
    {
        if (Conta is not { } c) return;
        var dialogo = new OpenFileDialog { Filter = "CSV|*.csv" };
        if (dialogo.ShowDialog() != true) return;
        var csv = await File.ReadAllTextAsync(dialogo.FileName, Encoding.UTF8);
        if (!Ui.Confirmar($"Importar {dialogo.SafeFileName} para a conta {c.Nome}? Linhas repetidas são ignoradas.")) return;
        if (await Ui.Executar(() => Sessao.Api.PostAsync("me/lancamentos/importacoes/csv", new { contaId = c.Id, csv }), null, "CSV importado."))
            await Ui.Executar(GerarAsync);
    }

    private async Task BackupAsync()
    {
        if (Conta is not { } c || !Ui.Exigir(SenhaBackup, "Senha do backup")) return;
        if (EscolherArquivoParaSalvar($"backup-{c.Nome}-{DateTime.Today:yyyy-MM-dd}.lwbackup", "Backup Luminous|*.lwbackup") is not { } arquivo) return;
        await Ui.Executar(async () =>
        {
            var resposta = await Sessao.Api.PostAsync<BackupArquivo>("me/backups", new { contaId = c.Id, senha = SenhaBackup });
            await File.WriteAllTextAsync(arquivo, resposta.Backup);
        }, null, "Backup criptografado salvo.");
    }

    private async Task RestaurarAsync()
    {
        if (Conta is not { } c || !Ui.Exigir(SenhaBackup, "Senha do backup")) return;
        var dialogo = new OpenFileDialog { Filter = "Backup Luminous|*.lwbackup|Todos|*.*" };
        if (dialogo.ShowDialog() != true) return;
        if (!Ui.Confirmar($"Restaurar o backup na conta {c.Nome}? Os lançamentos atuais dela serão substituídos. " +
                          "O arquivo é conferido antes e nada muda se ele estiver errado.")) return;
        var backup = await File.ReadAllTextAsync(dialogo.FileName);
        if (await Ui.Executar(() => Sessao.Api.PostAsync("me/backups/restauracoes", new { contaId = c.Id, backup, senha = SenhaBackup }),
                null, "Backup restaurado."))
            await Ui.Executar(GerarAsync);
    }
}
