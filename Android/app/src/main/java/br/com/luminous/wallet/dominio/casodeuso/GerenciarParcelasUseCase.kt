package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

data class SolicitacaoParcelas(
    val parcelaId: String,
    val seguintes: Boolean,
    val valor: Long? = null,
    val vencimento: LocalDate? = null
) {
    val cancelar get() = valor == null && vencimento == null
}

data class MudancaParcela(
    val parcela: Lancamento,
    val vencimentoOriginal: LocalDate,
    val valorAtual: Long,
    val novoValor: Long,
    val novoVencimento: LocalDate,
    val retificarFatura: Boolean,
    val impedimento: String? = null
)

data class PreviaParcelas(val solicitacao: SolicitacaoParcelas, val mudancas: List<MudancaParcela>)

class GerenciarParcelasUseCase(
    private val lancamentos: LancamentoRepositorio,
    private val cartoes: CartaoRepositorio,
    private val faturas: FaturaRepositorio,
    private val editar: EditarLancamentoUseCase,
    private val lixeira: LixeiraLancamentoUseCase,
    private val compromissos: CompromissosUseCase,
    private val retificar: RetificarFaturaUseCase,
    private val transacao: Transacao
) {
    suspend fun prever(solicitacao: SolicitacaoParcelas): PreviaParcelas {
        val referencia = requireNotNull(lancamentos.obterPorId(solicitacao.parcelaId)) { "Parcela indisponível." }
        val plano = requireNotNull(referencia.planoParcelasId) { "Parcelamento indisponível." }
        require(referencia.futuraPendente()) { "Selecione uma parcela futura prevista." }
        val num = requireNotNull(referencia.numeroParcela)
        if (!solicitacao.cancelar) require((solicitacao.valor ?: 0) > 0 && solicitacao.vencimento != null) {
            "Informe o valor e o vencimento."
        }
        val itens = if (solicitacao.seguintes) lancamentos.obterPorParcelamento(plano)
            .filter { (it.numeroParcela ?: 0) >= num && it.futuraPendente() } else listOf(referencia)
        val cartao = referencia.cartaoId?.let { requireNotNull(cartoes.obterPorId(it)) { "Cartão indisponível." } }
        val base = solicitacao.vencimento
        val mudancas = itens.map { parcela ->
            val fatura = parcela.faturaId?.let { faturas.obterPorId(it) }
            val original = fatura?.dataVencimento ?: parcela.data
            val fechada = fatura?.fechadaHoje() == true
            val eventos = lancamentos.obterVinculados(parcela.id).filterNot { it.excluido }
            val pago = if (fatura == null) eventos.filter { it.ehPagamentoCompromisso() }.sumOf { it.valor }
                else lancamentos.obterPorFatura(fatura.id).filterNot { it.excluido }.sumOf { it.principalPagoFatura() }
            val valorAtual = eventos.fold(parcela.valor) { saldo, evento -> Math.addExact(saldo, evento.principalFatura()) }
            val meses = (requireNotNull(parcela.numeroParcela) - num).toLong()
            val alvo = base?.plusMonths(meses)
            val ciclo = if (alvo != null && cartao != null) {
                DataUtils.calcularCicloPorVencimento(YearMonth.from(alvo), cartao.diaFechamento, cartao.diaVencimento)
            } else null
            val destino = ciclo?.first?.let { faturas.obterPorCartaoEMes(requireNotNull(cartao).id, it) }
            // Manter o vencimento histórico quando a seleção indica o mesmo mês da parcela.
            val vencimento = if (alvo == null || (fechada && YearMonth.from(alvo) == YearMonth.from(original))) original
                else destino?.dataVencimento ?: ciclo?.third ?: alvo
            val novoValor = solicitacao.valor ?: 0L
            val impedimento = when {
                fatura != null && pago > 0 -> "A fatura tem pagamento registrado."
                solicitacao.cancelar && fechada -> "A fatura fechou. Registre um estorno separado."
                solicitacao.cancelar && fatura == null && pago >= parcela.valor -> "A parcela já foi quitada."
                !solicitacao.cancelar && fatura == null && pago > 0 -> "A parcela tem pagamento registrado."
                !solicitacao.cancelar && vencimento <= LocalDate.now() -> "O vencimento deve ser futuro."
                !solicitacao.cancelar && fechada && vencimento != original -> "A fatura fechou. O vencimento histórico é preservado."
                !solicitacao.cancelar && !fechada && destino?.fechadaHoje() == true -> "A fatura de destino já fechou."
                !fechada && fatura != null && eventos.isNotEmpty() -> "A parcela já tem ajuste ou estorno vinculado."
                else -> null
            }
            MudancaParcela(parcela, original, valorAtual, novoValor, vencimento, fechada, impedimento)
        }
        return PreviaParcelas(solicitacao, mudancas)
    }

    suspend fun aplicar(previa: PreviaParcelas, motivo: String, chave: String) = transacao.executar {
        require(motivo.isNotBlank()) { "Informe o motivo da alteração." }
        require(previa.mudancas.isNotEmpty() && previa.mudancas.none { it.impedimento != null }) {
            "Revise as parcelas impedidas antes de confirmar."
        }
        require(prever(previa.solicitacao) == previa) { "As parcelas mudaram. Gere uma nova prévia." }
        for (mudanca in previa.mudancas) {
            val parcela = mudanca.parcela
            when {
                previa.solicitacao.cancelar && parcela.cartaoId == null -> compromissos.cancelar(parcela.id, motivo)
                previa.solicitacao.cancelar -> lixeira.excluir(parcela.id, motivo).getOrThrow()
                mudanca.retificarFatura -> {
                    val diferenca = mudanca.novoValor - mudanca.valorAtual
                    if (diferenca != 0L) retificar.executar(parcela.id, kotlin.math.abs(diferenca), diferenca < 0,
                        motivo, LocalDate.now(), "$chave:${parcela.id}")
                }
                else -> editar.editarParcelaFutura(parcela.id, mudanca.novoValor, mudanca.novoVencimento).getOrThrow()
            }
        }
    }
}
