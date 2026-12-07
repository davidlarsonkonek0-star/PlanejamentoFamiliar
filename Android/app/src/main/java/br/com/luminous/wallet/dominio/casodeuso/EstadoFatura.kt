package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate

internal fun Lancamento.principalFatura(): Long = when (tipo) {
    TipoLancamento.DESPESA, TipoLancamento.AJUSTE_CARTAO -> valor
    TipoLancamento.ESTORNO_CARTAO -> -valor
    else -> 0L
}

internal fun Lancamento.principalPagoFatura(): Long =
    if (tipo == TipoLancamento.PAGAMENTO_FATURA && situacao == StatusLancamento.EFETIVADO) valor else 0L

internal fun Fatura.fechadaHoje(): Boolean = dataFechamento < LocalDate.now()

internal fun statusFatura(fatura: Fatura, total: Long, pago: Long): StatusFatura = when {
    total == 0L || (pago > 0 && pago >= total) -> StatusFatura.PAGA
    pago > 0 -> StatusFatura.PARCIALMENTE_PAGA
    LocalDate.now().isAfter(fatura.dataFechamento) -> StatusFatura.FECHADA
    else -> StatusFatura.ABERTA
}

internal suspend fun atualizarStatusFatura(faturas: FaturaRepositorio, lancamentos: LancamentoRepositorio, id: String?) {
    val fatura = id?.let { faturas.obterPorId(it) } ?: return
    val ativos = lancamentos.obterPorFatura(fatura.id).filter { !it.excluido }
    val total = ativos.sumOf { it.principalFatura() }
    val pago = ativos.sumOf { it.principalPagoFatura() }
    faturas.atualizarStatus(fatura.id, statusFatura(fatura, total, pago))
}

internal suspend fun validarAlteracaoFatura(
    repositorio: LancamentoRepositorio,
    lancamento: Lancamento,
    excluido: Boolean,
    situacao: StatusLancamento = lancamento.situacao
): IllegalStateException? {
    val id = lancamento.faturaId ?: return null
    val originais = repositorio.obterPorFatura(id).filterNot { it.excluido }
    val creditoAnterior = (originais.sumOf { it.principalPagoFatura() } - originais.sumOf { it.principalFatura() }).coerceAtLeast(0L)
    val ativos = originais.filter { it.id != lancamento.id } +
        listOfNotNull(lancamento.copy(excluido = excluido, situacao = situacao).takeUnless { it.excluido })
    val total = ativos.sumOf { it.principalFatura() }
    val pago = ativos.sumOf { it.principalPagoFatura() }
    return if (pago - total > creditoAnterior) IllegalStateException(
        "A alteração aumentaria o crédito da fatura. Use um evento de estorno."
    ) else null
}
