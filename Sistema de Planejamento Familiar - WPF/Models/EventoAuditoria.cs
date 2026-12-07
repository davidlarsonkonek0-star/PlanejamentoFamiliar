using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
   using System;

public class EventoAuditoria
{
    public Guid Id { get; set; }
    public DateTime EmUTC { get; set; }
    public string Acao { get; set; } = string.Empty;
    public string Entidade { get; set; } = string.Empty;
    public Guid EntidadeId { get; set; }
    public Guid UsuarioId { get; set; }
    public string Resumo { get; set; } = string.Empty;

    public EventoAuditoria Registra(
        Usuario usuario,
        string acao,
        string entidade,
        string resumo)
    {
        if (usuario == null)
            throw new ArgumentNullException(nameof(usuario));

        if (!usuario.Ativo)
            throw new InvalidOperationException("O usuário está inativo.");

        if (string.IsNullOrWhiteSpace(acao))
            throw new ArgumentException("Informe a ação.");

        if (string.IsNullOrWhiteSpace(entidade))
            throw new ArgumentException("Informe a entidade.");

        if (string.IsNullOrWhiteSpace(resumo))
            throw new ArgumentException("Informe o resumo.");

        return new EventoAuditoria
        {
            Id = Guid.NewGuid(),
            EmUTC = DateTime.UtcNow,
            Acao = acao,
            Entidade = entidade,
            EntidadeId = Guid.Empty,
            UsuarioId = usuario.Id,
            Resumo = resumo
        };
    }
}
}
