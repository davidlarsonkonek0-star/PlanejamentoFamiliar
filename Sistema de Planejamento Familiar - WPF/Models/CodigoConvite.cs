using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    
using System;

public class CodigoConvite
{
    public Guid Id { get; set; }
    public string Codigo { get; set; } = string.Empty;
    public DateTime ExpiraEm { get; set; }

    public bool Revogado { get; private set; }
    public Familia Familia { get; set; }

    public bool Expirou(DateTime agora)
    {
        return agora >= ExpiraEm;
    }

    public PedidoEntrada Usar(Usuario usuario)
    {
        if (usuario == null)
            throw new ArgumentNullException(nameof(usuario));

        if (!usuario.Ativo)
            throw new InvalidOperationException("O usuário está inativo.");

        if (Revogado)
            throw new InvalidOperationException("O convite foi revogado.");

        if (Expirou(DateTime.UtcNow))
            throw new InvalidOperationException("O convite expirou.");

        if (Familia == null || !Familia.Ativa)
            throw new InvalidOperationException("A família não está disponível.");

        return new PedidoEntrada
        {
            Id = Guid.NewGuid(),
            Origem = Origem.Convite,
            Estado = Estado.Pendente,
            CriadoEm = DateTime.UtcNow
        };
    }

    public void Revogar()
    {
        Revogado = true;
    }
}

}
