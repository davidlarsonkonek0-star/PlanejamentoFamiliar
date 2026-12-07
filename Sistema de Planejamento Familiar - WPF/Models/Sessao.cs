using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models

{
    
using System;

public class Sessao
{
    public Guid Id { get; set; }
    public string Dispositivo { get; set; } = string.Empty;
    public DateTime ExpiraEm { get; set; }
    public bool Revogada { get; set; }

    public bool EstaValida(DateTime agora)
    {
        return !Revogada && agora < ExpiraEm;
    }

    public void Renovar(DateTime novaExpiracao)
    {
        if (Revogada)
            throw new InvalidOperationException(
                "Não é possível renovar uma sessão revogada.");

        if (novaExpiracao <= DateTime.UtcNow)
            throw new ArgumentException(
                "A nova expiração deve estar no futuro.");

        ExpiraEm = novaExpiracao;
    }

    public void Revogar()
    {
        Revogada = true;
    }
}

}