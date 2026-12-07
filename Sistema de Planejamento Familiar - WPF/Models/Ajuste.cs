using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models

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
