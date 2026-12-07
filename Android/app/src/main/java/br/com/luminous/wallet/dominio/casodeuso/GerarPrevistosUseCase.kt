package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

class GerarPrevistosUseCase(
    private val recorrenciaRepositorio: RecorrenciaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val cartaoRepositorio: CartaoRepositorio,
    private val faturaRepositorio: FaturaRepositorio,
    private val transacao: Transacao
) {
    /**
     * RN-10: Gera lançamentos previstos a partir das recorrências ativas até 12 meses à frente.
     * Operação estritamente idempotente: nunca cria dois lançamentos para a mesma recorrência na mesma data.
     * Se o dia não existir no mês (ex: 31 de fevereiro), usa o último dia do mês.
     */
    suspend fun executar(dataBase: LocalDate = LocalDate.now()): Int = transacao.executar {
        val recorrenciasAtivas = recorrenciaRepositorio.obterTodas(apenasAtivas = true)
        val dataLimite = dataBase.plusMonths(12)
        var gerados = 0

        for (rec in recorrenciasAtivas) {
            val lancamentosExistentes = lancamentoRepositorio.obterPorRecorrencia(rec.id)
            val datasJaExistentes = lancamentosExistentes.map { it.data }.toSet()

            var dataCursor = rec.dataInicio

            // Avançar caso a data de início seja muito antiga, mas preservando o ciclo
            while (!dataCursor.isAfter(dataLimite)) {
                if (rec.dataFim != null && dataCursor.isAfter(rec.dataFim)) {
                    break
                }

                if (dataCursor >= dataBase && !datasJaExistentes.contains(dataCursor)) {
                    val chave = "REC_${rec.id}_${dataCursor}"
                    if (lancamentoRepositorio.obterPorChaveIdempotencia(chave) == null) {
                        var faturaId: String? = null
                        if (rec.cartaoId != null) {
                            val cartao = requireNotNull(cartaoRepositorio.obterPorId(rec.cartaoId)) { "Cartão da recorrência não encontrado." }
                            require(rec.tipo == TipoLancamento.DESPESA) { "Recorrência no cartão deve ser despesa." }
                            val (mes, fechamento, vencimento) = DataUtils.calcularCicloFatura(dataCursor, cartao.diaFechamento, cartao.diaVencimento)
                            val fatura = faturaRepositorio.obterPorCartaoEMes(cartao.id, mes) ?: Fatura(
                                cartaoId = cartao.id, mesReferencia = mes, dataFechamento = fechamento,
                                dataVencimento = vencimento, proprietarioId = rec.proprietarioId
                            ).also { faturaRepositorio.salvar(it) }
                            faturaId = fatura.id
                        }
                        val lancamento = Lancamento(
                            tipo = rec.tipo,
                            valor = rec.valor,
                            data = dataCursor,
                            situacao = StatusLancamento.PREVISTO,
                            contaId = rec.contaId,
                            cartaoId = rec.cartaoId,
                            faturaId = faturaId,
                            categoriaId = rec.categoriaId,
                            recorrenciaId = rec.id,
                            descricao = rec.descricao,
                            chaveIdempotencia = chave,
                            proprietarioId = rec.proprietarioId
                        )
                        lancamentoRepositorio.salvar(lancamento)
                        gerados++
                    }
                }

                // Próxima ocorrência conforme frequência
                dataCursor = when (rec.frequencia) {
                    Frequencia.SEMANAL -> dataCursor.plusWeeks(1)
                    Frequencia.MENSAL -> {
                        val proxMes = YearMonth.from(dataCursor).plusMonths(1)
                        DataUtils.ajustarDiaParaMes(proxMes, rec.dataInicio.dayOfMonth)
                    }
                    Frequencia.ANUAL -> {
                        val proxAno = dataCursor.year + 1
                        val mesAno = YearMonth.of(proxAno, rec.dataInicio.month)
                        DataUtils.ajustarDiaParaMes(mesAno, rec.dataInicio.dayOfMonth)
                    }
                }
            }
        }
        gerados
    }
}

