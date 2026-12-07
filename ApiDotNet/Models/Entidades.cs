namespace BackendApi.Models;

public sealed record UsuarioAutenticado(Guid UsuarioId, Guid SessaoId, string Email);

public sealed record Usuario(
    Guid Id,
    string Email,
    string SenhaHash,
    string? Nome,
    string? Apelido,
    string? FotoTipo,
    string? FotoBase64,
    long Revisao,
    DateTimeOffset CriadoEm);

public sealed record Dispositivo(
    Guid Id,
    Guid UsuarioId,
    string Nome,
    DateTimeOffset CriadoEm,
    DateTimeOffset? RevogadoEm);

public sealed record Sessao(
    Guid Id,
    Guid UsuarioId,
    Guid DispositivoId,
    DateTimeOffset CriadaEm,
    DateTimeOffset ExpiraEm,
    DateTimeOffset? RevogadaEm);

public sealed record Familia(
    Guid Id,
    string Nome,
    string FusoHorario,
    Guid ResponsavelId,
    bool DescobertaAtiva,
    string? ApelidoDescoberta,
    long RevisaoDescoberta,
    long Revisao,
    DateTimeOffset CriadaEm);

public sealed record VinculoFamiliar(
    Guid Id,
    Guid FamiliaId,
    Guid UsuarioId,
    string Papel,
    bool Ativo,
    long Revisao,
    DateTimeOffset CriadoEm);

public sealed record ConviteFamilia(
    Guid Id,
    Guid FamiliaId,
    string Email,
    string Papel,
    string CodigoHash,
    DateTimeOffset ExpiraEm,
    Guid? UsadoPorId);

public sealed record CodigoEntradaFamilia(
    Guid FamiliaId,
    string CodigoHash,
    DateTimeOffset ExpiraEm,
    long Revisao);

public sealed record SolicitacaoEntrada(
    Guid Id,
    Guid FamiliaId,
    string FamiliaNome,
    Guid UsuarioId,
    string EmailUsuario,
    string Canal,
    string? CodigoHash,
    string Estado,
    DateTimeOffset CriadaEm,
    DateTimeOffset? DecididaEm,
    Guid? DecididaPorId,
    long Revisao);

public sealed record SucessaoFamilia(
    Guid Id,
    Guid FamiliaId,
    Guid ResponsavelId,
    Guid SucessorId,
    DateTimeOffset ExpiraEm,
    bool Confirmada,
    long RevisaoFamilia);

public sealed record PermissaoConta(
    Guid Id,
    Guid FamiliaId,
    Guid ContaId,
    Guid TitularId,
    Guid AutorizadoId,
    Guid VinculoTitularId,
    Guid VinculoAutorizadoId,
    string Acao,
    DateTimeOffset? RevogadaEm,
    long Revisao);

public sealed record Conta(
    Guid Id,
    string EscopoTipo,
    Guid? UsuarioId,
    Guid? FamiliaId,
    string Nome,
    string Tipo,
    string Moeda,
    long SaldoInicialCentavos,
    long SaldoCentavos,
    bool Arquivada,
    long Revisao);

public sealed record Categoria(
    Guid Id,
    string EscopoTipo,
    Guid? UsuarioId,
    Guid? FamiliaId,
    string Nome,
    string Natureza,
    bool Arquivada,
    long Revisao);

public sealed record Lancamento(
    Guid Id,
    string EscopoTipo,
    Guid? UsuarioId,
    Guid? FamiliaId,
    Guid ContaId,
    Guid? CategoriaId,
    string Natureza,
    long ValorCentavos,
    DateOnly Competencia,
    DateOnly? Efetivacao,
    string? Observacao,
    string? Motivo,
    Guid AutorId,
    Guid? VinculoOperacaoId,
    bool Excluido,
    long Revisao);

public sealed record ComentarioLancamento(
    Guid Id,
    Guid LancamentoId,
    Guid AutorId,
    string Texto,
    DateTimeOffset Instante, DateTimeOffset? EditadoEm = null);

public sealed record Cartao(
    Guid Id,
    Guid UsuarioId,
    string Nome,
    long LimiteCentavos,
    long EmAbertoCentavos,
    int DiaFechamento,
    int DiaVencimento,
    long Revisao,
    bool Arquivado = false);

public sealed record CompraCartao(
    Guid Id,
    Guid CartaoId,
    Guid UsuarioId,
    string Descricao,
    long PrincipalCentavos,
    DateOnly DataCompra,
    int QtdParcelas,
    Guid? FamiliaId,
    string? ClassificacaoCasa);

public sealed record Fatura(
    Guid Id,
    Guid CartaoId,
    DateOnly Fechamento,
    DateOnly Vencimento,
    long EncargosCentavos,
    long EncargosPagosCentavos,
    string? SnapshotJson,
    string? SnapshotHash,
    long Revisao);

public sealed record ParcelaFatura(
    Guid Id,
    Guid FaturaId,
    Guid CompraId,
    int Numero,
    string Descricao,
    long PrincipalCentavos,
    long PagoCentavos,
    long EstornadoCentavos);

public sealed record EventoFatura(
    Guid Id,
    Guid FaturaId,
    Guid? ParcelaId,
    string Tipo,
    string? Descricao,
    long PrincipalCentavos,
    long EncargosCentavos,
    DateOnly DataEvento,
    string? AlocacoesJson);

public sealed record Recorrencia(
    Guid Id,
    Guid FamiliaId,
    string Nome,
    int DiaAncora,
    bool Cancelada,
    long Revisao);

public sealed record Compromisso(
    Guid Id,
    Guid FamiliaId,
    Guid? RecorrenciaId,
    int? OrdemRecorrencia,
    string Nome,
    long ValorCentavos,
    long PagoCentavos,
    DateOnly VencimentoOriginal,
    DateOnly Vencimento,
    Guid? AtribuidoId,
    string? MotivoCancelamento,
    long Revisao);

public sealed record PagamentoCasa(
    Guid Id,
    Guid FamiliaId,
    Guid CompromissoId,
    Guid AutorId,
    string Classificacao,
    long ValorCentavos,
    DateOnly DataPagamento,
    Guid? ReembolsoId);

public sealed record Reembolso(
    Guid Id,
    Guid FamiliaId,
    Guid BeneficiarioId,
    Guid PagamentoCasaId,
    Guid? ContaDestinoPessoalId,
    long PrincipalCentavos,
    long QuitadoCentavos,
    long Revisao);

public sealed record DevolucaoReembolso(
    Guid Id,
    Guid ReembolsoId,
    Guid ContaCasaId,
    long ValorCentavos,
    DateOnly DataDevolucao);

public sealed record Meta(
    Guid Id,
    string EscopoTipo,
    Guid? UsuarioId,
    Guid? FamiliaId,
    string Nome,
    long AlvoCentavos,
    long GuardadoCentavos,
    DateOnly? DataAlvo,
    string Modalidade,
    long Revisao);

public sealed record AporteMeta(
    Guid Id,
    Guid MetaId,
    long ValorCentavos,
    DateOnly DataAporte,
    Guid? TransferenciaId);

public sealed record Orcamento(
    Guid Id,
    string EscopoTipo,
    Guid? UsuarioId,
    Guid? FamiliaId,
    Guid CategoriaId,
    DateOnly Mes,
    long LimiteCentavos,
    int AlertaPercentual,
    long Revisao);

public sealed record RegistroAuditoria(
    long Id,
    string Escopo,
    Guid UsuarioId,
    Guid? ChaveComando,
    string Acao,
    string DetalhesJson,
    DateTimeOffset OcorridoEm);
