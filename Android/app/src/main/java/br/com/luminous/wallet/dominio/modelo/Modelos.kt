package br.com.luminous.wallet.dominio.modelo

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

const val PROPRIETARIO_PADRAO = "local_usuario"

data class Conta(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val tipo: TipoConta,
    val saldoInicial: Long, // em centavos
    val arquivada: Boolean = false,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Categoria(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val tipo: TipoCategoria,
    val arquivada: Boolean = false,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Lancamento(
    val id: String = UUID.randomUUID().toString(),
    val tipo: TipoLancamento,
    val valor: Long, // em centavos, estritamente > 0
    val data: LocalDate,
    val situacao: StatusLancamento,
    val contaId: String? = null,
    val contaDestinoId: String? = null, // Obrigatório se TRANSFERENCIA
    val cartaoId: String? = null,
    val faturaId: String? = null,
    val categoriaId: String? = null,
    val planoParcelasId: String? = null,
    val recorrenciaId: String? = null,
    val numeroParcela: Int? = null,
    val totalParcelas: Int? = null,
    val descricao: String? = null,
    val excluido: Boolean = false,
    val chaveIdempotencia: String? = null,
    val proprietarioId: String = PROPRIETARIO_PADRAO,
    val encargos: Long = 0,
    val ajusteSaldo: Boolean = false,
    val vinculoId: String? = null
) {
    init {
        require(encargos >= 0 && (encargos == 0L || tipo in setOf(TipoLancamento.TRANSFERENCIA, TipoLancamento.PAGAMENTO_FATURA, TipoLancamento.PAGAMENTO_COMPROMISSO)))
        require(valor <= Long.MAX_VALUE - encargos) { "Valor total acima do limite permitido." }
        require(!ajusteSaldo || (contaId != null && cartaoId == null && tipo in setOf(TipoLancamento.RECEITA, TipoLancamento.DESPESA)))
        when (tipo) {
            TipoLancamento.PAGAMENTO_COMPROMISSO -> require(vinculoId != null && contaId != null && cartaoId == null)
            TipoLancamento.ESTORNO_CARTAO, TipoLancamento.AJUSTE_CARTAO ->
                require(vinculoId != null && cartaoId != null && faturaId != null && contaId == null)
            else -> require(vinculoId == null)
        }
        require(valor > 0) { "O valor do lançamento deve ser maior que zero." }
    }
}

val TipoLancamento.eventoVinculado: Boolean
    get() = this in setOf(TipoLancamento.PAGAMENTO_COMPROMISSO, TipoLancamento.ESTORNO_CARTAO, TipoLancamento.AJUSTE_CARTAO)

data class Cartao(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val limite: Long, // em centavos
    val diaFechamento: Int, // 1..31
    val diaVencimento: Int, // 1..31
    val contaPagamentoPadraoId: String? = null,
    val arquivado: Boolean = false,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Fatura(
    val id: String = UUID.randomUUID().toString(),
    val cartaoId: String,
    val mesReferencia: YearMonth,
    val dataFechamento: LocalDate,
    val dataVencimento: LocalDate,
    val status: StatusFatura = StatusFatura.ABERTA,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class PlanoParcelas(
    val id: String = UUID.randomUUID().toString(),
    val valorTotal: Long,
    val quantidadeParcelas: Int,
    val dataPrimeiraParcela: LocalDate,
    val contaId: String? = null,
    val cartaoId: String? = null,
    val categoriaId: String? = null,
    val descricao: String? = null,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Recorrencia(
    val id: String = UUID.randomUUID().toString(),
    val descricao: String,
    val tipo: TipoLancamento,
    val valor: Long,
    val frequencia: Frequencia,
    val contaId: String? = null,
    val cartaoId: String? = null,
    val categoriaId: String? = null,
    val dataInicio: LocalDate,
    val dataFim: LocalDate? = null,
    val ativa: Boolean = true,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Orcamento(
    val id: String = UUID.randomUUID().toString(),
    val mesReferencia: YearMonth,
    val categoriaId: String,
    val limite: Long, // em centavos
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class Meta(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val valorAlvo: Long, // em centavos
    val prazo: LocalDate? = null,
    val arquivada: Boolean = false,
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

data class AporteMeta(
    val id: String = UUID.randomUUID().toString(),
    val metaId: String,
    val valor: Long, // em centavos
    val data: LocalDate,
    val lancamentoOrigemId: String? = null,
    val proprietarioId: String = PROPRIETARIO_PADRAO,
    val contaReservaId: String? = null
)

data class EventoAuditoria(
    val id: String = UUID.randomUUID().toString(),
    val entidade: String,
    val entidadeId: String,
    val operacao: String,
    val antes: String? = null,
    val depois: String? = null,
    val instante: Instant = Instant.now(),
    val proprietarioId: String = PROPRIETARIO_PADRAO
)

