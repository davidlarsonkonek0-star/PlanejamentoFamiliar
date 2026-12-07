package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

internal fun Lancamento.receitaElegivel(): Long =
    if (tipo == TipoLancamento.RECEITA && !ajusteSaldo) valor else 0L

internal fun Lancamento.despesaCompetencia(): Long =
    (when {
        ajusteSaldo -> 0L
        tipo == TipoLancamento.PAGAMENTO_COMPROMISSO -> valor
        else -> principalFatura()
    }) + encargos

internal fun Lancamento.saidaElegivelCaixa(): Long =
    (if ((tipo == TipoLancamento.DESPESA && cartaoId == null && !ajusteSaldo) ||
        tipo in setOf(TipoLancamento.PAGAMENTO_FATURA, TipoLancamento.PAGAMENTO_COMPROMISSO)) valor else 0L) + encargos

data class CategoriaGasto(
    val categoriaNome: String,
    val valorMesAtual: Long,
    val valorMesAnterior: Long,
    val diferenca: Long
)

data class PrevisaoMesFluxo(
    val mesAno: YearMonth,
    val receitasPrevistas: Long,
    val despesasPrevistas: Long,
    val saldoPrevisto: Long
)

data class HistoricoMes(
    val mes: YearMonth,
    val receitas: Long,
    val despesas: Long,
    val saldoEmContas: Long?,
    val despesasPorCategoria: List<Pair<String, Long>>
)

data class ProjecaoCaixa(
    val dias: Int, val data: LocalDate, val saldoAtual: Long, val entradas: Long, val saidas: Long
)

data class RelatorioCompleto(
    val mesAno: YearMonth,
    val receitas: Long,
    val despesas: Long,
    val resultado: Long,
    val taxaPoupanca: Double?,
    val saidasCaixa: Long,
    val gastosPorCategoria: List<CategoriaGasto>,
    val fluxoTresMeses: List<PrevisaoMesFluxo>,
    val historico: List<HistoricoMes> = emptyList(),
    val projecoes: List<ProjecaoCaixa> = emptyList()
)

enum class PeriodoRelatorio { MENSAL, TRIMESTRAL, ANUAL }

data class MesRelatorio(val mes: YearMonth, val receitas: Long, val despesas: Long, val saidasCaixa: Long)

data class RelatorioPeriodo(
    val meses: List<MesRelatorio>,
    val categorias: List<Pair<String, Long>>
) {
    val receitas get() = meses.sumOf { it.receitas }
    val despesas get() = meses.sumOf { it.despesas }
    val saidasCaixa get() = meses.sumOf { it.saidasCaixa }
}

class RelatoriosUseCase(
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val categoriaRepositorio: CategoriaRepositorio,
    private val contaRepositorio: ContaRepositorio? = null,
    private val calcularSaldos: CalcularSaldosUseCase? = null
) {
    suspend fun obterRelatorioCompleto(mesAno: YearMonth = YearMonth.now(), faturas: List<ResumoFatura> = emptyList()): RelatorioCompleto {
        val porMes = (2L downTo 0L).associate { mesesAtras ->
            val mes = mesAno.minusMonths(mesesAtras)
            mes to lancamentoRepositorio.obterPorMes(mes, incluirExcluidos = false)
                .filter { it.situacao == StatusLancamento.EFETIVADO }
        }
        val lancamentosAtual = porMes.getValue(mesAno)
        val lancamentosAnterior = porMes.getValue(mesAno.minusMonths(1))

        val receitas = lancamentosAtual.sumOf { it.receitaElegivel() }
        val despesas = lancamentosAtual.sumOf { it.despesaCompetencia() }
        val resultado = receitas - despesas
        val saidasCaixa = lancamentosAtual.sumOf { it.saidaElegivelCaixa() }
        val taxaPoupanca = if (receitas > 0) (receitas - saidasCaixa).toDouble() * 100.0 / receitas else null

        val categorias = categoriaRepositorio.obterTodas()
        val mapaCategorias = categorias.associateBy { it.id }

        val despesasAtual = lancamentosAtual.filter { it.despesaCompetencia() != 0L }.groupBy { it.categoriaId }
        val despesasAnterior = lancamentosAnterior.filter { it.despesaCompetencia() != 0L }.groupBy { it.categoriaId }
        val gastosPorCat = (despesasAtual.keys + despesasAnterior.keys)
            .map { catId ->
                val nome = mapaCategorias[catId]?.nome ?: "Outros"
                val valorAtual = despesasAtual[catId].orEmpty().sumOf { it.despesaCompetencia() }
                val valorAnterior = despesasAnterior[catId].orEmpty().sumOf { it.despesaCompetencia() }
                CategoriaGasto(
                    categoriaNome = nome,
                    valorMesAtual = valorAtual,
                    valorMesAnterior = valorAnterior,
                    diferenca = valorAtual - valorAnterior
                )
            }
            .sortedByDescending { it.valorMesAtual }

        // RF-24: Fluxo de caixa previsto dos próximos 3 meses
        val fluxo = mutableListOf<PrevisaoMesFluxo>()
        var cursorMes = mesAno.plusMonths(1)
        for (i in 0 until 3) {
            val lancamentosPrev = lancamentoRepositorio.obterPorMes(cursorMes, incluirExcluidos = false)
                .filter { it.situacao == StatusLancamento.PREVISTO }
            val rec = lancamentosPrev.sumOf { it.receitaElegivel() }
            val desp = lancamentosPrev.sumOf { item ->
                if (item.ehCompromisso()) item.valorAindaPrevisto(lancamentoRepositorio) else item.despesaCompetencia()
            }
            fluxo.add(
                PrevisaoMesFluxo(
                    mesAno = cursorMes,
                    receitasPrevistas = rec,
                    despesasPrevistas = desp,
                    saldoPrevisto = rec - desp
                )
            )
            cursorMes = cursorMes.plusMonths(1)
        }

        val contas = contaRepositorio?.obterTodas(incluirArquivadas = true).orEmpty()
        val historico = porMes.map { (mes, lancamentos) ->
            val despesasDoMes = lancamentos.filter { it.despesaCompetencia() != 0L }
            HistoricoMes(
                mes = mes,
                receitas = lancamentos.sumOf { it.receitaElegivel() },
                despesas = despesasDoMes.sumOf { it.despesaCompetencia() },
                saldoEmContas = calcularSaldos?.let { saldos ->
                    contas.sumOf { saldos.calcularSaldoEm(it.id, mes.atEndOfMonth(), it.proprietarioId) }
                },
                despesasPorCategoria = despesasDoMes.groupingBy { mapaCategorias[it.categoriaId]?.nome ?: "Outros" }
                    .fold(0L) { acumulado, item -> acumulado + item.despesaCompetencia() }
                    .toList().sortedByDescending { it.second }
            )
        }

        return RelatorioCompleto(
            mesAno = mesAno,
            receitas = receitas,
            despesas = despesas,
            resultado = resultado,
            taxaPoupanca = taxaPoupanca,
            saidasCaixa = saidasCaixa,
            gastosPorCategoria = gastosPorCat,
            fluxoTresMeses = fluxo,
            historico = historico,
            projecoes = projetarCaixa(contas, faturas)
        )
    }

    private suspend fun projetarCaixa(contas: List<Conta>, faturas: List<ResumoFatura>): List<ProjecaoCaixa> {
        val saldos = calcularSaldos ?: return emptyList()
        val hoje = LocalDate.now()
        val ate = hoje.plusDays(90)
        val todos = lancamentoRepositorio.obterTodos(false)
        val pagos = todos.filter { it.ehPagamentoCompromisso() }.groupBy { it.vinculoId }
        val previstos = todos.filter { it.situacao == StatusLancamento.PREVISTO && it.data <= ate }
        val saldoAtual = contas.sumOf { saldos.calcularSaldoAtual(it.id, it.proprietarioId) }
        return listOf(30, 60, 90).map { dias ->
            val fim = hoje.plusDays(dias.toLong())
            val pendentes = previstos.filter { it.data <= fim && it.tipo != TipoLancamento.PAGAMENTO_FATURA }
            ProjecaoCaixa(dias, fim, saldoAtual, pendentes.sumOf { it.receitaElegivel() },
                pendentes.sumOf { item ->
                    if (item.ehCompromisso()) (item.valor - pagos[item.id].orEmpty().sumOf { it.valor }).coerceAtLeast(0L)
                    else item.saidaElegivelCaixa()
                } +
                    faturas.filter { it.fatura.dataVencimento <= fim }.sumOf { it.restante })
        }
    }

    suspend fun relatorioPeriodo(
        referencia: YearMonth, periodo: PeriodoRelatorio, contaId: String? = null, categoriaId: String? = null
    ): RelatorioPeriodo {
        val (inicio, quantidade) = when (periodo) {
            PeriodoRelatorio.MENSAL -> referencia to 1
            PeriodoRelatorio.TRIMESTRAL -> referencia.withMonth(((referencia.monthValue - 1) / 3) * 3 + 1) to 3
            PeriodoRelatorio.ANUAL -> referencia.withMonth(1) to 12
        }
        val categorias = categoriaRepositorio.obterTodas(true).associateBy { it.id }
        val gastos = mutableMapOf<String, Long>()
        val meses = (0 until quantidade).map { indice ->
            val mes = inicio.plusMonths(indice.toLong())
            val itens = lancamentoRepositorio.obterPorMes(mes, false).filter {
                it.situacao == StatusLancamento.EFETIVADO &&
                    (contaId == null || it.contaId == contaId || it.contaDestinoId == contaId) &&
                    (categoriaId == null || it.categoriaId == categoriaId)
            }
            itens.forEach { item ->
                val despesa = item.despesaCompetencia()
                if (despesa != 0L) {
                    val nome = categorias[item.categoriaId]?.nome ?: "Sem categoria"
                    gastos[nome] = Math.addExact(gastos[nome] ?: 0L, despesa)
                }
            }
            MesRelatorio(mes, itens.sumOf { it.receitaElegivel() }, itens.sumOf { it.despesaCompetencia() },
                itens.sumOf { it.saidaElegivelCaixa() })
        }
        return RelatorioPeriodo(meses, gastos.toList().sortedByDescending { it.second })
    }

    suspend fun exportarCsv(inicio: LocalDate, fim: LocalDate): String {
        require(fim >= inicio) { "A data final deve ser igual ou posterior à data inicial." }
        fun campo(texto: String): String = "\"" + texto.replace("\"", "\"\"") + "\""
        val todos = lancamentoRepositorio.obterTodos(incluirExcluidos = false)
            .filter { !it.data.isBefore(inicio) && !it.data.isAfter(fim) }
            .sortedBy { it.data }

        val categorias = categoriaRepositorio.obterTodas().associateBy { it.id }

        val sb = StringBuilder()
        sb.append("Data;Tipo;Descricao;Categoria;Valor (R$);Situacao;Encargos (R$)\n")

        for (item in todos) {
            val catNome = item.categoriaId?.let { categorias[it]?.nome } ?: ""
            val valorFormatado = MoedaUtils.formatarMoeda(item.valor)
            val tipo = if (item.ajusteSaldo) "AJUSTE_SALDO" else item.tipo.name
            val linha = listOf(DataUtils.formatarData(item.data), tipo, item.descricao.orEmpty(), catNome,
                valorFormatado, item.situacao.name, MoedaUtils.formatarMoeda(item.encargos)).joinToString(";") { campo(it) } + "\n"
            sb.append(linha)
        }
        return sb.toString()
    }
}

