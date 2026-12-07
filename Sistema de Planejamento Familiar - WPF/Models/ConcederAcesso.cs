using System;
using System.Collections.Generic;
using System.Text;


namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   
public class ConcederAcesso
{
    public Guid Id { get; set; }
    public Nivel Nivel { get; set; }
    public DateTime RevogaEm { get; set; }

    public Conta Conta { get; private set; }
    public Usuario Beneficiario { get; private set; }

    public void Conceder(Conta conta, Usuario beneficiario, Nivel nivel)
    {
        if (conta == null)
            throw new ArgumentNullException(nameof(conta));

        if (beneficiario == null)
            throw new ArgumentNullException(nameof(beneficiario));

        Conta = conta;
        Beneficiario = beneficiario;
        Nivel = nivel;
        Id = Guid.NewGuid();
    }

    public void Revogar()
    {
        RevogaEm = DateTime.UtcNow;
    }

    public bool PermiteEdicao()
    {
        return EstaAtiva() && Nivel == Nivel.Editor;
    }

    public bool EstaAtiva()
    {
        return RevogaEm == default || RevogaEm > DateTime.UtcNow;
    }
}

}
