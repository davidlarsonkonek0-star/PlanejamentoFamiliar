package br.com.luminous.wallet.dominio.repositorio

import br.com.luminous.wallet.dominio.modelo.*
import java.time.YearMonth
import java.time.LocalDate

interface ContaRepositorio {
    suspend fun obterTodas(incluirArquivadas: Boolean = true): List<Conta>
    suspend fun obterPorId(id: String): Conta?
    suspend fun salvar(conta: Conta)
    suspend fun arquivar(id: String, arquivada: Boolean)
}

interface CategoriaRepositorio {
    suspend fun obterTodas(incluirArquivadas: Boolean = true): List<Categoria>
    suspend fun obterPorTipo(tipo: TipoCategoria, apenasAtivas: Boolean = true): List<Categoria>
    suspend fun obterPorId(id: String): Categoria?
    suspend fun salvar(categoria: Categoria)
    suspend fun arquivar(id: String, arquivada: Boolean)
}

interface LancamentoRepositorio {
    suspend fun somarMovimentacaoConta(contaId: String, situacao: StatusLancamento, ateData: LocalDate, proprietarioId: String? = null): Long
    suspend fun obterPorId(id: String): Lancamento?
    suspend fun obterPorChaveIdempotencia(chave: String): Lancamento?
    suspend fun obterTodos(incluirExcluidos: Boolean = false): List<Lancamento>
    suspend fun obterPorMes(mesAno: YearMonth, incluirExcluidos: Boolean = false): List<Lancamento>
    suspend fun obterPorConta(contaId: String, incluirExcluidos: Boolean = false): List<Lancamento>
    suspend fun obterPorFatura(faturaId: String): List<Lancamento>
    suspend fun obterPorCartao(cartaoId: String): List<Lancamento>
    suspend fun obterPorRecorrencia(recorrenciaId: String): List<Lancamento>
    suspend fun obterPorParcelamento(planoParcelasId: String): List<Lancamento>
    suspend fun obterVinculados(id: String): List<Lancamento>
    suspend fun obterLixeira(): List<Lancamento>
    suspend fun salvar(lancamento: Lancamento)
    suspend fun salvarVarios(lancamentos: List<Lancamento>)
    suspend fun marcarExcluido(id: String, excluido: Boolean)
    suspend fun atualizarSituacao(id: String, situacao: StatusLancamento)
    suspend fun contarPorConta(contaId: String): Int
    suspend fun contarPorCategoria(categoriaId: String): Int
    suspend fun contarPorCartao(cartaoId: String): Int
}

interface CartaoRepositorio {
    suspend fun obterTodos(incluirArquivados: Boolean = true): List<Cartao>
    suspend fun obterPorId(id: String): Cartao?
    suspend fun salvar(cartao: Cartao)
    suspend fun arquivar(id: String, arquivado: Boolean)
}

interface FaturaRepositorio {
    suspend fun obterPorId(id: String): Fatura?
    suspend fun obterPorCartaoEMes(cartaoId: String, mesAno: YearMonth): Fatura?
    suspend fun obterPorCartao(cartaoId: String): List<Fatura>
    suspend fun salvar(fatura: Fatura)
    suspend fun atualizarStatus(faturaId: String, status: StatusFatura)
}

interface PlanoParcelasRepositorio {
    suspend fun obterPorId(id: String): PlanoParcelas?
    suspend fun salvar(plano: PlanoParcelas)
}

interface RecorrenciaRepositorio {
    suspend fun obterTodas(apenasAtivas: Boolean = false): List<Recorrencia>
    suspend fun obterPorId(id: String): Recorrencia?
    suspend fun salvar(recorrencia: Recorrencia)
    suspend fun desativar(id: String)
}

interface OrcamentoRepositorio {
    suspend fun obterPorMes(mesAno: YearMonth): List<Orcamento>
    suspend fun obterPorMesECategoria(mesAno: YearMonth, categoriaId: String): Orcamento?
    suspend fun salvar(orcamento: Orcamento)
    suspend fun salvarVarios(orcamentos: List<Orcamento>)
}

interface MetaRepositorio {
    suspend fun obterTodas(incluirArquivadas: Boolean = true): List<Meta>
    suspend fun obterPorId(id: String): Meta?
    suspend fun salvar(meta: Meta)
    suspend fun arquivar(id: String, arquivada: Boolean)
    suspend fun obterAportes(metaId: String): List<AporteMeta>
    suspend fun obterAportePorLancamento(id: String): AporteMeta?
    suspend fun salvarAporte(aporte: AporteMeta)
}

interface AuditoriaRepositorio {
    suspend fun registrar(evento: EventoAuditoria)
    suspend fun obterTodos(): List<EventoAuditoria>
}

