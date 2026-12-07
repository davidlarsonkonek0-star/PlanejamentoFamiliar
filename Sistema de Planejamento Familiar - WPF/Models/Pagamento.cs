using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Pagamento
    {
        public decimal Principal { get; set; }
        public decimal Encargos { get; set; }

        public decimal TotalPago()
        {
            return Principal + Encargos;
        }

        public Ajuste Estornar(string motivo)
        {
            if (string.IsNullOrWhiteSpace(motivo))
                throw new ArgumentException(
                    "Informe o motivo do estorno.");

            return new Ajuste
            {
                Motivo = motivo,
                Delta = -TotalPago()
            };
        }
    }
}
