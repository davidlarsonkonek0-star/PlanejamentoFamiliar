using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models

{
    public class Reembolso
{
    public Guid Id { get; set; }
    public decimal Valor { get; set; }
    public decimal SaldoDevido { get; set; }
    public Estado Estado { get; set; }

    public Transferencia Registrar(decimal valor, DateTime data, Usuario admin)
    {
        if (valor <= 0)
            throw new ArgumentException("O valor deve ser maior que zero.");

        if (valor > SaldoDevido)
            throw new ArgumentException("O valor excede o saldo devido.");

        if (admin == null)
            throw new ArgumentNullException(nameof(admin));

        SaldoDevido -= valor;

        return new Transferencia
        {
            Taxa = 0
        };
    }

    public decimal SaldoEmAberto()
    {
        return SaldoDevido;
    }

    public bool Quitado()
    {
        return SaldoDevido <= 0;
    }
}
}