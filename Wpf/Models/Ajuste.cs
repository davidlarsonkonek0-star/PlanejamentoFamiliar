using System;
using System.Collections.Generic;
using System.Text;

namespace PlanejamentoFamiliar.Wpf.Models

{
    public class Ajuste
{
    public string Motivo { get; set; }
    public decimal Delta { get; set; }

    public decimal Aplicar(decimal valorAtual)
    {
        return valorAtual + Delta;
    }

    public decimal Reverter(decimal valorAtual)
    {
        return valorAtual - Delta;
    }
}
}
