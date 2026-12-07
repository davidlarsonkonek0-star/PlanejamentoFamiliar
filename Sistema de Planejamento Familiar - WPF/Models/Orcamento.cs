using System;
using System.Collections.Generic;
using System.Linq;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Orcamento
    {
        private readonly List<Despesa> _despesas = new();

        public Guid Id { get; set; } = Guid.NewGuid();
        public DateTime Mes { get; set; }
        public decimal Limite { get; set; }
        public int AlertaPercentual { get; set; }
        public Escopo Escopo { get; set; }
        public Categoria? Categoria { get; set; }
        public IReadOnlyCollection<Despesa> Despesas => _despesas.AsReadOnly();

        public void AdicionarDespesa(Despesa despesa)
        {
            if (despesa == null)
                throw new ArgumentNullException(nameof(despesa));

            if (!_despesas.Contains(despesa))
                _despesas.Add(despesa);
        }

        public decimal Consumido()
        {
            return _despesas
                .Where(d => !d.ExcluidoEm.HasValue)
                .Sum(d => d.Valor);
        }

        public decimal PercentualUsado()
        {
            if (Limite <= 0)
                return 0;

            return Consumido() / Limite * 100m;
        }

        public bool Estourado()
        {
            return Consumido() > Limite;
        }

        public bool AlertaDisparado()
        {
            return AlertaPercentual > 0 && PercentualUsado() >= AlertaPercentual;
        }
    }
}
