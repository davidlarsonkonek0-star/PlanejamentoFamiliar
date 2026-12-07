package br.com.luminous.wallet.dados.mapeador

import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dominio.modelo.*

fun ContaEntity.paraDominio() = Conta(
    id = id,
    nome = nome,
    tipo = tipo,
    saldoInicial = saldoInicial,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun Conta.paraEntidade() = ContaEntity(
    id = id,
    nome = nome,
    tipo = tipo,
    saldoInicial = saldoInicial,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun CategoriaEntity.paraDominio() = Categoria(
    id = id,
    nome = nome,
    tipo = tipo,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun Categoria.paraEntidade() = CategoriaEntity(
    id = id,
    nome = nome,
    tipo = tipo,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun LancamentoEntity.paraDominio() = Lancamento(
    id = id,
    tipo = tipo,
    valor = valor,
    data = data,
    situacao = situacao,
    contaId = contaId,
    contaDestinoId = contaDestinoId,
    cartaoId = cartaoId,
    faturaId = faturaId,
    categoriaId = categoriaId,
    planoParcelasId = planoParcelasId,
    recorrenciaId = recorrenciaId,
    numeroParcela = numeroParcela,
    totalParcelas = totalParcelas,
    descricao = descricao,
    excluido = excluido,
    chaveIdempotencia = chaveIdempotencia,
    proprietarioId = proprietarioId,
    encargos = encargos,
    ajusteSaldo = ajusteSaldo,
    vinculoId = vinculoId
)

fun Lancamento.paraEntidade() = LancamentoEntity(
    id = id,
    tipo = tipo,
    valor = valor,
    data = data,
    situacao = situacao,
    contaId = contaId,
    contaDestinoId = contaDestinoId,
    cartaoId = cartaoId,
    faturaId = faturaId,
    categoriaId = categoriaId,
    planoParcelasId = planoParcelasId,
    recorrenciaId = recorrenciaId,
    numeroParcela = numeroParcela,
    totalParcelas = totalParcelas,
    descricao = descricao,
    excluido = excluido,
    chaveIdempotencia = chaveIdempotencia,
    proprietarioId = proprietarioId,
    encargos = encargos,
    ajusteSaldo = ajusteSaldo,
    vinculoId = vinculoId
)

fun CartaoEntity.paraDominio() = Cartao(
    id = id,
    nome = nome,
    limite = limite,
    diaFechamento = diaFechamento,
    diaVencimento = diaVencimento,
    contaPagamentoPadraoId = contaPagamentoPadraoId,
    arquivado = arquivado,
    proprietarioId = proprietarioId
)

fun Cartao.paraEntidade() = CartaoEntity(
    id = id,
    nome = nome,
    limite = limite,
    diaFechamento = diaFechamento,
    diaVencimento = diaVencimento,
    contaPagamentoPadraoId = contaPagamentoPadraoId,
    arquivado = arquivado,
    proprietarioId = proprietarioId
)

fun FaturaEntity.paraDominio() = Fatura(
    id = id,
    cartaoId = cartaoId,
    mesReferencia = mesReferencia,
    dataFechamento = dataFechamento,
    dataVencimento = dataVencimento,
    status = status,
    proprietarioId = proprietarioId
)

fun Fatura.paraEntidade() = FaturaEntity(
    id = id,
    cartaoId = cartaoId,
    mesReferencia = mesReferencia,
    dataFechamento = dataFechamento,
    dataVencimento = dataVencimento,
    status = status,
    proprietarioId = proprietarioId
)

fun PlanoParcelasEntity.paraDominio() = PlanoParcelas(
    id = id,
    valorTotal = valorTotal,
    quantidadeParcelas = quantidadeParcelas,
    dataPrimeiraParcela = dataPrimeiraParcela,
    contaId = contaId,
    cartaoId = cartaoId,
    categoriaId = categoriaId,
    descricao = descricao,
    proprietarioId = proprietarioId
)

fun PlanoParcelas.paraEntidade() = PlanoParcelasEntity(
    id = id,
    valorTotal = valorTotal,
    quantidadeParcelas = quantidadeParcelas,
    dataPrimeiraParcela = dataPrimeiraParcela,
    contaId = contaId,
    cartaoId = cartaoId,
    categoriaId = categoriaId,
    descricao = descricao,
    proprietarioId = proprietarioId
)

fun RecorrenciaEntity.paraDominio() = Recorrencia(
    id = id,
    descricao = descricao,
    tipo = tipo,
    valor = valor,
    frequencia = frequencia,
    contaId = contaId,
    cartaoId = cartaoId,
    categoriaId = categoriaId,
    dataInicio = dataInicio,
    dataFim = dataFim,
    ativa = ativa,
    proprietarioId = proprietarioId
)

fun Recorrencia.paraEntidade() = RecorrenciaEntity(
    id = id,
    descricao = descricao,
    tipo = tipo,
    valor = valor,
    frequencia = frequencia,
    contaId = contaId,
    cartaoId = cartaoId,
    categoriaId = categoriaId,
    dataInicio = dataInicio,
    dataFim = dataFim,
    ativa = ativa,
    proprietarioId = proprietarioId
)

fun OrcamentoEntity.paraDominio() = Orcamento(
    id = id,
    mesReferencia = mesReferencia,
    categoriaId = categoriaId,
    limite = limite,
    proprietarioId = proprietarioId
)

fun Orcamento.paraEntidade() = OrcamentoEntity(
    id = id,
    mesReferencia = mesReferencia,
    categoriaId = categoriaId,
    limite = limite,
    proprietarioId = proprietarioId
)

fun MetaEntity.paraDominio() = Meta(
    id = id,
    nome = nome,
    valorAlvo = valorAlvo,
    prazo = prazo,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun Meta.paraEntidade() = MetaEntity(
    id = id,
    nome = nome,
    valorAlvo = valorAlvo,
    prazo = prazo,
    arquivada = arquivada,
    proprietarioId = proprietarioId
)

fun AporteMetaEntity.paraDominio() = AporteMeta(
    id = id,
    metaId = metaId,
    valor = valor,
    data = data,
    lancamentoOrigemId = lancamentoOrigemId,
    proprietarioId = proprietarioId,
    contaReservaId = contaReservaId
)

fun AporteMeta.paraEntidade() = AporteMetaEntity(
    id = id,
    metaId = metaId,
    valor = valor,
    data = data,
    lancamentoOrigemId = lancamentoOrigemId,
    proprietarioId = proprietarioId,
    contaReservaId = contaReservaId
)

fun AuditoriaEntity.paraDominio() = EventoAuditoria(
    id = id,
    entidade = entidade,
    entidadeId = entidadeId,
    operacao = operacao,
    antes = antes,
    depois = depois,
    instante = instante,
    proprietarioId = proprietarioId
)

fun EventoAuditoria.paraEntidade() = AuditoriaEntity(
    id = id,
    entidade = entidade,
    entidadeId = entidadeId,
    operacao = operacao,
    antes = antes,
    depois = depois,
    instante = instante,
    proprietarioId = proprietarioId
)

