namespace PlanejamentoFamiliar.Wpf.Api;

// Os nomes seguem o JSON da API (camelCase). Dinheiro vem em centavos como texto.

public sealed record Identidade(Guid Id, string Email);
public sealed record RespostaLogin(string Token, Identidade Identidade, Guid DispositivoId, Guid SessaoId, DateTimeOffset ExpiraEm);

public sealed record Envelope<T>(T Recurso, long ResourceVersion, long FinanceRevision);

public sealed record Familia(Guid Id, string Nome, string FusoHorario, Guid ResponsavelId, long Revision);
public sealed record ContextoFamilia(Familia Familia, string Papel);

/// <summary>Item do seletor "Pessoal / Família X".</summary>
public sealed record Escopo(string Nome, Guid? FamiliaId, string? Papel)
{
    public bool EhFamilia => FamiliaId is not null;
    public bool EhAdmin => Papel is "RESPONSAVEL" or "ADMINISTRADOR";
    public string Caminho => FamiliaId is null ? "me" : $"familias/{FamiliaId}";
    public override string ToString() => Nome;
}

public sealed record Conta(Guid Id, string Nome, string Tipo, string Moeda, string SaldoInicialCentavos,
    string SaldoCentavos, bool SaldoNegativo, bool Arquivada, long Revision)
{
    public string Saldo => Dinheiro.Formatar(SaldoCentavos);
    public string TipoTexto => Tipo switch { "CORRENTE" => "Corrente", "POUPANCA" => "Poupança", "CARTEIRA" => "Carteira", _ => Tipo };
    public override string ToString() => Nome;
}

public sealed record Categoria(Guid Id, string Nome, string Natureza, bool Arquivada, long Revision)
{
    public override string ToString() => Nome;
}

public sealed record Lancamento(Guid Id, Guid ContaId, string Natureza, string ValorCentavos, DateOnly Competencia,
    DateOnly? Efetivacao, Guid? CategoriaId, string? Observacao, string? Motivo, Guid AutorId, Guid? VinculoId,
    bool Excluido, long Revision)
{
    public string ContaNome { get; set; } = "";
    public string CategoriaNome { get; set; } = "";
    public string Tipo => Natureza == "RECEITA" ? "Receita" : "Despesa";
    public string Valor => (Natureza == "RECEITA" ? "+ " : "- ") + Dinheiro.Formatar(ValorCentavos);
    public string Data => Competencia.ToString("dd/MM/yyyy");
    public string Situacao => Efetivacao is null ? "Previsto" : "Efetivado";
}

public sealed record Relatorio(string Criterio, DateOnly De, DateOnly Ate, string ReceitasCentavos, string DespesasCentavos);

public sealed record Caixa(string SaldoCentavos, string CompromissosAbertosCentavos, string ReembolsosDevidosCentavos, long Revision);

public sealed record Compromisso(Guid Id, string Nome, string ValorCentavos, string PagoCentavos, string AbertoCentavos,
    DateOnly VencimentoOriginal, DateOnly Vencimento, Guid? AtribuidoId, string Situacao, string? MotivoCancelamento, long Revision)
{
    public string Valor => Dinheiro.Formatar(ValorCentavos);
    public string Aberto => Dinheiro.Formatar(AbertoCentavos);
    public string VenceEm => Vencimento.ToString("dd/MM/yyyy");
    public bool EmAberto => Situacao is "PREVISTO" or "PARCIALMENTE_PAGO";
    public string SituacaoTexto => Situacao switch
    {
        "PREVISTO" => "Em aberto", "PARCIALMENTE_PAGO" => "Parcial", "QUITADO" => "Pago", "CANCELADO_RESTANTE" => "Cancelado", _ => Situacao
    };
}

public sealed record Reembolso(Guid Id, Guid BeneficiarioId, Guid PagamentoId, string PrincipalCentavos,
    string QuitadoCentavos, string DevidoCentavos, long Revision);

public sealed record Meta(Guid Id, string Nome, string AlvoCentavos, string GuardadoCentavos, DateOnly? DataAlvo, string Modalidade, long Revision)
{
    public string Alvo => Dinheiro.Formatar(AlvoCentavos);
    public string Guardado => Dinheiro.Formatar(GuardadoCentavos);
    public double Progresso => Dinheiro.Centavos(AlvoCentavos) is var a && a > 0 ? Math.Min(100, 100.0 * Dinheiro.Centavos(GuardadoCentavos) / a) : 0;
    public string ProgressoTexto => $"{Progresso:0}%";
    public string Prazo => DataAlvo?.ToString("dd/MM/yyyy") ?? "—";
    public override string ToString() => Nome;
}

public sealed record Orcamento(Guid CategoriaId, string Categoria, DateOnly Mes, string LimiteCentavos, string GastoCentavos,
    int AlertaPercentual, bool Alerta, long Revision)
{
    public string Limite => Dinheiro.Formatar(LimiteCentavos);
    public string Gasto => Dinheiro.Formatar(GastoCentavos);
    public string Aviso => Alerta ? "Atenção: perto do limite" : "Dentro do limite";
}

public sealed record Pagina<T>(List<T> Itens, int? ProximoOffset);

public sealed record PreviaTransferencia(string ValorCentavos, string TaxaCentavos, string DebitoCentavos, long OrigemRevision, long DestinoRevision);
