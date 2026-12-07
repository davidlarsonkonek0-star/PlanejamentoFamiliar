namespace PlanejamentoFamiliar.Wpf.Api;

// Trabalho A (Casa): família, convites, permissões, auditoria, perfil e comentários.

public sealed record Integrante(Guid IdentidadeId, string Papel, bool Ativo, string? Rotulo)
{
    public string Nome => string.IsNullOrWhiteSpace(Rotulo) ? IdentidadeId.ToString()[..8] : Rotulo!;
    public string PapelTexto => Textos.Papel(Papel);
    public string Situacao => Ativo ? "Ativo" : "Inativo";
}

public sealed record ConfiguracaoDescoberta(bool Ativa, string? Apelido, long Revision);
public sealed record FamiliaDescoberta(Guid Id, string Apelido)
{
    public override string ToString() => Apelido;
}
public sealed record CodigoEntrada(DateTimeOffset ExpiraEm, Guid? Codigo);
public sealed record Convite(Guid Id, string Email, string Papel, DateTimeOffset ExpiraEm, Guid? Codigo);

public sealed record SolicitacaoEntrada(Guid Id, Guid FamiliaId, string FamiliaNome, Guid IdentidadeId, string Email,
    string Estado, DateTimeOffset CriadaEm, DateTimeOffset? DecididaEm, long Revision)
{
    public string Data => CriadaEm.LocalDateTime.ToString("dd/MM/yyyy HH:mm");
    public bool Pendente => Estado == "PENDENTE";
    public string EstadoTexto => Estado switch
    {
        "PENDENTE" => "Pendente", "APROVADA" => "Aprovada", "RECUSADA" => "Recusada", "CANCELADA" => "Cancelada", _ => Estado
    };
}

public sealed record Permissao(Guid Id, Guid FamiliaId, Guid ContaId, Guid AutorizadoId, string Acao, DateTimeOffset? RevogadaEm, long Revision)
{
    public string ContaNome { get; set; } = "";
    public string AutorizadoNome { get; set; } = "";
    public string AcaoTexto => Acao == "EDICAO" ? "Leitura e edição" : "Somente leitura";
    public string Situacao => RevogadaEm is null ? "Ativa" : "Revogada";
}

public sealed record EventoAuditoria(long Id, string Escopo, Guid UsuarioId, string Acao, string DetalhesJson, DateTimeOffset OcorridoEm)
{
    public string Quando => OcorridoEm.LocalDateTime.ToString("dd/MM/yyyy HH:mm");
    public string Usuario => UsuarioId.ToString()[..8];
    public string EscopoTexto => Escopo.StartsWith("familia") ? "Casa" : "Pessoal";
}

// ---------- Perfil e acessos ----------

public sealed record Perfil(string? Nome, string? Apelido, long Revision);
public sealed record Dispositivo(Guid Id, string Nome, DateTimeOffset CriadoEm, DateTimeOffset? RevogadoEm)
{
    public string Criado => CriadoEm.LocalDateTime.ToString("dd/MM/yyyy HH:mm");
    public string Situacao => RevogadoEm is null ? "Ativo" : "Revogado";
}
public sealed record SessaoAcesso(Guid Id, Guid DispositivoId, DateTimeOffset CriadaEm, DateTimeOffset ExpiraEm, DateTimeOffset? RevogadaEm)
{
    public string Criada => CriadaEm.LocalDateTime.ToString("dd/MM/yyyy HH:mm");
    public string Expira => ExpiraEm.LocalDateTime.ToString("dd/MM/yyyy HH:mm");
    public string Situacao => RevogadaEm is not null ? "Revogada" : ExpiraEm < DateTimeOffset.Now ? "Expirada" : "Ativa";
}
public sealed record Acessos(Pagina<Dispositivo> Dispositivos, Pagina<SessaoAcesso> Sessoes);

public sealed record Comentario(Guid Id, Guid LancamentoId, Guid AutorId, DateTimeOffset Instante, string Texto, DateTimeOffset? EditadoEm)
{
    public string Quando => Instante.LocalDateTime.ToString("dd/MM HH:mm") + (EditadoEm is null ? "" : " (editado)");
    public string Autor { get; set; } = "";
}

/// <summary>Textos de exibição dos códigos da API.</summary>
public static class Textos
{
    public static string Papel(string papel) => papel switch
    {
        "RESPONSAVEL" => "Responsável", "ADMINISTRADOR" => "Administrador", "INTEGRANTE" => "Integrante", _ => papel
    };
}
