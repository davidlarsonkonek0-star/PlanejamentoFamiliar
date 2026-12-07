package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate

class RetificarFaturaUseCase(
    private val lancamentos: LancamentoRepositorio,
    private val faturas: FaturaRepositorio,
    private val auditoria: AuditoriaRepositorio,
    private val transacao: Transacao
) {
    suspend fun executar(
        compraId: String, valor: Long, estorno: Boolean, motivo: String, data: LocalDate, chave: String
    ): Lancamento = transacao.executar {
        val tipo = if (estorno) TipoLancamento.ESTORNO_CARTAO else TipoLancamento.AJUSTE_CARTAO
        lancamentos.obterPorChaveIdempotencia(chave)?.let {
            require(it.tipo == tipo && it.vinculoId == compraId) { "Chave de operação em uso." }
            return@executar it
        }
        val compra = requireNotNull(lancamentos.obterPorId(compraId)?.takeIf {
            !it.excluido && it.tipo == TipoLancamento.DESPESA && it.cartaoId != null
        }) { "Compra de cartão indisponível." }
        val fatura = requireNotNull(compra.faturaId?.let { faturas.obterPorId(it) }) { "Fatura indisponível." }
        require(motivo.isNotBlank() && valor > 0) { "Informe valor e motivo." }
        require(data <= LocalDate.now() && (data >= compra.data || fatura.dataFechamento < data)) {
            "Informe a data do evento, respeitando a compra ou o fechamento."
        }
        require(estorno || (fatura.dataFechamento < data && fatura.dataFechamento < LocalDate.now())) {
            "Acréscimos por retificação só são lançados após o fechamento."
        }
        val eventos = lancamentos.obterVinculados(compra.id).filterNot { it.excluido }
        val liquido = eventos.fold(compra.valor) { saldo, evento -> Math.addExact(saldo, evento.principalFatura()) }
        require(!estorno || valor <= liquido) { "O estorno excede o valor líquido da compra." }
        if (!estorno) Math.addExact(liquido, valor)
        val evento = Lancamento(tipo = tipo, valor = valor, data = data, situacao = StatusLancamento.EFETIVADO,
            cartaoId = compra.cartaoId, faturaId = fatura.id, categoriaId = compra.categoriaId,
            descricao = motivo.trim(), chaveIdempotencia = chave, proprietarioId = compra.proprietarioId, vinculoId = compra.id)
        lancamentos.salvar(evento)
        atualizarStatusFatura(faturas, lancamentos, fatura.id)
        auditoria.registrar(EventoAuditoria(entidade = "Fatura", entidadeId = fatura.id, operacao = tipo.name,
            depois = "compra=${compra.id}, evento=${evento.id}, valor=$valor, motivo=${motivo.trim()}",
            proprietarioId = compra.proprietarioId))
        evento
    }
}
