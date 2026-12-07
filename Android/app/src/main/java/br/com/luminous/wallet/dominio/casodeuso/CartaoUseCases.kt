package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

data class ResumoFatura(
    val fatura: Fatura,
    val totalFatura: Long,
    val totalPago: Long,
    val restante: Long,
    val itens: List<Lancamento> = emptyList(),
    val totalOriginal: Long = totalFatura,
    val credito: Long = 0
)

data class ResumoCartao(
    val cartao: Cartao,
    val limiteTotal: Long,
    val limiteComprometido: Long,
    val limiteDisponivel: Long,
    val faturas: List<ResumoFatura>
)

class CalcularFaturasECartaoUseCase(
    private val cartaoRepositorio: CartaoRepositorio,
    private val faturaRepositorio: FaturaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio
) {
    suspend fun calcularTotalFatura(faturaId: String): Long {
        return lancamentoRepositorio.obterPorFatura(faturaId)
            .filterNot { it.excluido }.sumOf { it.principalFatura() }
    }

    suspend fun calcularTotalPagoFatura(faturaId: String): Long {
        return lancamentoRepositorio.obterPorFatura(faturaId)
            .filter { !it.excluido && it.tipo == TipoLancamento.PAGAMENTO_FATURA }
            .filter { it.situacao == StatusLancamento.EFETIVADO }
            .sumOf { it.valor }
    }

    suspend fun calcularRestanteFatura(faturaId: String): Long {
        val total = calcularTotalFatura(faturaId)
        val pago = calcularTotalPagoFatura(faturaId)
        return (total - pago).coerceAtLeast(0L)
    }

    suspend fun vincularComprasSemFatura(cartao: Cartao, transacao: Transacao) {
        val compras = lancamentoRepositorio.obterPorCartao(cartao.id)
            .filter { it.tipo == TipoLancamento.DESPESA && it.faturaId == null }
        if (compras.isEmpty()) return
        transacao.executar {
            val afetadas = mutableSetOf<String>()
            for (compra in compras) {
                val atual = lancamentoRepositorio.obterPorId(compra.id) ?: continue
                if (atual.faturaId != null || atual.cartaoId != cartao.id) continue
                val (mes, fechamento, vencimento) =
                    DataUtils.calcularCicloFatura(atual.data, cartao.diaFechamento, cartao.diaVencimento)
                val fatura = faturaRepositorio.obterPorCartaoEMes(cartao.id, mes) ?: Fatura(
                    cartaoId = cartao.id, mesReferencia = mes, dataFechamento = fechamento,
                    dataVencimento = vencimento, proprietarioId = cartao.proprietarioId
                ).also { faturaRepositorio.salvar(it) }
                lancamentoRepositorio.salvar(atual.copy(faturaId = fatura.id))
                afetadas.add(fatura.id)
            }
            afetadas.forEach { atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, it) }
        }
    }

    suspend fun calcularResumoCartao(cartaoId: String): ResumoCartao? {
        val cartao = cartaoRepositorio.obterPorId(cartaoId) ?: return null
        val faturas = faturaRepositorio.obterPorCartao(cartaoId)

        val resumoFaturas = faturas.map { f ->
            val itens = lancamentoRepositorio.obterPorFatura(f.id).filterNot { it.excluido }
            val original = itens.filter { it.tipo == TipoLancamento.DESPESA }.sumOf { it.valor }
            val total = itens.sumOf { it.principalFatura() }
            val pago = itens.sumOf { it.principalPagoFatura() }
            val restante = (total - pago).coerceAtLeast(0L)
            ResumoFatura(f.copy(status = statusFatura(f, total, pago)), total, pago, restante, itens, original, (pago - total).coerceAtLeast(0L))
        }

        // RN-09: Limite comprometido = compras e parcelas ainda não pagas (efetivadas ou previstas) menos pagamentos já feitos
        val itensCartao = lancamentoRepositorio.obterPorCartao(cartaoId).filterNot { it.excluido }
        val comprasCartao = itensCartao.sumOf { it.principalFatura() }

        val pagamentosCartao = itensCartao.filter { it.tipo == TipoLancamento.PAGAMENTO_FATURA }
            .filter { it.situacao == StatusLancamento.EFETIVADO }
            .sumOf { it.valor }

        val limiteComprometido = (comprasCartao - pagamentosCartao).coerceAtLeast(0L)
        val limiteDisponivel = (cartao.limite - limiteComprometido).coerceAtLeast(0L)

        return ResumoCartao(
            cartao = cartao,
            limiteTotal = cartao.limite,
            limiteComprometido = limiteComprometido,
            limiteDisponivel = limiteDisponivel,
            faturas = resumoFaturas
        )
    }
}

class PagarFaturaUseCase(
    private val faturaRepositorio: FaturaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val calcularFaturasECartaoUseCase: CalcularFaturasECartaoUseCase,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val contaRepositorio: ContaRepositorio
) {
    suspend fun executar(
        faturaId: String,
        contaOrigemId: String,
        valorPago: Long,
        data: LocalDate,
        chaveIdempotencia: String? = null,
        encargos: Long = 0
    ): Result<Lancamento> = transacao.executar transacao@{
        chaveIdempotencia?.let { lancamentoRepositorio.obterPorChaveIdempotencia(it) }?.let {
            return@transacao Result.success(it)
        }
        val fatura = faturaRepositorio.obterPorId(faturaId)
            ?: return@transacao Result.failure(IllegalArgumentException("Fatura não encontrada."))

        if (encargos < 0 || (valorPago > 0 && encargos > Long.MAX_VALUE - valorPago)) {
            return@transacao Result.failure(IllegalArgumentException("Informe encargos válidos."))
        }
        if (valorPago <= 0) {
            return@transacao Result.failure(IllegalArgumentException("Informe um valor maior que zero."))
        }
        if (data.isAfter(LocalDate.now())) {
            return@transacao Result.failure(IllegalArgumentException("Pagamento não pode ser efetivado com data futura."))
        }
        if (contaRepositorio.obterPorId(contaOrigemId)?.arquivada != false) {
            return@transacao Result.failure(IllegalArgumentException("Conta não encontrada ou arquivada."))
        }

        val restante = calcularFaturasECartaoUseCase.calcularRestanteFatura(faturaId)

        // RN-06: Pagamento não pode ser maior que o restante da fatura
        if (valorPago > restante) {
            val valorFormatado = MoedaUtils.formatarMoeda(restante)
            return@transacao Result.failure(IllegalArgumentException("O valor é maior que o restante da fatura, de $valorFormatado."))
        }

        val lancamentoPagamento = Lancamento(
            tipo = TipoLancamento.PAGAMENTO_FATURA,
            valor = valorPago,
            data = data,
            situacao = StatusLancamento.EFETIVADO,
            contaId = contaOrigemId,
            cartaoId = fatura.cartaoId,
            faturaId = faturaId,
            descricao = "Pagamento de fatura",
            chaveIdempotencia = chaveIdempotencia,
            encargos = encargos
        )

        lancamentoRepositorio.salvar(lancamentoPagamento)

        // Atualizar status da fatura
        val novoRestante = restante - valorPago
        val novoStatus = if (novoRestante == 0L) {
            StatusFatura.PAGA
        } else {
            StatusFatura.PARCIALMENTE_PAGA
        }
        faturaRepositorio.atualizarStatus(faturaId, novoStatus)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Fatura",
                entidadeId = faturaId,
                operacao = "PAGAMENTO_FATURA",
                depois = "valorPago=$valorPago, encargos=$encargos, novoStatus=$novoStatus, contaOrigem=$contaOrigemId"
            )
        )

        return@transacao Result.success(lancamentoPagamento)
    }
}

fun Lancamento.futuraPendente(hoje: LocalDate = LocalDate.now()): Boolean =
    !excluido && planoParcelasId != null && situacao == StatusLancamento.PREVISTO && data > hoje

const val MAX_PARCELAS = 360

data class ParcelaPrevista(val valor: Long, val data: LocalDate, val fatura: Triple<YearMonth, LocalDate, LocalDate>?)

fun preverParcelamento(
    valorTotal: Long,
    quantidade: Int,
    primeiraData: LocalDate,
    cartao: Cartao?,
    primeiraDataEhVencimento: Boolean = true
): List<ParcelaPrevista> {
    require(quantidade in 2..MAX_PARCELAS) { "Informe de 2 a $MAX_PARCELAS parcelas." }
    if (cartao != null && primeiraDataEhVencimento) {
        val data = DataUtils.ajustarDiaParaMes(YearMonth.from(primeiraData), cartao.diaVencimento)
        require(primeiraData == data) { "O vencimento do cartão nesse mês é ${DataUtils.formatarData(data)}." }
    }
    return MoedaUtils.calcularParcelas(valorTotal, quantidade).mapIndexed { indice, valor ->
        val data = primeiraData.plusMonths(indice.toLong())
        val ciclo = cartao?.let {
            if (primeiraDataEhVencimento) {
                DataUtils.calcularCicloPorVencimento(YearMonth.from(data), it.diaFechamento, it.diaVencimento)
            } else DataUtils.calcularCicloFatura(data, it.diaFechamento, it.diaVencimento)
        }
        ParcelaPrevista(valor, if (primeiraDataEhVencimento) ciclo?.third ?: data else data, ciclo)
    }
}

class RegistrarParcelamentoUseCase(
    private val planoParcelasRepositorio: PlanoParcelasRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val cartaoRepositorio: CartaoRepositorio,
    private val faturaRepositorio: FaturaRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val contaRepositorio: ContaRepositorio,
    private val categoriaRepositorio: CategoriaRepositorio
) {
    suspend fun executar(
        valorTotal: Long,
        quantidadeParcelas: Int,
        dataPrimeiraParcela: LocalDate,
        contaId: String? = null,
        cartaoId: String? = null,
        categoriaId: String? = null,
        descricao: String? = null,
        chaveIdempotencia: String? = null,
        primeiraDataEhVencimento: Boolean = false
    ): Result<PlanoParcelas> = transacao.executar transacao@{
        if (chaveIdempotencia != null) {
            val existente = lancamentoRepositorio.obterPorChaveIdempotencia("$chaveIdempotencia:1")
            val planoExistente = existente?.planoParcelasId?.let { planoParcelasRepositorio.obterPorId(it) }
            if (planoExistente != null) return@transacao Result.success(planoExistente)
        }
        if (quantidadeParcelas !in 2..MAX_PARCELAS) {
            return@transacao Result.failure(IllegalArgumentException("Informe de 2 a $MAX_PARCELAS parcelas."))
        }
        if (valorTotal <= 0) {
            return@transacao Result.failure(IllegalArgumentException("Informe um valor maior que zero."))
        }

        if (valorTotal < quantidadeParcelas) {
            return@transacao Result.failure(IllegalArgumentException("Cada parcela deve ter pelo menos um centavo."))
        }
        if ((contaId == null) == (cartaoId == null)) {
            return@transacao Result.failure(IllegalArgumentException("Selecione uma conta ou um cartão."))
        }
        if (contaId != null && contaRepositorio.obterPorId(contaId)?.arquivada != false) {
            return@transacao Result.failure(IllegalArgumentException("Conta não encontrada ou arquivada."))
        }
        val cartao = cartaoId?.let { cartaoRepositorio.obterPorId(it) }
        if (cartaoId != null && (cartao == null || cartao.arquivado)) {
            return@transacao Result.failure(IllegalArgumentException("Cartão não encontrado ou arquivado."))
        }
        if (categoriaId != null) {
            val categoria = categoriaRepositorio.obterPorId(categoriaId)
            if (categoria == null || categoria.arquivada || categoria.tipo != TipoCategoria.DESPESA) {
                return@transacao Result.failure(IllegalArgumentException("Selecione uma categoria de despesa ativa."))
            }
        }

        val parcelas = try {
            preverParcelamento(valorTotal, quantidadeParcelas, dataPrimeiraParcela, cartao, primeiraDataEhVencimento)
        } catch (e: IllegalArgumentException) {
            return@transacao Result.failure(e)
        }

        val plano = PlanoParcelas(
            valorTotal = valorTotal,
            quantidadeParcelas = quantidadeParcelas,
            dataPrimeiraParcela = dataPrimeiraParcela,
            contaId = contaId,
            cartaoId = cartaoId,
            categoriaId = categoriaId,
            descricao = descricao
        )
        planoParcelasRepositorio.salvar(plano)

        val lancamentos = mutableListOf<Lancamento>()

        for ((indice, parcela) in parcelas.withIndex()) {
            val numero = indice + 1

            var faturaIdFinal: String? = null
            if (cartao != null && parcela.fatura != null) {
                val (mesFatura, dataFechamento, dataVencimento) = parcela.fatura

                var fatura = faturaRepositorio.obterPorCartaoEMes(cartao.id, mesFatura)
                if (fatura == null) {
                    fatura = Fatura(
                        cartaoId = cartao.id,
                        mesReferencia = mesFatura,
                        dataFechamento = dataFechamento,
                        dataVencimento = dataVencimento,
                        status = StatusFatura.ABERTA
                    )
                    faturaRepositorio.salvar(fatura)
                }
                faturaIdFinal = fatura.id
            }

            val descParcela = "${descricao ?: "Compra parcelada"} ($numero/$quantidadeParcelas)"
            lancamentos.add(
                Lancamento(
                    tipo = TipoLancamento.DESPESA,
                    valor = parcela.valor,
                    data = parcela.data,
                    situacao = StatusLancamento.PREVISTO,
                    contaId = contaId,
                    cartaoId = cartaoId,
                    faturaId = faturaIdFinal,
                    categoriaId = categoriaId,
                    planoParcelasId = plano.id,
                    numeroParcela = numero,
                    totalParcelas = quantidadeParcelas,
                    descricao = descParcela,
                    chaveIdempotencia = chaveIdempotencia?.let { "$it:$numero" }
                )
            )
        }

        lancamentoRepositorio.salvarVarios(lancamentos)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "PlanoParcelas",
                entidadeId = plano.id,
                operacao = "CRIACAO_PARCELAMENTO",
                depois = "valorTotal=$valorTotal, parcelas=$quantidadeParcelas"
            )
        )

        return@transacao Result.success(plano)
    }
}

