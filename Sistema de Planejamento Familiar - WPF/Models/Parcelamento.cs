using System;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Parcelamento
    {
        public Guid Id { get; set; } = Guid.NewGuid();
        public decimal ValorTotal { get; set; }
        public int NumParcelas { get; set; }
        public DateTime DataCompra { get; set; }

        public Compromisso[] GerarParcelas()
        {
            throw new NotImplementedException(
                "A geração depende das regras de vencimento e arredondamento ainda não confirmadas.");
        }

        public void EditarFuturas(decimal valor)
        {
            throw new NotImplementedException(
                "A edição das parcelas futuras depende das regras de negócio ainda não confirmadas.");
        }

        public void CancelarRestante(string motivo)
        {
            throw new NotImplementedException(
                "O cancelamento das parcelas restantes depende das regras de negócio ainda não confirmadas.");
        }
    }
}
