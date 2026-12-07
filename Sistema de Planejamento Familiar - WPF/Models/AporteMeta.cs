using System;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class AporteMeta
    {
        public Guid Id { get; set; } = Guid.NewGuid();
        public decimal Valor { get; set; }
        public DateTime Data { get; set; }
        public ModoAporte Modo { get; set; }
    }
}
