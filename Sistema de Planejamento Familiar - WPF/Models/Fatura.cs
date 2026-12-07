using System;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Fatura
    {
        public Guid Id { get; set; } = Guid.NewGuid();
        public string Competencia { get; set; } = string.Empty;
        public Estado Estado { get; set; } = Estado.Pendente;
        public decimal Total { get; set; }
        public decimal Pago { get; set; }
        public decimal Encargos { get; set; }

        public void Fechar()
        {
            if (Estado == Estado.Quitado || Estado == Estado.Cancelado)
                throw new InvalidOperationException("Esta fatura não pode ser fechada.");

            Estado = Estado.Fechada;
        }

        public Pagamento RegistrarPagamento(decimal valor, decimal encargos, DateTime data)
        {
            if (valor <= 0)
                throw new ArgumentOutOfRangeException(nameof(valor), "O valor deve ser maior que zero.");
            if (encargos < 0)
                throw new ArgumentOutOfRangeException(nameof(encargos), "Os encargos não podem ser negativos.");
            if (data == default)
                throw new ArgumentException("Informe uma data válida.", nameof(data));
            if (Estado == Estado.Cancelado)
                throw new InvalidOperationException("Não é possível pagar uma fatura cancelada.");

            var pagamento = new Pagamento { Principal = valor, Encargos = encargos };
            Pago += valor;
            Encargos += encargos;

            if (SaldoAberto() <= 0)
                Estado = Estado.Quitado;

            return pagamento;
        }

        public void AdicionarEstorno(decimal valor)
        {
            if (valor <= 0)
                throw new ArgumentOutOfRangeException(nameof(valor), "O estorno deve ser maior que zero.");
            if (valor > Pago)
                throw new ArgumentException("O estorno não pode exceder o total pago.", nameof(valor));

            Pago -= valor;
            if (Estado == Estado.Quitado && SaldoAberto() > 0)
                Estado = Estado.Fechada;
        }

        public decimal SaldoAberto()
        {
            return Math.Max(0, Total + Encargos - Pago);
        }
    }
}
