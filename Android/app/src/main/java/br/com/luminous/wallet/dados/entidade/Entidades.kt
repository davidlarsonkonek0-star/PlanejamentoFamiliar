package br.com.luminous.wallet.dados.entidade

import androidx.room.*
import br.com.luminous.wallet.dominio.modelo.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

@Entity(
    tableName = "contas",
    indices = [
        Index(value = ["nome", "proprietario_id"], unique = false)
    ]
)
data class ContaEntity(
    @PrimaryKey
    val id: String,
    val nome: String,
    val tipo: TipoConta,
    @ColumnInfo(name = "saldo_inicial")
    val saldoInicial: Long,
    val arquivada: Boolean = false,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(
    tableName = "categorias",
    indices = [
        Index(value = ["nome", "tipo", "proprietario_id"], unique = false)
    ]
)
data class CategoriaEntity(
    @PrimaryKey
    val id: String,
    val nome: String,
    val tipo: TipoCategoria,
    val arquivada: Boolean = false,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(
    tableName = "lancamentos",
    indices = [
        Index(value = ["data"]),
        Index(value = ["conta_id", "data"]),
        Index(value = ["conta_destino_id", "data"]),
        Index(value = ["excluido", "data"]),
        Index(value = ["categoria_id", "data"]),
        Index(value = ["fatura_id"]),
        Index(value = ["vinculo_id"]),
        Index(value = ["cartao_id"]),
        Index(value = ["chave_idempotencia"], unique = true),
        Index(value = ["recorrencia_id", "data"], unique = true),
        Index(value = ["plano_parcelas_id", "numero_parcela"], unique = true)
    ]
)
data class LancamentoEntity(
    @PrimaryKey
    val id: String,
    val tipo: TipoLancamento,
    val valor: Long,
    val data: LocalDate,
    val situacao: StatusLancamento,
    @ColumnInfo(name = "conta_id")
    val contaId: String?,
    @ColumnInfo(name = "conta_destino_id")
    val contaDestinoId: String?,
    @ColumnInfo(name = "cartao_id")
    val cartaoId: String?,
    @ColumnInfo(name = "fatura_id")
    val faturaId: String?,
    @ColumnInfo(name = "categoria_id")
    val categoriaId: String?,
    @ColumnInfo(name = "plano_parcelas_id")
    val planoParcelasId: String?,
    @ColumnInfo(name = "recorrencia_id")
    val recorrenciaId: String?,
    @ColumnInfo(name = "numero_parcela")
    val numeroParcela: Int?,
    @ColumnInfo(name = "total_parcelas")
    val totalParcelas: Int?,
    val descricao: String?,
    val excluido: Boolean = false,
    @ColumnInfo(name = "chave_idempotencia")
    val chaveIdempotencia: String?,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String,
    @ColumnInfo(defaultValue = "0")
    val encargos: Long = 0,
    @ColumnInfo(name = "ajuste_saldo", defaultValue = "0")
    val ajusteSaldo: Boolean = false,
    @ColumnInfo(name = "vinculo_id")
    val vinculoId: String? = null
)

@Entity(tableName = "cartoes")
data class CartaoEntity(
    @PrimaryKey
    val id: String,
    val nome: String,
    val limite: Long,
    @ColumnInfo(name = "dia_fechamento")
    val diaFechamento: Int,
    @ColumnInfo(name = "dia_vencimento")
    val diaVencimento: Int,
    @ColumnInfo(name = "conta_pagamento_padrao_id")
    val contaPagamentoPadraoId: String?,
    val arquivado: Boolean = false,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(
    tableName = "faturas",
    indices = [
        Index(value = ["cartao_id", "mes_referencia"], unique = true)
    ]
)
data class FaturaEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "cartao_id")
    val cartaoId: String,
    @ColumnInfo(name = "mes_referencia")
    val mesReferencia: YearMonth,
    @ColumnInfo(name = "data_fechamento")
    val dataFechamento: LocalDate,
    @ColumnInfo(name = "data_vencimento")
    val dataVencimento: LocalDate,
    val status: StatusFatura,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(tableName = "planos_parcelas")
data class PlanoParcelasEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "valor_total")
    val valorTotal: Long,
    @ColumnInfo(name = "quantidade_parcelas")
    val quantidadeParcelas: Int,
    @ColumnInfo(name = "data_primeira_parcela")
    val dataPrimeiraParcela: LocalDate,
    @ColumnInfo(name = "conta_id")
    val contaId: String?,
    @ColumnInfo(name = "cartao_id")
    val cartaoId: String?,
    @ColumnInfo(name = "categoria_id")
    val categoriaId: String?,
    val descricao: String?,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(tableName = "recorrencias")
data class RecorrenciaEntity(
    @PrimaryKey
    val id: String,
    val descricao: String,
    val tipo: TipoLancamento,
    val valor: Long,
    val frequencia: Frequencia,
    @ColumnInfo(name = "conta_id")
    val contaId: String?,
    @ColumnInfo(name = "cartao_id")
    val cartaoId: String?,
    @ColumnInfo(name = "categoria_id")
    val categoriaId: String?,
    @ColumnInfo(name = "data_inicio")
    val dataInicio: LocalDate,
    @ColumnInfo(name = "data_fim")
    val dataFim: LocalDate?,
    val ativa: Boolean = true,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(
    tableName = "orcamentos",
    indices = [
        Index(value = ["mes_referencia", "categoria_id"], unique = true)
    ]
)
data class OrcamentoEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "mes_referencia")
    val mesReferencia: YearMonth,
    @ColumnInfo(name = "categoria_id")
    val categoriaId: String,
    val limite: Long,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(tableName = "metas")
data class MetaEntity(
    @PrimaryKey
    val id: String,
    val nome: String,
    @ColumnInfo(name = "valor_alvo")
    val valorAlvo: Long,
    val prazo: LocalDate?,
    val arquivada: Boolean = false,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(
    tableName = "aportes_meta",
    indices = [
        Index(value = ["meta_id"])
    ]
)
data class AporteMetaEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "meta_id")
    val metaId: String,
    val valor: Long,
    val data: LocalDate,
    @ColumnInfo(name = "lancamento_origem_id")
    val lancamentoOrigemId: String?,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String,
    @ColumnInfo(name = "conta_reserva_id")
    val contaReservaId: String? = null
)

@Entity(
    tableName = "auditoria",
    indices = [
        Index(value = ["entidade", "entidade_id"]),
        Index(value = ["instante"])
    ]
)
data class AuditoriaEntity(
    @PrimaryKey
    val id: String,
    val entidade: String,
    @ColumnInfo(name = "entidade_id")
    val entidadeId: String,
    val operacao: String,
    val antes: String?,
    val depois: String?,
    val instante: Instant,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

@Entity(tableName = "backups_metadados")
data class BackupMetadadosEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "versao_esquema")
    val versaoEsquema: Int,
    val instante: Instant,
    val checksum: String,
    val criptografado: Boolean,
    @ColumnInfo(name = "proprietario_id")
    val proprietarioId: String
)

