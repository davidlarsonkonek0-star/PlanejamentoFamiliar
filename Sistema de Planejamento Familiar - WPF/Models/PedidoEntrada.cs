using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   using System;

public class PedidoEntrada
{
    public Guid Id { get; set; }
    public Origem Origem { get; set; }
    public Estado Estado { get; set; }
    public DateTime CriadoEm { get; set; }

    public VinculoFamiliar Aprovar(Usuario admin)
    {
        if (admin == null)
            throw new ArgumentNullException(nameof(admin));

        if (!admin.Ativo)
            throw new InvalidOperationException("O administrador está inativo.");

        if (Estado != Estado.Pendente)
            throw new InvalidOperationException("Este pedido não está pendente.");

        throw new NotImplementedException(
            "A criação do vínculo será concluída após definirmos as regras de VinculoFamiliar.");
    }

    public void Recusar(Usuario admin)
    {
        if (admin == null)
            throw new ArgumentNullException(nameof(admin));

        if (!admin.Ativo)
            throw new InvalidOperationException("O administrador está inativo.");

        if (Estado != Estado.Pendente)
            throw new InvalidOperationException("Este pedido não está pendente.");

        Estado = Estado.Recusado;
    }

    public void Cancelar()
    {
        if (Estado != Estado.Pendente)
            throw new InvalidOperationException("Somente pedidos pendentes podem ser cancelados.");

        Estado = Estado.Cancelado;
    }
}
}
