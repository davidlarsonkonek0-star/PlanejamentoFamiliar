package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate

data class ResumoCompromisso(val compromisso: Lancamento, val pagamentos: List<Lancamento>) {
    val principalPago = pagamentos.sumOf { it.valor }
    val saldoAberto = if (compromisso.excluido) 0L else (compromisso.valor - principalPago).coerceAtLeast(0L)
}

internal fun Lancamento.ehCompromisso(): Boolean =
    tipo == TipoLancamento.DESPESA && situacao == StatusLancamento.PREVISTO && contaId != null &&
        cartaoId == null && !ajusteSaldo

internal fun Lancamento.ehPagamentoCompromisso(): Boolean =
    tipo == TipoLancamento.PAGAMENTO_COMPROMISSO && !excluido && situacao == StatusLancamento.EFETIVADO

internal suspend fun Lancamento.valorAindaPrevisto(repositorio: LancamentoRepositorio): Long =
    if (ehCompromisso()) (valor - repositorio.obterVinculados(id).filter { it.ehPagamentoCompromisso() }
        .sumOf { it.valor }).coerceAtLeast(0L) else valor

class CompromissosUseCase(
    private val lancamentos: LancamentoRepositorio,
    private val contas: ContaRepositorio,
    private val auditoria: AuditoriaRepositorio,
    private val transacao: Transacao
) {
    fun listar(todos: List<Lancamento>): List<ResumoCompromisso> {
        val pagamentos = todos.filter { it.ehPagamentoCompromisso() }.groupBy { it.vinculoId }
        return todos.filter { it.ehCompromisso() && (!it.excluido || it.id in pagamentos) }
            .map { ResumoCompromisso(it, pagamentos[it.id].orEmpty().sortedBy { p -> p.data }) }
            .sortedWith(compareBy<ResumoCompromisso> { it.saldoAberto == 0L }.thenBy { it.compromisso.data })
    }

    suspend fun pagar(
        id: String, conta: String, principal: Long, encargos: Long, data: LocalDate, chave: String
    ): Lancamento = transacao.executar {
        lancamentos.obterPorChaveIdempotencia(chave)?.let {
            require(it.tipo == TipoLancamento.PAGAMENTO_COMPROMISSO && it.vinculoId == id) { "Chave de operação em uso." }
            return@executar it
        }
        val compromisso = obterAberto(id)
        require(contas.obterPorId(conta)?.arquivada == false) { "Selecione uma conta ativa." }
        require(data <= LocalDate.now()) { "Informe a data em que o pagamento foi realizado." }
        require(principal > 0 && principal <= compromisso.valorAindaPrevisto(lancamentos)) {
            "Informe um principal positivo até o saldo em aberto."
        }
        require(encargos >= 0 && encargos <= Long.MAX_VALUE - principal) { "Informe encargos válidos." }
        val pagamento = Lancamento(tipo = TipoLancamento.PAGAMENTO_COMPROMISSO, valor = principal,
            data = data, situacao = StatusLancamento.EFETIVADO, contaId = conta, categoriaId = compromisso.categoriaId,
            descricao = compromisso.descricao ?: "Pagamento de compromisso", chaveIdempotencia = chave,
            proprietarioId = compromisso.proprietarioId, encargos = encargos, vinculoId = id)
        lancamentos.salvar(pagamento)
        auditoria.registrar(EventoAuditoria(entidade = "Lancamento", entidadeId = id, operacao = "PAGAMENTO_COMPROMISSO",
            depois = "pagamento=${pagamento.id}, principal=$principal, encargos=$encargos, data=$data",
            proprietarioId = compromisso.proprietarioId))
        pagamento
    }

    suspend fun cancelar(id: String, motivo: String) = transacao.executar {
        require(motivo.isNotBlank()) { "Informe o motivo do cancelamento." }
        val compromisso = obterAberto(id)
        val restante = compromisso.valorAindaPrevisto(lancamentos)
        require(restante > 0) { "O compromisso já foi quitado." }
        lancamentos.marcarExcluido(id, true)
        auditoria.registrar(EventoAuditoria(entidade = "Lancamento", entidadeId = id, operacao = "CANCELAMENTO_COMPROMISSO",
            depois = "saldoCancelado=$restante, motivo=${motivo.trim()}", proprietarioId = compromisso.proprietarioId))
    }

    private suspend fun obterAberto(id: String): Lancamento =
        requireNotNull(lancamentos.obterPorId(id)?.takeIf { it.ehCompromisso() && !it.excluido }) {
            "Compromisso indisponível."
        }
}
