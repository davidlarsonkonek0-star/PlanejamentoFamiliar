package br.com.luminous.wallet.dados.repositorio

import br.com.luminous.wallet.dados.dao.*
import br.com.luminous.wallet.dados.mapeador.*
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.LocalDate

class ContaRepositorioImpl(private val dao: ContaDao, private val proprietarioId: String? = null) : ContaRepositorio {
    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Conta> =
        withContext(Dispatchers.IO) { dao.obterTodas(incluirArquivadas, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorId(id: String): Conta? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(conta: Conta) =
        withContext(Dispatchers.IO) { dao.salvar(conta.copy(proprietarioId = proprietarioId ?: conta.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun arquivar(id: String, arquivada: Boolean) =
        withContext(Dispatchers.IO) { dao.arquivar(id, arquivada, proprietarioId) }
}

class CategoriaRepositorioImpl(private val dao: CategoriaDao, private val proprietarioId: String? = null) : CategoriaRepositorio {
    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Categoria> =
        withContext(Dispatchers.IO) { dao.obterTodas(incluirArquivadas, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorTipo(tipo: TipoCategoria, apenasAtivas: Boolean): List<Categoria> =
        withContext(Dispatchers.IO) { dao.obterPorTipo(tipo, apenasAtivas, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorId(id: String): Categoria? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(categoria: Categoria) =
        withContext(Dispatchers.IO) { dao.salvar(categoria.copy(proprietarioId = proprietarioId ?: categoria.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun arquivar(id: String, arquivada: Boolean) =
        withContext(Dispatchers.IO) { dao.arquivar(id, arquivada, proprietarioId) }
}

class LancamentoRepositorioImpl(private val dao: LancamentoDao, private val proprietarioId: String? = null) : LancamentoRepositorio {
    override suspend fun somarMovimentacaoConta(contaId: String, situacao: StatusLancamento, ateData: LocalDate, proprietarioId: String?): Long =
        withContext(Dispatchers.IO) { dao.somarMovimentacaoConta(contaId, situacao.name, ateData, this@LancamentoRepositorioImpl.proprietarioId ?: proprietarioId) }

    override suspend fun obterPorId(id: String): Lancamento? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun obterPorChaveIdempotencia(chave: String): Lancamento? =
        withContext(Dispatchers.IO) { dao.obterPorChaveIdempotencia(chave, proprietarioId)?.paraDominio() }

    override suspend fun obterTodos(incluirExcluidos: Boolean): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterTodos(incluirExcluidos, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorMes(mesAno: YearMonth, incluirExcluidos: Boolean): List<Lancamento> =
        withContext(Dispatchers.IO) {
            val inicio = mesAno.atDay(1)
            val fim = mesAno.atEndOfMonth()
            dao.obterPorIntervalo(inicio, fim, incluirExcluidos, proprietarioId).map { it.paraDominio() }
        }

    override suspend fun obterPorConta(contaId: String, incluirExcluidos: Boolean): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterPorConta(contaId, incluirExcluidos, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorFatura(faturaId: String): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterPorFatura(faturaId, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorCartao(cartaoId: String): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterPorCartao(cartaoId, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorRecorrencia(recorrenciaId: String): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterPorRecorrencia(recorrenciaId, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorParcelamento(planoParcelasId: String): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterPorParcelamento(planoParcelasId, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterVinculados(id: String): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterVinculados(id, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterLixeira(): List<Lancamento> =
        withContext(Dispatchers.IO) { dao.obterLixeira(proprietarioId).map { it.paraDominio() } }

    override suspend fun salvar(lancamento: Lancamento) =
        withContext(Dispatchers.IO) { dao.salvar(lancamento.copy(proprietarioId = proprietarioId ?: lancamento.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun salvarVarios(lancamentos: List<Lancamento>) =
        withContext(Dispatchers.IO) { dao.salvarVarios(lancamentos.map { it.copy(proprietarioId = proprietarioId ?: it.proprietarioId).paraEntidade() }, proprietarioId) }

    override suspend fun marcarExcluido(id: String, excluido: Boolean) =
        withContext(Dispatchers.IO) { dao.marcarExcluido(id, excluido, proprietarioId) }

    override suspend fun atualizarSituacao(id: String, situacao: StatusLancamento) =
        withContext(Dispatchers.IO) { dao.atualizarSituacao(id, situacao.name, proprietarioId) }

    override suspend fun contarPorConta(contaId: String): Int =
        withContext(Dispatchers.IO) { dao.contarPorConta(contaId, proprietarioId) }

    override suspend fun contarPorCategoria(categoriaId: String): Int =
        withContext(Dispatchers.IO) { dao.contarPorCategoria(categoriaId, proprietarioId) }

    override suspend fun contarPorCartao(cartaoId: String): Int =
        withContext(Dispatchers.IO) { dao.contarPorCartao(cartaoId, proprietarioId) }
}

class CartaoRepositorioImpl(private val dao: CartaoDao, private val proprietarioId: String? = null) : CartaoRepositorio {
    override suspend fun obterTodos(incluirArquivados: Boolean): List<Cartao> =
        withContext(Dispatchers.IO) { dao.obterTodos(incluirArquivados, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorId(id: String): Cartao? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(cartao: Cartao) =
        withContext(Dispatchers.IO) { dao.salvar(cartao.copy(proprietarioId = proprietarioId ?: cartao.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun arquivar(id: String, arquivado: Boolean) =
        withContext(Dispatchers.IO) { dao.arquivar(id, arquivado, proprietarioId) }
}

class FaturaRepositorioImpl(private val dao: FaturaDao, private val proprietarioId: String? = null) : FaturaRepositorio {
    override suspend fun obterPorId(id: String): Fatura? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun obterPorCartaoEMes(cartaoId: String, mesAno: YearMonth): Fatura? =
        withContext(Dispatchers.IO) { dao.obterPorCartaoEMes(cartaoId, mesAno, proprietarioId)?.paraDominio() }

    override suspend fun obterPorCartao(cartaoId: String): List<Fatura> =
        withContext(Dispatchers.IO) { dao.obterPorCartao(cartaoId, proprietarioId).map { it.paraDominio() } }

    override suspend fun salvar(fatura: Fatura) =
        withContext(Dispatchers.IO) { dao.salvar(fatura.copy(proprietarioId = proprietarioId ?: fatura.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun atualizarStatus(faturaId: String, status: StatusFatura) =
        withContext(Dispatchers.IO) { dao.atualizarStatus(faturaId, status.name, proprietarioId) }
}

class PlanoParcelasRepositorioImpl(private val dao: PlanoParcelasDao, private val proprietarioId: String? = null) : PlanoParcelasRepositorio {
    override suspend fun obterPorId(id: String): PlanoParcelas? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(plano: PlanoParcelas) =
        withContext(Dispatchers.IO) { dao.salvar(plano.copy(proprietarioId = proprietarioId ?: plano.proprietarioId).paraEntidade(), proprietarioId) }
}

class RecorrenciaRepositorioImpl(private val dao: RecorrenciaDao, private val proprietarioId: String? = null) : RecorrenciaRepositorio {
    override suspend fun obterTodas(apenasAtivas: Boolean): List<Recorrencia> =
        withContext(Dispatchers.IO) { dao.obterTodas(apenasAtivas, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorId(id: String): Recorrencia? =
        withContext(Dispatchers.IO) { dao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(recorrencia: Recorrencia) =
        withContext(Dispatchers.IO) { dao.salvar(recorrencia.copy(proprietarioId = proprietarioId ?: recorrencia.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun desativar(id: String) =
        withContext(Dispatchers.IO) { dao.desativar(id, proprietarioId) }
}

class OrcamentoRepositorioImpl(private val dao: OrcamentoDao, private val proprietarioId: String? = null) : OrcamentoRepositorio {
    override suspend fun obterPorMes(mesAno: YearMonth): List<Orcamento> =
        withContext(Dispatchers.IO) { dao.obterPorMes(mesAno, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorMesECategoria(mesAno: YearMonth, categoriaId: String): Orcamento? =
        withContext(Dispatchers.IO) { dao.obterPorMesECategoria(mesAno, categoriaId, proprietarioId)?.paraDominio() }

    override suspend fun salvar(orcamento: Orcamento) =
        withContext(Dispatchers.IO) { dao.salvar(orcamento.copy(proprietarioId = proprietarioId ?: orcamento.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun salvarVarios(orcamentos: List<Orcamento>) =
        withContext(Dispatchers.IO) { dao.salvarVarios(orcamentos.map { it.copy(proprietarioId = proprietarioId ?: it.proprietarioId).paraEntidade() }, proprietarioId) }
}

class MetaRepositorioImpl(
    private val metaDao: MetaDao,
    private val aporteDao: AporteMetaDao,
    private val proprietarioId: String? = null
) : MetaRepositorio {
    override suspend fun obterTodas(incluirArquivadas: Boolean): List<Meta> =
        withContext(Dispatchers.IO) { metaDao.obterTodas(incluirArquivadas, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterPorId(id: String): Meta? =
        withContext(Dispatchers.IO) { metaDao.obterPorId(id, proprietarioId)?.paraDominio() }

    override suspend fun salvar(meta: Meta) =
        withContext(Dispatchers.IO) { metaDao.salvar(meta.copy(proprietarioId = proprietarioId ?: meta.proprietarioId).paraEntidade(), proprietarioId) }

    override suspend fun arquivar(id: String, arquivada: Boolean) =
        withContext(Dispatchers.IO) { metaDao.arquivar(id, arquivada, proprietarioId) }

    override suspend fun obterAportes(metaId: String): List<AporteMeta> =
        withContext(Dispatchers.IO) { aporteDao.obterPorMeta(metaId, proprietarioId).map { it.paraDominio() } }

    override suspend fun obterAportePorLancamento(id: String): AporteMeta? =
        withContext(Dispatchers.IO) { aporteDao.obterPorLancamento(id, proprietarioId)?.paraDominio() }

    override suspend fun salvarAporte(aporte: AporteMeta) =
        withContext(Dispatchers.IO) { aporteDao.salvar(aporte.copy(proprietarioId = proprietarioId ?: aporte.proprietarioId).paraEntidade(), proprietarioId) }
}

class AuditoriaRepositorioImpl(private val dao: AuditoriaDao, private val proprietarioId: String? = null) : AuditoriaRepositorio {
    override suspend fun registrar(evento: EventoAuditoria) =
        withContext(Dispatchers.IO) { dao.registrar(evento.copy(proprietarioId = proprietarioId ?: evento.proprietarioId).paraEntidade()) }

    override suspend fun obterTodos(): List<EventoAuditoria> =
        withContext(Dispatchers.IO) { dao.obterTodos(proprietarioId).map { it.paraDominio() } }
}
