using System;
using System.Collections.Generic;
using System.Linq;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class CartaoPessoal
    {
        private readonly List<Fatura> _faturas = new();

        public Guid Id { get; set; } = Guid.NewGuid();
        public string Nome { get; set; } = string.Empty;
        public decimal Limite { get; set; }
        public int DiaFechamento { get; set; }
        public int DiaVencimento { get; set; }
        public bool Arquivado { get; private set; }

        public List<Compromisso> Compromissos { get; } = new();
        public IReadOnlyCollection<Fatura> Faturas => _faturas.AsReadOnly();

        public decimal LimiteUsado()
        {
            return _faturas
                .Where(f => f.Estado != Estado.Quitado)
                .Sum(f => f.SaldoAberto());
        }

        public decimal LimiteDisponivel()
        {
            return Limite - LimiteUsado();
        }

        public Fatura FaturaDe(string competencia)
        {
            if (string.IsNullOrWhiteSpace(competencia))
                throw new ArgumentException("Informe a competência.", nameof(competencia));

            var existente = _faturas.FirstOrDefault(
                f => string.Equals(f.Competencia, competencia, StringComparison.Ordinal));

            if (existente != null)
                return existente;

            var nova = new Fatura { Competencia = competencia };
            _faturas.Add(nova);
            return nova;
        }

        public void Arquivar()
        {
            Arquivado = true;
        }

        internal void AdicionarFatura(Fatura fatura)
        {
            if (fatura == null)
                throw new ArgumentNullException(nameof(fatura));

            if (!_faturas.Contains(fatura))
                _faturas.Add(fatura);
        }
    }
}
