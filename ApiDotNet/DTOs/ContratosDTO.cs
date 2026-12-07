namespace BackendApi.DTOs;

public sealed record PaginaDTO<T>(IReadOnlyList<T> Itens, int? ProximoOffset);

public sealed record ResultadoComandoDTO<T>(
    T Recurso,
    long ResourceVersion,
    long FinanceRevision,
    Guid IdempotencyReceipt,
    string SyncState);

// --- Autenticacao e Perfil ---
public sealed record RevisaoOpcionalDTO(long? ExpectedRevision);

public sealed record CadastroDTO(string Email, string Senha, string? Nome);
public sealed record LoginDTO(string Email, string Senha, string? NomeDispositivo, Guid? DispositivoId);
public sealed record PerfilResumoDTO(Guid Id, string Email);
public sealed record RespostaLoginDTO(
    string Token,
    PerfilResumoDTO Identidade,
    Guid DispositivoId,
    Guid SessaoId,
    DateTimeOffset ExpiraEm);

public sealed record FotoPerfilDTO(string Tipo, string Base64);
public sealed record PerfilCompartilhadoDTO(string? Nome, string? Apelido, FotoPerfilDTO? Foto, long Revision);
public sealed record AtualizarPerfilDTO(string? Nome, string? Apelido, FotoPerfilDTO? Foto, long? ExpectedRevision);

public sealed record DispositivoDTO(Guid Id, string Nome, DateTimeOffset CriadoEm, DateTimeOffset? RevogadoEm);
public sealed record SessaoDTO(Guid Id, Guid DispositivoId, DateTimeOffset CriadaEm, DateTimeOffset ExpiraEm, DateTimeOffset? RevogadaEm);
public sealed record AcessosDTO(PaginaDTO<DispositivoDTO> Dispositivos, PaginaDTO<SessaoDTO> Sessoes);

// --- Familias e Descoberta ---
public sealed record CriarFamiliaDTO(string Nome, string? FusoHorario);
public sealed record FamiliaDTO(Guid Id, string Nome, string FusoHorario, Guid ResponsavelId, long Revision);
public sealed record ContextoFamiliaDTO(FamiliaDTO Familia, string Papel);
public sealed record IntegranteDTO(Guid IdentidadeId, string Papel, bool Ativo, long Revision, Guid VinculoId);
public sealed record RotuloIntegranteDTO(Guid IdentidadeId, string Papel, bool Ativo, string? Rotulo);
public sealed record AlterarPapelDTO(string Papel, long? ExpectedRevision);
public sealed record SairFamiliaDTO(long? ExpectedRevision);

public sealed record CriarConviteDTO(string Email, string Papel, Guid? Codigo);
public sealed record ConviteDTO(Guid Id, string Email, string Papel, DateTimeOffset ExpiraEm, Guid? Codigo);
public sealed record AceitarConviteDTO(Guid Codigo);

public sealed record IniciarSucessaoDTO(Guid SucessorId, string Senha, long? ExpectedRevision);
public sealed record ConfirmarSucessaoDTO(string Senha, long? ExpectedRevision);
public sealed record SucessaoDTO(Guid Id, Guid SucessorId, DateTimeOffset ExpiraEm);
public sealed record SucessaoPendenteDTO(Guid Id, Guid SucessorId, DateTimeOffset ExpiraEm, long ExpectedRevision);

public sealed record FamiliaDescobertaDTO(Guid Id, string Apelido);
public sealed record ConfiguracaoDescobertaDTO(bool Ativa, string? Apelido, long Revision);
public sealed record AtualizarDescobertaDTO(bool? Ativa, string? Apelido, long? ExpectedRevision);
public sealed record CodigoEntradaDTO(Guid? Codigo);
public sealed record InfoCodigoEntradaDTO(DateTimeOffset ExpiraEm, Guid? Codigo);
public sealed record DecidirSolicitacaoDTO(string Acao, long? ExpectedRevision);
public sealed record SolicitacaoEntradaDTO(
    Guid Id,
    Guid FamiliaId,
    string FamiliaNome,
    Guid IdentidadeId,
    string Email,
    string Estado,
    DateTimeOffset CriadaEm,
    DateTimeOffset? DecididaEm,
    long Revision);

// --- Permissoes ---
public sealed record ConcederPermissaoDTO(Guid FamiliaId, Guid ContaId, Guid AutorizadoId, string Acao);
public sealed record PermissaoDTO(Guid Id, Guid FamiliaId, Guid ContaId, Guid AutorizadoId, string Acao, DateTimeOffset? RevogadaEm, long Revision);
public sealed record RevogarPermissaoDTO(long? ExpectedRevision);

// --- Carteira, Contas, Lancamentos e Categorias ---
public sealed record CriarContaDTO(string Nome, string Tipo, string? SaldoInicialCentavos);
public sealed record AtualizarContaDTO(string? Nome, bool? Arquivada, long? ExpectedRevision);
public sealed record ContaDTO(
    Guid Id,
    string Nome,
    string Tipo,
    string Moeda,
    string SaldoInicialCentavos,
    string SaldoCentavos,
    bool SaldoNegativo,
    bool Arquivada,
    long Revision);

public sealed record CriarLancamentoDTO(
    Guid ContaId,
    string Natureza,
    string ValorCentavos,
    DateOnly Competencia,
    DateOnly? Efetivacao,
    Guid? CategoriaId,
    string? Observacao,
    string? Motivo,
    long? ExpectedRevision);

public sealed record AtualizarLancamentoDTO(
    string? ValorCentavos,
    DateOnly? Competencia,
    DateOnly? Efetivacao,
    bool TornarPrevisto,
    string? Observacao,
    long? ExpectedRevision);

public sealed record StatusLancamentoDTO(string Motivo, long? ExpectedRevision);
public sealed record LancamentoDTO(
    Guid Id,
    Guid ContaId,
    string Natureza,
    string ValorCentavos,
    DateOnly Competencia,
    DateOnly? Efetivacao,
    Guid? CategoriaId,
    string? Observacao,
    string? Motivo,
    Guid AutorId,
    Guid? VinculoId,
    bool Excluido,
    long Revision);

public sealed record FiltroLancamentoDTO(
    Guid? ContaId,
    string? Natureza,
    string? Busca,
    DateOnly? De,
    DateOnly? Ate,
    bool Lixeira,
    int Offset = 0,
    int Limit = 50);

public sealed record PreviaTransferenciaInputDTO(Guid OrigemId, Guid DestinoId, string ValorCentavos, string? TaxaCentavos);
public sealed record ExecutarTransferenciaDTO(
    Guid OrigemId,
    Guid DestinoId,
    string ValorCentavos,
    string? TaxaCentavos,
    DateOnly Data,
    long? ExpectedRevision,
    long? DestinoRevision);
public sealed record PreviaTransferenciaDTO(
    string ValorCentavos,
    string TaxaCentavos,
    string DebitoCentavos,
    long OrigemRevision,
    long DestinoRevision);
public sealed record TransferenciaDTO(Guid Id, PreviaTransferenciaDTO Valores, IReadOnlyList<LancamentoDTO> Lancamentos);

public sealed record CriarComentarioDTO(string Texto);
public sealed record ComentarioDTO(Guid Id, Guid LancamentoId, Guid AutorId, DateTimeOffset Instante, string Texto, DateTimeOffset? EditadoEm = null);

public sealed record CriarCategoriaDTO(string Nome, string Natureza);
public sealed record AtualizarCategoriaDTO(string? Nome, bool? Arquivada, long? ExpectedRevision);
public sealed record CategoriaDTO(Guid Id, string Nome, string Natureza, bool Arquivada, long Revision);

public sealed record RelatorioDTO(
    string Criterio,
    DateOnly De,
    DateOnly Ate,
    string ReceitasCentavos,
    string DespesasCentavos,
    string TaxasCentavos,
    string AjustesCentavos,
    string ReembolsosRecebidosCentavos,
    string ReembolsosPagosCentavos,
    string PrincipalFaturasCentavos,
    string EncargosCartaoCentavos,
    decimal? TaxaPoupancaPercentual);

// --- Cartoes e Faturas ---
public sealed record EditarParcelasFuturasDTO(int APartirDaParcela, string ValorPorParcelaCentavos, long? ExpectedRevision);
public sealed record CancelarParcelasDTO(int APartirDaParcela, string Motivo, long? ExpectedRevision);

public sealed record CriarCartaoDTO(string Nome, string LimiteCentavos, int DiaFechamento, int DiaVencimento);
public sealed record CartaoDTO(
    Guid Id,
    string Nome,
    string LimiteCentavos,
    string LimiteDisponivelCentavos,
    int DiaFechamento,
    int DiaVencimento,
    long Revision,
    bool Arquivado = false);

public sealed record CompraCartaoDTO(
    string Descricao,
    string PrincipalCentavos,
    DateOnly DataCompra,
    int Parcelas,
    Guid? FamiliaId,
    string? ClassificacaoCasa,
    long? ExpectedRevision);

public sealed record ParcelaCompraDTO(Guid Id, Guid FaturaId, int Numero, string PrincipalCentavos, DateOnly Vencimento);
public sealed record ResultadoCompraCartaoDTO(
    Guid Id,
    Guid CartaoId,
    string Descricao,
    DateOnly DataCompra,
    string PrincipalCentavos,
    IReadOnlyList<ParcelaCompraDTO> Parcelas);

public sealed record ItemFaturaDTO(
    Guid Id,
    Guid CompraId,
    string Descricao,
    int Numero,
    string PrincipalCentavos,
    string PagoCentavos,
    string EstornadoCentavos);

public sealed record SnapshotFaturaDTO(
    Guid FaturaId,
    DateOnly Fechamento,
    DateOnly Vencimento,
    string PrincipalCentavos,
    string EncargosCentavos,
    IReadOnlyList<ItemFaturaDTO> Itens);

public sealed record FaturaDTO(
    Guid Id,
    Guid CartaoId,
    DateOnly Fechamento,
    DateOnly Vencimento,
    string Situacao,
    string PrincipalEmAbertoCentavos,
    string EncargosEmAbertoCentavos,
    IReadOnlyList<ItemFaturaDTO> Itens,
    SnapshotFaturaDTO? Snapshot,
    string? SnapshotHash,
    long Revision);

public sealed record FecharFaturaDTO(long? ExpectedRevision);
public sealed record EncargoFaturaDTO(string Descricao, string ValorCentavos, DateOnly Data, long? ExpectedRevision);
public sealed record EstornoFaturaDTO(Guid ParcelaId, string Motivo, string ValorCentavos, DateOnly Data, long? ExpectedRevision);
public sealed record AlocacaoFaturaDTO(Guid ParcelaId, string PrincipalCentavos);
public sealed record PagarFaturaDTO(
    Guid ContaId,
    string PrincipalCentavos,
    string? EncargosCentavos,
    DateOnly Data,
    IReadOnlyList<AlocacaoFaturaDTO>? Alocacoes,
    long? ExpectedRevision,
    long? ContaRevision);
public sealed record EventoFaturaDTO(
    Guid Id,
    Guid FaturaId,
    Guid? ParcelaId,
    string Tipo,
    string? Descricao,
    string PrincipalCentavos,
    string EncargosCentavos,
    DateOnly Data,
    IReadOnlyList<AlocacaoFaturaDTO>? Alocacoes);
public sealed record ResultadoEventoFaturaDTO(EventoFaturaDTO Evento, FaturaDTO Fatura);

// --- Caixa Domestico ---
public sealed record CriarCompromissoDTO(string Nome, string ValorCentavos, DateOnly Vencimento, Guid? AtribuidoId);
public sealed record EditarCompromissoDTO(Guid FamiliaId, string? Nome, string? ValorCentavos, DateOnly? Vencimento, long? ExpectedRevision);
public sealed record CancelarCompromissoDTO(Guid FamiliaId, string Motivo, long? ExpectedRevision);
public sealed record CompromissoDTO(
    Guid Id,
    string Nome,
    string ValorCentavos,
    string PagoCentavos,
    string AbertoCentavos,
    DateOnly VencimentoOriginal,
    DateOnly Vencimento,
    Guid? AtribuidoId,
    string Situacao,
    string? MotivoCancelamento,
    long Revision);

public sealed record PagamentoCasaInputDTO(
    Guid ContaId,
    Guid? CompromissoId,
    string? Descricao,
    string Classificacao,
    string ValorCentavos,
    DateOnly Data,
    long? ExpectedRevision,
    long? ContaRevision,
    string? PartePessoalCentavos,
    decimal? PercentualCasa);

public sealed record PagamentoCaixaInputDTO(Guid ContaId, string ValorCentavos, DateOnly Data, long? ExpectedRevision, long? ContaRevision);
public sealed record PagamentoCasaDTO(
    Guid Id,
    Guid CompromissoId,
    string Classificacao,
    Guid AutorId,
    string ValorCentavos,
    DateOnly Data,
    Guid? ReembolsoId);

public sealed record ReembolsoDTO(
    Guid Id,
    Guid BeneficiarioId,
    Guid PagamentoId,
    string PrincipalCentavos,
    string QuitadoCentavos,
    string DevidoCentavos,
    long Revision);

public sealed record DevolucaoReembolsoDTO(Guid Id, Guid ReembolsoId, string ValorCentavos, DateOnly Data, ReembolsoDTO Reembolso);
public sealed record ReciboDevolucaoDTO(Guid Id, string ValorCentavos, DateOnly Data);
public sealed record DetalheReembolsoDTO(ReembolsoDTO Reembolso, string? Beneficiario, IReadOnlyList<ReciboDevolucaoDTO> Devolucoes);
public sealed record CaixaCasaDTO(string SaldoCentavos, string CompromissosAbertosCentavos, string ReembolsosDevidosCentavos, long Revision);

public sealed record CriarRecorrenciaDTO(string Nome, string ValorCentavos, DateOnly PrimeiroVencimento, int Quantidade, Guid? AtribuidoId);
public sealed record EditarRecorrenciaDTO(
    string? Nome,
    string? ValorCentavos,
    DateOnly? Vencimento,
    long? ExpectedRevision,
    Dictionary<Guid, long>? OcorrenciaRevisions);
public sealed record CancelarRecorrenciaDTO(
    string Motivo,
    long? ExpectedRevision,
    Dictionary<Guid, long>? OcorrenciaRevisions);
public sealed record RecorrenciaDTO(
    Guid Id,
    string Nome,
    int DiaAncora,
    bool Cancelada,
    long Revision,
    IReadOnlyList<CompromissoDTO> Ocorrencias);

// --- Planejamento ---
public sealed record CriarMetaDTO(string Nome, string AlvoCentavos, DateOnly? DataAlvo, string Modalidade);
public sealed record MetaDTO(Guid Id, string Nome, string AlvoCentavos, string GuardadoCentavos, DateOnly? DataAlvo, string Modalidade, long Revision);
public sealed record AporteMetaInputDTO(
    string ValorCentavos,
    DateOnly Data,
    Guid? OrigemId,
    Guid? DestinoId,
    long? ExpectedRevision,
    long? OrigemRevision,
    long? DestinoRevision);
public sealed record AporteMetaDTO(Guid Id, DateOnly Data, string ValorCentavos, Guid? TransferenciaId, MetaDTO Meta);

public sealed record SalvarOrcamentoDTO(Guid CategoriaId, DateOnly Mes, string LimiteCentavos, int AlertaPercentual, long? ExpectedRevision);
public sealed record OrcamentoDTO(
    Guid CategoriaId,
    string Categoria,
    DateOnly Mes,
    string LimiteCentavos,
    string GastoCentavos,
    int AlertaPercentual,
    bool Alerta,
    long Revision);

public sealed record ProjecaoDiaDTO(int Dias, string SaldoProjetadoCentavos, string SaldoSeguroCentavos, string ReceitasPrevistasCentavos, string CompromissosAbertosCentavos);
public sealed record ProjecaoDTO(string SaldoAtualCentavos, IReadOnlyList<ProjecaoDiaDTO> Horizontes);
public sealed record AuditoriaDTO(long Id, string Escopo, Guid UsuarioId, string Acao, string DetalhesJson, DateTimeOffset OcorridoEm);
