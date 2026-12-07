using System;
using System.Collections.Generic;
using System.Text;

namespace PlanejamentoFamiliar.Wpf.Models
{
    public class Transferencia : Lancamento
{
    public decimal Taxa { get; set; }

    public decimal DebitoTotal()
    {
        return Valor + Taxa;
    }

    public void Validar()
    {
        if (Valor <= 0)
            throw new ArgumentException("O valor da transferência deve ser maior que zero.");

        if (Taxa < 0)
            throw new ArgumentException("A taxa não pode ser negativa.");
    }
}
}
