package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.ContaRepositorio
import br.com.luminous.wallet.dominio.repositorio.LancamentoRepositorio
import br.com.luminous.wallet.dominio.repositorio.MetaRepositorio
import java.time.LocalDate
import java.time.YearMonth

data class ResumoConta(
    val conta: Conta,
    val saldoAtual: Long,
    val saldoPrevistoFimMes: Long,
    val reservado: Long = 0
) {
    val saldoDisponivel get() = Math.subtractExact(saldoAtual, reservado)
}

data class ResumoGeral(
    val saldoTotalContas: Long,
    val receitasMes: Long,
    val despesasMes: Long,
    val resultadoMes: Long,
    val taxaPoupanca: Double?,
    val saidasCaixaMes: Long,
    val contas: List<ResumoConta>
)

class CalcularSaldosUseCase(
    private val contaRepositorio: ContaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val metas: MetaRepositorio? = null
) {
    /**
     * Calcula o saldo atual de uma conta (RN-03).
     * Saldo atual = saldo inicial + receitas efetivadas - despesas efetivadas
     *               + transferências recebidas - transferências enviadas
     *               - pagamentos de fatura feitos pela conta.
     * Lançamentos previstos e excluídos não entram.
     */
    suspend fun calcularSaldoAtual(contaId: String, proprietarioId: String? = null): Long =
        calcularSaldoEm(contaId, LocalDate.of(9999, 12, 31), proprietarioId)

    suspend fun calcularSaldoEm(contaId: String, ateData: LocalDate, proprietarioId: String? = null): Long {
        val conta = contaRepositorio.obterPorId(contaId)
            ?.takeIf { proprietarioId == null || it.proprietarioId == proprietarioId } ?: return 0L
        return Math.addExact(conta.saldoInicial, lancamentoRepositorio.somarMovimentacaoConta(
            contaId, StatusLancamento.EFETIVADO, ateData, conta.proprietarioId
        ))
    }

    suspend fun contaExiste(contaId: String): Boolean = contaRepositorio.obterPorId(contaId) != null

    /**
     * Calcula o saldo previsto de uma conta até determinada data (Quadro 9).
     * Saldo previsto = saldo atual + previstos da conta até a data.
     */
    suspend fun calcularSaldoPrevisto(contaId: String, ateData: LocalDate, proprietarioId: String? = null): Long {
        val conta = contaRepositorio.obterPorId(contaId)
            ?.takeIf { proprietarioId == null || it.proprietarioId == proprietarioId } ?: return 0L
        val saldoAtual = calcularSaldoAtual(contaId, conta.proprietarioId)
        return Math.addExact(saldoAtual, lancamentoRepositorio.somarMovimentacaoConta(
            contaId, StatusLancamento.PREVISTO, ateData, conta.proprietarioId
        ))
    }

    /**
     * Calcula o resumo geral do mês para a tela de Início (RF-02, RF-22, Quadro 9).
     * Filtra estritamente pelo proprietarioId ativo se informado.
     */
    suspend fun calcularResumoGeral(
        mesAno: YearMonth = YearMonth.now(),
        proprietarioId: String? = null
    ): ResumoGeral {
        val todasContas = contaRepositorio.obterTodas(incluirArquivadas = true)
        val contas = if (proprietarioId != null) {
            todasContas.filter { it.proprietarioId == proprietarioId }
        } else {
            todasContas
        }
        val dataFimMes = mesAno.atEndOfMonth()

        val aportes = metas?.let { repo ->
            repo.obterTodas(false).filter { proprietarioId == null || it.proprietarioId == proprietarioId }
                .flatMap { repo.obterAportes(it.id) }
        }.orEmpty()
        val reservadoPorConta = aportes.filter { it.contaReservaId != null }
            .groupingBy { it.contaReservaId }.fold(0L) { total, item -> Math.addExact(total, item.valor) }

        val resumoContas = contas.map { c ->
            val atual = calcularSaldoAtual(c.id, c.proprietarioId)
            val previsto = calcularSaldoPrevisto(c.id, dataFimMes, c.proprietarioId)
            ResumoConta(c, atual, previsto, reservadoPorConta[c.id] ?: 0L)
        }

        // Saldo total = soma dos saldos atuais do integrante ativo
        val saldoTotal = resumoContas.sumOf { it.saldoAtual }

        // Lançamentos efetivados do mês
        val lancamentosDoMes = lancamentoRepositorio.obterPorMes(mesAno, incluirExcluidos = false)
            .filter { it.situacao == StatusLancamento.EFETIVADO }
            .filter { l ->
                if (proprietarioId == null) true
                else l.proprietarioId == proprietarioId
            }

        val receitasMes = lancamentosDoMes.sumOf { it.receitaElegivel() }
        val despesasMes = lancamentosDoMes.sumOf { it.despesaCompetencia() }
        val saidasCaixa = lancamentosDoMes.sumOf { it.saidaElegivelCaixa() }
        val resultadoMes = receitasMes - despesasMes
        val taxaPoupanca = if (receitasMes > 0) (receitasMes - saidasCaixa).toDouble() * 100.0 / receitasMes else null

        return ResumoGeral(
            saldoTotalContas = saldoTotal,
            receitasMes = receitasMes,
            despesasMes = despesasMes,
            resultadoMes = resultadoMes,
            taxaPoupanca = taxaPoupanca,
            saidasCaixaMes = saidasCaixa,
            contas = resumoContas
        )
    }
}
