using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   using System;

public class VinculoFamiliar
{
    public Guid Id { get; set; }
    public Papel Papel { get; set; }
    public Estado Estado { get; set; }
    public DateTime Desde { get; set; }

    public void AlterarPapel(Papel novoPapel, Usuario porUsuario)
    {
        if (porUsuario == null)
            throw new ArgumentNullException(nameof(porUsuario));

        if (!porUsuario.Ativo)
            throw new InvalidOperationException("O usuário responsável está inativo.");

        if (!EstaAtivo())
            throw new InvalidOperationException("Não é possível alterar um vínculo encerrado.");

        Papel = novoPapel;
    }

    public void Encerrar()
    {
        if (!EstaAtivo())
            throw new InvalidOperationException("Este vínculo já está encerrado.");

        Estado = Estado.Encerrado;
    }

    public bool EstaAtivo()
    {
        return Estado == Estado.Ativo;
    }
}
}