using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Compromisso
{
    public Natureza Natureza { get; set; }
    public DateTime Vencimento { get; set; }
    public Estado Estado { get; set; }

    public decimal Valor { get; set; }
    public decimal ValorPago { get; set; }

    public Pagamento Quitar(decimal valor, DateTime data)
    {
        if (valor <= 0)
            throw new ArgumentException("O valor deve ser maior que zero.");

        if (valor > SaldoAberto())
            throw new ArgumentException("O valor excede o saldo em aberto.");

        Pagamento pagamento = new Pagamento
        {
            Principal = valor,
            Encargos = 0
        };

        ValorPago += pagamento.TotalPago();

        if (SaldoAberto() == 0)
            Estado = Estado.Quitado;

        return pagamento;
    }

    public void Adiar(DateTime novoVencimento)
    {
        if (novoVencimento <= Vencimento)
            throw new ArgumentException("O novo vencimento deve ser posterior ao atual.");

        Vencimento = novoVencimento;
    }

    public void Cancelar(string motivo)
    {
        if (string.IsNullOrWhiteSpace(motivo))
            throw new ArgumentException("Informe o motivo do cancelamento.");

        Estado = Estado.Cancelado;
    }

    public bool EstaAtrasado(DateTime hoje)
    {
        return hoje.Date > Vencimento.Date && SaldoAberto() > 0;
    }

    public decimal SaldoAberto()
    {
        return Math.Max(0, Valor - ValorPago);
    }
}
}
