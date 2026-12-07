package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate
import java.time.YearMonth

data class ItemOrcamento(
    val orcamento: Orcamento,
    val categoria: Categoria,
    val gastoEfetivado: Long,
    val gastoPrevisto: Long,
    val gastoTotal: Long,
    val limite: Long,
    val percentualUso: Double, // 0..100+
    val alerta80: Boolean,
    val ultrapassado: Boolean
)

class GerenciarOrcamentoUseCase(
    private val orcamentoRepositorio: OrcamentoRepositorio,
    private val categoriaRepositorio: CategoriaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio
) {
    /**
     * RN-16: Gasto no mês é a soma de despesas efetivadas e previstas da categoria no mês.
     * Alerta visual a partir de 80% e ultrapassado acima de 100%.
     */
    suspend fun obterResumo(mesAno: YearMonth = YearMonth.now()): List<ItemOrcamento> {
        val orcamentos = orcamentoRepositorio.obterPorMes(mesAno)
        val lancamentosDoMes = lancamentoRepositorio.obterPorMes(mesAno, incluirExcluidos = false)
            .filter { it.despesaCompetencia() != 0L }

        val itens = mutableListOf<ItemOrcamento>()

        for (orc in orcamentos) {
            val categoria = categoriaRepositorio.obterPorId(orc.categoriaId) ?: continue
            val despesasCat = lancamentosDoMes.filter { it.categoriaId == orc.categoriaId }

            val efetivadas = despesasCat.filter { it.situacao == StatusLancamento.EFETIVADO }.sumOf { it.despesaCompetencia() }
            val previstas = despesasCat.filter { it.situacao == StatusLancamento.PREVISTO }.sumOf { it.valorAindaPrevisto(lancamentoRepositorio) }
            val total = efetivadas + previstas

            val pctBruto = if (orc.limite > 0) (total.toDouble() / orc.limite.toDouble()) * 100.0 else 0.0
            val pct = kotlin.math.floor(pctBruto + 0.5)
            val alerta = pctBruto >= 80.0
            val ultrapassou = total > orc.limite

            itens.add(
                ItemOrcamento(
                    orcamento = orc,
                    categoria = categoria,
                    gastoEfetivado = efetivadas,
                    gastoPrevisto = previstas,
                    gastoTotal = total,
                    limite = orc.limite,
                    percentualUso = pct,
                    alerta80 = alerta,
                    ultrapassado = ultrapassou
                )
            )
        }
        return itens
    }

    suspend fun definirLimite(mesAno: YearMonth, categoriaId: String, limite: Long) {
        require(limite > 0) { "O limite deve ser maior que zero." }
        val categoria = requireNotNull(categoriaRepositorio.obterPorId(categoriaId)) { "Categoria não encontrada." }
        require(categoria.tipo == TipoCategoria.DESPESA && !categoria.arquivada &&
            !categoria.nome.equals("Ajuste de saldo", ignoreCase = true)) { "Selecione uma categoria de despesa ativa." }
        val existente = orcamentoRepositorio.obterPorMesECategoria(mesAno, categoriaId)
        if (existente != null) {
            orcamentoRepositorio.salvar(existente.copy(limite = limite))
        } else {
            orcamentoRepositorio.salvar(
                Orcamento(
                    mesReferencia = mesAno,
                    categoriaId = categoriaId,
                    limite = limite
                )
            )
        }
    }

    suspend fun copiarMesAnterior(mesAtual: YearMonth): Int {
        val mesAnterior = mesAtual.minusMonths(1)
        val orcamentosAnteriores = orcamentoRepositorio.obterPorMes(mesAnterior)
        val categoriasExistentes = orcamentoRepositorio.obterPorMes(mesAtual).map { it.categoriaId }.toSet()
        val novos = orcamentosAnteriores.filter { it.categoriaId !in categoriasExistentes }.map {
            Orcamento(
                mesReferencia = mesAtual,
                categoriaId = it.categoriaId,
                limite = it.limite
            )
        }
        orcamentoRepositorio.salvarVarios(novos)
        return novos.size
    }
}

data class ItemMeta(
    val meta: Meta,
    val valorAlvo: Long,
    val valorAportado: Long,
    val progressoPercentual: Double, // 0..100
    val mesesRestantes: Int?,
    val valorMensalSugerido: Long?
)

class GerenciarMetasUseCase(
    private val metaRepositorio: MetaRepositorio,
    private val contas: ContaRepositorio? = null,
    private val transferir: TransferirUseCase? = null,
    private val transacao: Transacao? = null
) {
    /**
     * RN-17 e Quadro 9:
     * Progresso = aportes / alvo (limitado a 100%).
     * Valor mensal sugerido = (alvo - aportes) / mesesRestantes (arredondado para cima em centavos).
     */
    suspend fun obterResumoMetas(): List<ItemMeta> {
        val metas = metaRepositorio.obterTodas(incluirArquivadas = false)
        val mesAtual = YearMonth.now()

        return metas.map { m ->
            val aportes = metaRepositorio.obterAportes(m.id).sumOf { it.valor }
            val pctBruto = if (m.valorAlvo > 0) {
                ((aportes.toDouble() / m.valorAlvo.toDouble()) * 100.0)
            } else {
                0.0
            }
            val pct = kotlin.math.floor(pctBruto + 0.5).coerceIn(0.0, 100.0)

            var mesesRestantes: Int? = null
            var sugeridoMensal: Long? = null

            if (m.prazo != null) {
                val mesPrazo = YearMonth.from(m.prazo)
                val diffMeses = (mesPrazo.year - mesAtual.year) * 12 + (mesPrazo.monthValue - mesAtual.monthValue) + 1
                val meses = diffMeses.coerceAtLeast(1)
                mesesRestantes = meses

                val restante = (m.valorAlvo - aportes).coerceAtLeast(0L)
                sugeridoMensal = if (restante > 0 && meses > 0) {
                    // Arredondamento para cima em centavos
                    restante / meses + if (restante % meses == 0L) 0L else 1L
                } else {
                    0L
                }
            }

            ItemMeta(
                meta = m,
                valorAlvo = m.valorAlvo,
                valorAportado = aportes,
                progressoPercentual = pct,
                mesesRestantes = mesesRestantes,
                valorMensalSugerido = sugeridoMensal
            )
        }
    }

    suspend fun salvarMeta(nome: String, valorAlvo: Long, prazo: LocalDate?): Meta {
        require(nome.isNotBlank() && valorAlvo > 0) { "Informe um nome e um valor alvo maior que zero." }
        val meta = Meta(nome = nome.trim(), valorAlvo = valorAlvo, prazo = prazo)
        metaRepositorio.salvar(meta)
        return meta
    }

    suspend fun editarMeta(id: String, nome: String, valorAlvo: Long, prazo: LocalDate?): Meta {
        require(nome.isNotBlank() && valorAlvo > 0) { "Informe um nome e um valor alvo maior que zero." }
        val antes = requireNotNull(metaRepositorio.obterPorId(id)) { "Meta não encontrada." }
        require(!antes.arquivada) { "Reative a meta antes de editar." }
        return antes.copy(nome = nome.trim(), valorAlvo = valorAlvo, prazo = prazo).also { metaRepositorio.salvar(it) }
    }

    suspend fun registrarAporte(
        metaId: String, valor: Long, data: LocalDate = LocalDate.now(),
        contaReservaId: String? = null, contaOrigemId: String? = null, chave: String? = null
    ): AporteMeta {
        if (contaReservaId != null || contaOrigemId != null) {
            return requireNotNull(transacao).executar {
                salvarAporte(metaId, valor, data, contaReservaId, contaOrigemId, chave)
            }
        }
        return salvarAporte(metaId, valor, data, null, null, chave)
    }

    private suspend fun salvarAporte(
        metaId: String, valor: Long, data: LocalDate, contaReservaId: String?, contaOrigemId: String?, chave: String?
    ): AporteMeta {
        require(valor > 0) { "O aporte deve ser maior que zero." }
        val meta = requireNotNull(metaRepositorio.obterPorId(metaId)) { "Meta não encontrada." }
        require(!meta.arquivada) { "Não é possível aportar em uma meta arquivada." }
        chave?.let { id -> metaRepositorio.obterAportes(metaId).firstOrNull { it.id == id } }?.let { return it }
        if (contaReservaId != null) {
            require(contas?.obterPorId(contaReservaId)?.arquivada == false) { "Selecione uma conta de reserva ativa." }
        }
        val movimento = contaOrigemId?.let {
            requireNotNull(transferir).executar(it, requireNotNull(contaReservaId), valor, data,
                "Aporte para ${meta.nome}", chave?.let { id -> "aporte:$id" }, StatusLancamento.EFETIVADO).getOrThrow()
        }
        val aporte = AporteMeta(id = chave ?: java.util.UUID.randomUUID().toString(), metaId = metaId, valor = valor, data = data,
            lancamentoOrigemId = movimento?.id, proprietarioId = meta.proprietarioId, contaReservaId = contaReservaId)
        metaRepositorio.salvarAporte(aporte)
        return aporte
    }
}
