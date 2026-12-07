using System;
using System.Collections.Generic;
using System.Text;

namespace PlanejamentoFamiliar.Wpf.Models
{
    public class Receita : Lancamento
{
    public Certeza Certeza { get; set; }
    public string Condicao { get; set; } = string.Empty;

    public void ConfirmarRecebimento(DateTime data)
    {
        if (data == default)
            throw new ArgumentException("Informe uma data válida.");

        Certeza = Certeza.Confirmada;
    }

    public void AlterarCerteza(Certeza certeza)
    {
        Certeza = certeza;
    }
}
}
