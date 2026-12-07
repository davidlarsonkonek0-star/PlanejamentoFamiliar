using System;
using System.Collections.Generic;
using System.Linq;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Meta
    {
        private readonly List<AporteMeta> _aportes = new();

        public Guid Id { get; set; } = Guid.NewGuid();
        public string Nome { get; set; } = string.Empty;
        public decimal Alvo { get; set; }
        public DateTime Prazo { get; set; }
        public Escopo Escopo { get; set; }
        public IReadOnlyCollection<AporteMeta> Aportes => _aportes.AsReadOnly();

        public AporteMeta RegistrarAporte(decimal valor, DateTime data, ModoAporte modo)
        {
            if (valor <= 0)
                throw new ArgumentOutOfRangeException(nameof(valor), "O aporte deve ser maior que zero.");
            if (data == default)
                throw new ArgumentException("Informe uma data válida.", nameof(data));

            var aporte = new AporteMeta { Valor = valor, Data = data, Modo = modo };
            _aportes.Add(aporte);
            return aporte;
        }

        public decimal SaldoReservado()
        {
            return _aportes.Sum(a => a.Valor);
        }

        public decimal Progresso()
        {
            if (Alvo <= 0)
                return 0;

            return SaldoReservado() / Alvo * 100m;
        }

        public bool Concluida()
        {
            return Alvo > 0 && SaldoReservado() >= Alvo;
        }
    }
}
