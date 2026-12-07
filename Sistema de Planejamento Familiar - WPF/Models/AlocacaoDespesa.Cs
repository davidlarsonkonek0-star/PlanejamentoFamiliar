using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   public class AlocacaoDespesa
{
    public Guid Id { get; set; }
    public Destino Destino { get; set; }
    public decimal Valor { get; set; }

    public bool Validar(decimal valorTotal)
    {
        return Valor > 0 && Valor <= valorTotal;
    }
}
}
