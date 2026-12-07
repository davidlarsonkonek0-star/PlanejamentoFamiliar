package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

class EditarLancamentoUseCase(
    private val lancamentos: LancamentoRepositorio,
    private val contas: ContaRepositorio,
    private val categorias: CategoriaRepositorio,
    private val cartoes: CartaoRepositorio,
    private val faturas: FaturaRepositorio,
    private val auditoria: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val metas: MetaRepositorio? = null
) {
    suspend fun executar(
        id: String, valor: Long, data: LocalDate, situacao: StatusLancamento,
        contaId: String?, cartaoId: String?, categoriaId: String?, descricao: String?,
        contaDestinoId: String? = null, taxa: Long? = null
    ): Result<Lancamento> = alterar(id, valor, data, situacao, contaId, cartaoId, categoriaId, descricao, contaDestinoId, taxa = taxa)

    suspend fun editarParcelaFutura(id: String, valor: Long, data: LocalDate): Result<Lancamento> =
        transacao.executar operacao@{
            val parcela = lancamentos.obterPorId(id) ?: return@operacao falha("Parcela não encontrada.")
            if (!parcela.futuraPendente() || data <= LocalDate.now()) {
                return@operacao falha("Selecione uma parcela prevista e uma data futura.")
            }
            alterar(id, valor, data, parcela.situacao, parcela.contaId, parcela.cartaoId,
                parcela.categoriaId, parcela.descricao, null, editarParcela = true)
        }

    private suspend fun alterar(
        id: String, valor: Long, data: LocalDate, situacao: StatusLancamento,
        contaId: String?, cartaoId: String?, categoriaId: String?, descricao: String?,
        contaDestinoId: String?, editarParcela: Boolean = false, taxa: Long? = null
    ): Result<Lancamento> = transacao.executar operacao@{
        val antes = lancamentos.obterPorId(id) ?: return@operacao falha("Lançamento não encontrado.")
        if (metas?.obterAportePorLancamento(id) != null) return@operacao falha("A transferência pertence a um aporte.")
        if (antes.excluido) return@operacao falha("Restaure o lançamento antes de editar.")
        if (antes.ajusteSaldo || antes.tipo.eventoVinculado || antes.tipo == TipoLancamento.PAGAMENTO_FATURA || (!editarParcela && antes.planoParcelasId != null) ||
            antes.recorrenciaId != null) {
            return@operacao falha("A edição deste tipo de movimentação ainda não está disponível no piloto.")
        }
        if (lancamentos.obterVinculados(id).isNotEmpty()) return@operacao falha("O lançamento tem histórico vinculado.")
        if (antes.faturaId?.let { faturas.obterPorId(it)?.fechadaHoje() } == true) {
            return@operacao falha("A fatura fechou. Use uma retificação vinculada.")
        }
        if (valor <= 0) return@operacao falha("Informe um valor maior que zero.")
        if (situacao == StatusLancamento.EFETIVADO && data > LocalDate.now()) {
            return@operacao falha("Data futura deve permanecer como Previsto.")
        }
        suspend fun contaValida(conta: String?, antiga: String?): Boolean {
            val encontrada = conta?.let { contas.obterPorId(it) } ?: return false
            return !encontrada.arquivada || encontrada.id == antiga
        }
        if (antes.tipo == TipoLancamento.TRANSFERENCIA) {
            if (cartaoId != null || contaId == contaDestinoId || !contaValida(contaId, antes.contaId) ||
                !contaValida(contaDestinoId, antes.contaDestinoId)) return@operacao falha("Selecione duas contas diferentes e válidas.")
        } else {
            if ((contaId == null) == (cartaoId == null) || (antes.tipo == TipoLancamento.RECEITA && cartaoId != null)) {
                return@operacao falha("Selecione uma origem válida para este lançamento.")
            }
            if (contaId != null && !contaValida(contaId, antes.contaId)) return@operacao falha("Conta não encontrada ou arquivada.")
            if (categoriaId != null) {
                val categoria = categorias.obterPorId(categoriaId)
                val tipo = if (antes.tipo == TipoLancamento.RECEITA) TipoCategoria.RECEITA else TipoCategoria.DESPESA
                if (categoria == null || categoria.tipo != tipo || (categoria.arquivada && categoria.id != antes.categoriaId)) {
                    return@operacao falha("Selecione uma categoria válida para este lançamento.")
                }
            }
        }
        var novaFatura: Fatura? = null
        val faturaId = if (cartaoId != null) {
            val cartao = cartoes.obterPorId(cartaoId) ?: return@operacao falha("Cartão não encontrado.")
            if (cartao.arquivado && cartao.id != antes.cartaoId) return@operacao falha("Cartão arquivado.")
            val (mes, fechamento, vencimento) = if (editarParcela) {
                DataUtils.calcularCicloPorVencimento(YearMonth.from(data), cartao.diaFechamento, cartao.diaVencimento)
            } else DataUtils.calcularCicloFatura(data, cartao.diaFechamento, cartao.diaVencimento)
            val anterior = antes.faturaId?.let { faturas.obterPorId(it) }
            val existente = anterior?.takeIf { editarParcela && it.cartaoId == cartao.id && it.dataVencimento == data }
                ?: faturas.obterPorCartaoEMes(cartao.id, mes)
            val esperado = existente?.dataVencimento ?: vencimento
            if (editarParcela && data != esperado) {
                return@operacao falha("O vencimento do cartão nesse mês é ${DataUtils.formatarData(esperado)}.")
            }
            if (existente?.fechadaHoje() == true) return@operacao falha("A fatura de destino já está fechada.")
            (existente ?: Fatura(cartaoId = cartao.id,
                mesReferencia = mes, dataFechamento = fechamento, dataVencimento = vencimento,
                proprietarioId = antes.proprietarioId).also { novaFatura = it }).id
        } else null
        val encargos = if (antes.tipo == TipoLancamento.TRANSFERENCIA) taxa ?: antes.encargos else 0L
        if (encargos < 0 || encargos > Long.MAX_VALUE - valor) return@operacao falha("Informe uma taxa válida.")
        val depois = antes.copy(valor = valor, encargos = encargos, data = data, situacao = situacao, contaId = contaId,
            contaDestinoId = if (antes.tipo == TipoLancamento.TRANSFERENCIA) contaDestinoId else null,
            cartaoId = cartaoId, faturaId = faturaId,
            categoriaId = if (antes.tipo == TipoLancamento.TRANSFERENCIA) null else categoriaId,
            descricao = descricao?.trim()?.ifEmpty { null })
        if (antes == depois) return@operacao Result.success(antes)
        // Verifica também a fatura antiga antes de mover ou reduzir uma compra já paga.
        val afetadas = listOfNotNull(antes.faturaId, depois.faturaId).toSet()
        for (afetada in afetadas) {
            val itens = lancamentos.obterPorFatura(afetada).filter { it.id != id && !it.excluido } +
                listOfNotNull(depois.takeIf { it.faturaId == afetada })
            val total = itens.sumOf { it.principalFatura() }
            val pago = itens.sumOf { it.principalPagoFatura() }
            if (editarParcela && pago > 0) return@operacao falha("A fatura tem pagamento registrado.")
            if (pago > total) return@operacao falha("A alteração deixaria pagamentos acima do total da fatura. Revise os pagamentos primeiro.")
        }
        novaFatura?.let { faturas.salvar(it) }
        lancamentos.salvar(depois)
        afetadas.forEach { atualizarStatusFatura(faturas, lancamentos, it) }
        auditoria.registrar(EventoAuditoria(entidade = "Lancamento", entidadeId = id, operacao = "EDICAO",
            antes = antes.toString(), depois = depois.toString(), proprietarioId = antes.proprietarioId))
        Result.success(depois)
    }

    private fun falha(mensagem: String): Result<Lancamento> = Result.failure(IllegalArgumentException(mensagem))
}
