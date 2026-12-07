using System;
using System.Collections.Generic;
using System.Text;

namespace PlanejamentoFamiliar.Wpf.Models
{
    public enum TipoCarteira
    {
        Pessoal,
        Familiar,
        Compartilhada
    }

    public class Carteira
    {
        public Guid Id { get; set; }
        public TipoCarteira Tipo { get; set; }
    }
}