package br.com.luminous.wallet

import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.YearMonth
import java.time.LocalDate

class FakeContaRepositorio : ContaRepositorio {
    val contas = mutableMapOf<String, Conta>()

    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Conta> =
        contas.values.filter { incluirArquivadas || !it.arquivada }

    override suspend fun obterPorId(id: String): Conta? = contas[id]

    override suspend fun salvar(conta: Conta) {
        contas[conta.id] = conta
    }

    override suspend fun arquivar(id: String, arquivada: Boolean) {
        contas[id]?.let { contas[id] = it.copy(arquivada = arquivada) }
    }
}

class FakeCategoriaRepositorio : CategoriaRepositorio {
    val categorias = mutableMapOf<String, Categoria>()

    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Categoria> =
        categorias.values.filter { incluirArquivadas || !it.arquivada }

    override suspend fun obterPorTipo(tipo: TipoCategoria, apenasAtivas: Boolean): List<Categoria> =
        categorias.values.filter { it.tipo == tipo && (!apenasAtivas || !it.arquivada) }

    override suspend fun obterPorId(id: String): Categoria? = categorias[id]

    override suspend fun salvar(categoria: Categoria) {
        categorias[categoria.id] = categoria
    }

    override suspend fun arquivar(id: String, arquivada: Boolean) {
        categorias[id]?.let { categorias[id] = it.copy(arquivada = arquivada) }
    }
}

class FakeLancamentoRepositorio : LancamentoRepositorio {
    val lancamentos = mutableMapOf<String, Lancamento>()

    override suspend fun somarMovimentacaoConta(contaId: String, situacao: StatusLancamento, ateData: LocalDate, proprietarioId: String?): Long =
        lancamentos.values.filter { !it.excluido && (proprietarioId == null || it.proprietarioId == proprietarioId) && it.situacao == situacao && it.data <= ateData }.sumOf {
            when (it.tipo) {
                TipoLancamento.RECEITA -> if (it.contaId == contaId) it.valor else 0L
                TipoLancamento.DESPESA -> if (it.contaId == contaId && it.cartaoId == null) {
                    val pago = if (situacao == StatusLancamento.PREVISTO) lancamentos.values.filter { p ->
                        p.vinculoId == it.id && p.tipo == TipoLancamento.PAGAMENTO_COMPROMISSO &&
                            !p.excluido && p.situacao == StatusLancamento.EFETIVADO
                    }.sumOf { p -> p.valor } else 0L
                    -(it.valor - pago).coerceAtLeast(0L)
                } else 0L
                TipoLancamento.PAGAMENTO_FATURA, TipoLancamento.PAGAMENTO_COMPROMISSO -> if (it.contaId == contaId) -(it.valor + it.encargos) else 0L
                TipoLancamento.TRANSFERENCIA -> (if (it.contaDestinoId == contaId) it.valor else 0L) - (if (it.contaId == contaId) it.valor + it.encargos else 0L)
                TipoLancamento.ESTORNO_CARTAO, TipoLancamento.AJUSTE_CARTAO -> 0L
            }
        }

    override suspend fun obterPorId(id: String): Lancamento? = lancamentos[id]

    override suspend fun obterPorChaveIdempotencia(chave: String): Lancamento? =
        lancamentos.values.firstOrNull { it.chaveIdempotencia == chave }

    override suspend fun obterTodos(incluirExcluidos: Boolean): List<Lancamento> =
        lancamentos.values.filter { incluirExcluidos || !it.excluido }

    override suspend fun obterPorMes(mesAno: YearMonth, incluirExcluidos: Boolean): List<Lancamento> =
        lancamentos.values.filter {
            (incluirExcluidos || !it.excluido) && YearMonth.from(it.data) == mesAno
        }

    override suspend fun obterPorConta(contaId: String, incluirExcluidos: Boolean): List<Lancamento> =
        lancamentos.values.filter {
            (incluirExcluidos || !it.excluido) && (it.contaId == contaId || it.contaDestinoId == contaId)
        }

    override suspend fun obterPorFatura(faturaId: String): List<Lancamento> =
        lancamentos.values.filter { it.faturaId == faturaId }

    override suspend fun obterPorCartao(cartaoId: String): List<Lancamento> =
        lancamentos.values.filter { it.cartaoId == cartaoId }

    override suspend fun obterPorRecorrencia(recorrenciaId: String): List<Lancamento> =
        lancamentos.values.filter { it.recorrenciaId == recorrenciaId }

    override suspend fun obterPorParcelamento(planoParcelasId: String): List<Lancamento> =
        lancamentos.values.filter { it.planoParcelasId == planoParcelasId }

    override suspend fun obterVinculados(id: String): List<Lancamento> =
        lancamentos.values.filter { it.vinculoId == id }

    override suspend fun obterLixeira(): List<Lancamento> =
        lancamentos.values.filter { it.excluido }

    override suspend fun salvar(lancamento: Lancamento) {
        lancamentos[lancamento.id] = lancamento
    }

    override suspend fun salvarVarios(lancamentos: List<Lancamento>) {
        lancamentos.forEach { this.lancamentos[it.id] = it }
    }

    override suspend fun marcarExcluido(id: String, excluido: Boolean) {
        lancamentos[id]?.let { lancamentos[id] = it.copy(excluido = excluido) }
    }

    override suspend fun atualizarSituacao(id: String, situacao: StatusLancamento) {
        lancamentos[id]?.let { lancamentos[id] = it.copy(situacao = situacao) }
    }

    override suspend fun contarPorConta(contaId: String): Int =
        lancamentos.values.count { it.contaId == contaId || it.contaDestinoId == contaId }

    override suspend fun contarPorCategoria(categoriaId: String): Int =
        lancamentos.values.count { it.categoriaId == categoriaId }

    override suspend fun contarPorCartao(cartaoId: String): Int =
        lancamentos.values.count { it.cartaoId == cartaoId }
}

class FakeCartaoRepositorio : CartaoRepositorio {
    val cartoes = mutableMapOf<String, Cartao>()

    override suspend fun obterTodos(incluirArquivados: Boolean): List<Cartao> =
        cartoes.values.filter { incluirArquivados || !it.arquivado }

    override suspend fun obterPorId(id: String): Cartao? = cartoes[id]

    override suspend fun salvar(cartao: Cartao) {
        cartoes[cartao.id] = cartao
    }

    override suspend fun arquivar(id: String, arquivado: Boolean) {
        cartoes[id]?.let { cartoes[id] = it.copy(arquivado = arquivado) }
    }
}

class FakeFaturaRepositorio : FaturaRepositorio {
    val faturas = mutableMapOf<String, Fatura>()

    override suspend fun obterPorId(id: String): Fatura? = faturas[id]

    override suspend fun obterPorCartaoEMes(cartaoId: String, mesAno: YearMonth): Fatura? =
        faturas.values.firstOrNull { it.cartaoId == cartaoId && it.mesReferencia == mesAno }

    override suspend fun obterPorCartao(cartaoId: String): List<Fatura> =
        faturas.values.filter { it.cartaoId == cartaoId }

    override suspend fun salvar(fatura: Fatura) {
        faturas[fatura.id] = fatura
    }

    override suspend fun atualizarStatus(faturaId: String, status: StatusFatura) {
        faturas[faturaId]?.let { faturas[faturaId] = it.copy(status = status) }
    }
}

class FakePlanoParcelasRepositorio : PlanoParcelasRepositorio {
    val planos = mutableMapOf<String, PlanoParcelas>()

    override suspend fun obterPorId(id: String): PlanoParcelas? = planos[id]

    override suspend fun salvar(plano: PlanoParcelas) {
        planos[plano.id] = plano
    }
}

class FakeRecorrenciaRepositorio : RecorrenciaRepositorio {
    val recorrencias = mutableMapOf<String, Recorrencia>()

    override suspend fun obterTodas(apenasAtivas: Boolean): List<Recorrencia> =
        recorrencias.values.filter { !apenasAtivas || it.ativa }

    override suspend fun obterPorId(id: String): Recorrencia? = recorrencias[id]

    override suspend fun salvar(recorrencia: Recorrencia) {
        recorrencias[recorrencia.id] = recorrencia
    }

    override suspend fun desativar(id: String) {
        recorrencias[id]?.let { recorrencias[id] = it.copy(ativa = false) }
    }
}

class FakeOrcamentoRepositorio : OrcamentoRepositorio {
    val orcamentos = mutableMapOf<String, Orcamento>()

    override suspend fun obterPorMes(mesAno: YearMonth): List<Orcamento> =
        orcamentos.values.filter { it.mesReferencia == mesAno }

    override suspend fun obterPorMesECategoria(mesAno: YearMonth, categoriaId: String): Orcamento? =
        orcamentos.values.firstOrNull { it.mesReferencia == mesAno && it.categoriaId == categoriaId }

    override suspend fun salvar(orcamento: Orcamento) {
        orcamentos[orcamento.id] = orcamento
    }

    override suspend fun salvarVarios(orcamentos: List<Orcamento>) {
        orcamentos.forEach { this.orcamentos[it.id] = it }
    }
}

class FakeMetaRepositorio : MetaRepositorio {
    val metas = mutableMapOf<String, Meta>()
    val aportes = mutableListOf<AporteMeta>()

    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Meta> =
        metas.values.filter { incluirArquivadas || !it.arquivada }

    override suspend fun obterPorId(id: String): Meta? = metas[id]

    override suspend fun salvar(meta: Meta) {
        metas[meta.id] = meta
    }

    override suspend fun arquivar(id: String, arquivada: Boolean) {
        metas[id]?.let { metas[id] = it.copy(arquivada = arquivada) }
    }

    override suspend fun obterAportes(metaId: String): List<AporteMeta> =
        aportes.filter { it.metaId == metaId }

    override suspend fun obterAportePorLancamento(id: String): AporteMeta? =
        aportes.firstOrNull { it.lancamentoOrigemId == id }

    override suspend fun salvarAporte(aporte: AporteMeta) {
        aportes.add(aporte)
    }
}

class FakeAuditoriaRepositorio : AuditoriaRepositorio {
    val eventos = mutableListOf<EventoAuditoria>()

    override suspend fun registrar(evento: EventoAuditoria) {
        eventos.add(evento)
    }

    override suspend fun obterTodos(): List<EventoAuditoria> = eventos
}


object TransacaoTeste : Transacao {
    override suspend fun <T> executar(bloco: suspend () -> T): T = bloco()
}
