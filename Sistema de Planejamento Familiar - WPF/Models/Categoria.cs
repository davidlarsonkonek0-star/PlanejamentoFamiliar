using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   public class Categoria
{
    public Guid Id { get; set; }
    public string Nome { get; set; } = string.Empty;
    public Natureza Natureza { get; set; }
    public bool Arquivada { get; set; }

    public Categoria? CategoriaPai { get; set; }

    public void Renomear(string nome)
    {
        if (string.IsNullOrWhiteSpace(nome))
            throw new ArgumentException("O nome da categoria não pode ficar vazio.");

        Nome = nome.Trim();
    }

    public void Arquivar()
    {
        Arquivada = true;
    }

    public void Reativar()
    {
        Arquivada = false;
    }

    public bool PodeExcluir()
    {
        // A verificação de vínculos será implementada
        // quando conhecermos as classes que utilizam Categoria.
        throw new NotImplementedException(
            "A verificação de vínculos ainda precisa ser implementada.");
    }
}
}
