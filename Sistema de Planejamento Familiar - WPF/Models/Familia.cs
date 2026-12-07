using System;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    using System;

public class Familia
{
    public Guid Id { get; set; }
    public string Nome { get; set; } = string.Empty;
    public string? Descricao { get; set; }
    public string ApelidoPublico { get; set; } = string.Empty;
    public bool AceitaPedidosDiretos { get; set; }
    public Guid CriadoPorId { get; set; }
    public bool Ativa { get; set; }

    public CodigoConvite GerarConvite(DateTime expiraEm)
    {
        if (!Ativa)
            throw new InvalidOperationException("A família está desativada.");

        if (expiraEm <= DateTime.UtcNow)
            throw new ArgumentException("A expiração deve estar no futuro.");

        throw new NotImplementedException(
            "Aguardando a implementação de CodigoConvite.");
    }

    public void ReceberPedido(Usuario usuario, Origem origem)
    {
        if (!Ativa)
            throw new InvalidOperationException("A família está desativada.");

        if (usuario == null)
            throw new ArgumentNullException(nameof(usuario));

        if (!AceitaPedidosDiretos)
            throw new InvalidOperationException("A família não aceita pedidos diretos.");

        throw new NotImplementedException(
            "Aguardando a implementação de PedidoEntrada.");
    }

    public void TransferirResponsavel(Usuario novo)
    {
        if (novo == null)
            throw new ArgumentNullException(nameof(novo));

        if (!novo.Ativo)
            throw new InvalidOperationException("O novo responsável está inativo.");

        throw new NotImplementedException(
            "Aguardando a implementação de VinculoFamiliar.");
    }

    public bool EhAdministrador(Usuario usuario)
    {
        if (usuario == null || !usuario.Ativo || !Ativa)
            return false;

        throw new NotImplementedException(
            "Aguardando a implementação de VinculoFamiliar e Papel.");
    }

    public void Desativar()
    {
        Ativa = false;
    }
}
}