namespace PlanejamentoFamiliar.Wpf.Api;

// Trabalho B (Planejamento): cartões, faturas, projeção, recorrências e relatórios.

public sealed record Cartao(Guid Id, string Nome, string LimiteCentavos, string LimiteDisponivelCentavos,
    int DiaFechamento, int DiaVencimento, long Revision, bool Arquivado = false)
{
    public string Limite => Dinheiro.Formatar(LimiteCentavos);
    public string Disponivel => Dinheiro.Formatar(LimiteDisponivelCentavos);
    public string Ciclo => $"Fecha dia {DiaFechamento} · vence dia {DiaVencimento}";
    public override string ToString() => Nome;
}

public sealed record ItemFatura(Guid Id, Guid CompraId, string Descricao, int Numero, string PrincipalCentavos,
    string PagoCentavos, string EstornadoCentavos)
{
    public string Valor => Dinheiro.Formatar(PrincipalCentavos);
    public string Pago => Dinheiro.Formatar(PagoCentavos);
    public string Estornado => Dinheiro.Formatar(EstornadoCentavos);
    public long EmAbertoCentavos => Dinheiro.Centavos(PrincipalCentavos) - Dinheiro.Centavos(PagoCentavos) - Dinheiro.Centavos(EstornadoCentavos);
    public string EmAberto => Dinheiro.Formatar(EmAbertoCentavos);
}

public sealed record Fatura(Guid Id, Guid CartaoId, DateOnly Fechamento, DateOnly Vencimento, string Situacao,
    string PrincipalEmAbertoCentavos, string EncargosEmAbertoCentavos, List<ItemFatura> Itens, long Revision)
{
    public string Mes => Vencimento.ToString("MM/yyyy");
    public string FechaEm => Fechamento.ToString("dd/MM/yyyy");
    public string VenceEm => Vencimento.ToString("dd/MM/yyyy");
    public string EmAberto => Dinheiro.Formatar(Dinheiro.Centavos(PrincipalEmAbertoCentavos) + Dinheiro.Centavos(EncargosEmAbertoCentavos));
    public string SituacaoTexto => Situacao switch
    {
        "ABERTA" => "Aberta", "FECHADA" => "Fechada", "QUITADA" => "Paga", "PARCIALMENTE_PAGA" => "Parcial", _ => Situacao
    };
    public override string ToString() => $"{Mes} · {SituacaoTexto}";
}

public sealed record ProjecaoDia(int Dias, string SaldoProjetadoCentavos, string SaldoSeguroCentavos,
    string ReceitasPrevistasCentavos, string CompromissosAbertosCentavos)
{
    public string Horizonte => $"{Dias} dias";
    public string Projetado => Dinheiro.Formatar(SaldoProjetadoCentavos);
    public string Seguro => Dinheiro.Formatar(SaldoSeguroCentavos);
    public string Receitas => Dinheiro.Formatar(ReceitasPrevistasCentavos);
    public string Compromissos => Dinheiro.Formatar(CompromissosAbertosCentavos);
}
public sealed record Projecao(string SaldoAtualCentavos, List<ProjecaoDia> Horizontes);

public sealed record Recorrencia(Guid Id, string Nome, int DiaAncora, bool Cancelada, long Revision, List<Compromisso> Ocorrencias)
{
    public string Dia => $"Todo dia {DiaAncora}";
    public string Situacao => Cancelada ? "Cancelada" : "Ativa";
    public int Restantes => Ocorrencias.Count(o => o.EmAberto);
    public string Valor => Ocorrencias.FirstOrDefault()?.Valor ?? "—";
}

public sealed record RelatorioCompleto(string Criterio, DateOnly De, DateOnly Ate, string ReceitasCentavos, string DespesasCentavos,
    string TaxasCentavos, string AjustesCentavos, string ReembolsosRecebidosCentavos, string ReembolsosPagosCentavos,
    string PrincipalFaturasCentavos, string EncargosCartaoCentavos, decimal? TaxaPoupancaPercentual)
{
    public long Saldo => Dinheiro.Centavos(ReceitasCentavos) - Dinheiro.Centavos(DespesasCentavos);
}
