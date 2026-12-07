package br.com.luminous.wallet.dados.dao

import androidx.room.*
import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dominio.modelo.TipoCategoria
import java.time.LocalDate
import java.time.YearMonth

@Dao
interface ContaDao {
    @Query("SELECT * FROM contas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (arquivada = 0 OR :incluirArquivadas = 1) ORDER BY nome ASC")
    suspend fun obterTodas(incluirArquivadas: Boolean, proprietarioId: String? = null): List<ContaEntity>

    @Query("SELECT * FROM contas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): ContaEntity?

    @Query("SELECT * FROM contas WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): ContaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(conta: ContaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(conta: ContaEntity): Int

    @Transaction
    suspend fun salvar(conta: ContaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(conta.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: conta.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(conta)
        else check(atualizar(conta) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE contas SET arquivada = :arquivada WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun arquivar(id: String, arquivada: Boolean, proprietarioId: String? = null)
}

@Dao
interface CategoriaDao {
    @Query("SELECT * FROM categorias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (arquivada = 0 OR :incluirArquivadas = 1) ORDER BY nome ASC")
    suspend fun obterTodas(incluirArquivadas: Boolean, proprietarioId: String? = null): List<CategoriaEntity>

    @Query("SELECT * FROM categorias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (tipo = :tipo AND (arquivada = 0 OR :apenasAtivas = 0)) ORDER BY nome ASC")
    suspend fun obterPorTipo(tipo: TipoCategoria, apenasAtivas: Boolean, proprietarioId: String? = null): List<CategoriaEntity>

    @Query("SELECT * FROM categorias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): CategoriaEntity?

    @Query("SELECT * FROM categorias WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): CategoriaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(categoria: CategoriaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(categoria: CategoriaEntity): Int

    @Transaction
    suspend fun salvar(categoria: CategoriaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(categoria.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: categoria.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(categoria)
        else check(atualizar(categoria) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE categorias SET arquivada = :arquivada WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun arquivar(id: String, arquivada: Boolean, proprietarioId: String? = null)
}

@Dao
interface LancamentoDao {
    @Query("""
        SELECT COALESCE(SUM(
            CASE
                WHEN tipo = 'RECEITA' AND conta_id = :contaId THEN valor
                WHEN tipo = 'DESPESA' AND cartao_id IS NULL AND conta_id = :contaId THEN
                    -MAX(0, valor - CASE WHEN situacao = 'PREVISTO' THEN COALESCE((
                        SELECT SUM(p.valor) FROM lancamentos p
                        WHERE p.vinculo_id = lancamentos.id AND p.tipo = 'PAGAMENTO_COMPROMISSO'
                          AND p.excluido = 0 AND p.situacao = 'EFETIVADO'
                          AND p.proprietario_id = lancamentos.proprietario_id
                    ), 0) ELSE 0 END)
                WHEN tipo IN ('PAGAMENTO_FATURA', 'PAGAMENTO_COMPROMISSO') AND conta_id = :contaId THEN -(valor + encargos)
                WHEN tipo = 'TRANSFERENCIA' THEN
                    CASE WHEN conta_destino_id = :contaId THEN valor ELSE 0 END -
                    CASE WHEN conta_id = :contaId THEN valor + encargos ELSE 0 END
                ELSE 0
            END
        ), 0) FROM lancamentos
        WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND excluido = 0 AND situacao = :situacao AND data <= :ateData
        AND (conta_id = :contaId OR conta_destino_id = :contaId)
    """)
    suspend fun somarMovimentacaoConta(contaId: String, situacao: String, ateData: LocalDate, proprietarioId: String? = null): Long

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): LancamentoEntity?

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (chave_idempotencia = :chave) LIMIT 1")
    suspend fun obterPorChaveIdempotencia(chave: String, proprietarioId: String? = null): LancamentoEntity?

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (excluido = 0 OR :incluirExcluidos = 1) ORDER BY data DESC")
    suspend fun obterTodos(incluirExcluidos: Boolean, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (data BETWEEN :inicio AND :fim AND (excluido = 0 OR :incluirExcluidos = 1)) ORDER BY data DESC")
    suspend fun obterPorIntervalo(inicio: LocalDate, fim: LocalDate, incluirExcluidos: Boolean, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND ((conta_id = :contaId OR conta_destino_id = :contaId) AND (excluido = 0 OR :incluirExcluidos = 1)) ORDER BY data DESC")
    suspend fun obterPorConta(contaId: String, incluirExcluidos: Boolean, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (fatura_id = :faturaId) ORDER BY data ASC")
    suspend fun obterPorFatura(faturaId: String, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (cartao_id = :cartaoId) ORDER BY data ASC")
    suspend fun obterPorCartao(cartaoId: String, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (recorrencia_id = :recorrenciaId) ORDER BY data ASC")
    suspend fun obterPorRecorrencia(recorrenciaId: String, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (plano_parcelas_id = :planoId) ORDER BY numero_parcela ASC")
    suspend fun obterPorParcelamento(planoId: String, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE vinculo_id = :id AND (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) ORDER BY data, id")
    suspend fun obterVinculados(id: String, proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (excluido = 1) ORDER BY data DESC")
    suspend fun obterLixeira(proprietarioId: String? = null): List<LancamentoEntity>

    @Query("SELECT * FROM lancamentos WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): LancamentoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(lancamento: LancamentoEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirVarios(lancamentos: List<LancamentoEntity>)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(lancamento: LancamentoEntity): Int

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizarVarios(lancamentos: List<LancamentoEntity>): Int

    @Transaction
    suspend fun salvar(lancamento: LancamentoEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(lancamento.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: lancamento.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(lancamento)
        else check(atualizar(lancamento) == 1) { "Registro não encontrado durante atualização." }
    }

    @Transaction
    suspend fun salvarVarios(lancamentos: List<LancamentoEntity>, proprietarioId: String? = null) {
        lancamentos.forEach { salvar(it, proprietarioId) }
    }

    @Query("UPDATE lancamentos SET excluido = :excluido WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun marcarExcluido(id: String, excluido: Boolean, proprietarioId: String? = null)

    @Query("UPDATE lancamentos SET situacao = :situacao WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun atualizarSituacao(id: String, situacao: String, proprietarioId: String? = null)

    @Query("SELECT COUNT(*) FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (conta_id = :contaId OR conta_destino_id = :contaId)")
    suspend fun contarPorConta(contaId: String, proprietarioId: String? = null): Int

    @Query("SELECT COUNT(*) FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (categoria_id = :categoriaId)")
    suspend fun contarPorCategoria(categoriaId: String, proprietarioId: String? = null): Int

    @Query("SELECT COUNT(*) FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (cartao_id = :cartaoId)")
    suspend fun contarPorCartao(cartaoId: String, proprietarioId: String? = null): Int
}

@Dao
interface CartaoDao {
    @Query("SELECT * FROM cartoes WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (arquivado = 0 OR :incluirArquivados = 1) ORDER BY nome ASC")
    suspend fun obterTodos(incluirArquivados: Boolean, proprietarioId: String? = null): List<CartaoEntity>

    @Query("SELECT * FROM cartoes WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): CartaoEntity?

    @Query("SELECT * FROM cartoes WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): CartaoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(cartao: CartaoEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(cartao: CartaoEntity): Int

    @Transaction
    suspend fun salvar(cartao: CartaoEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(cartao.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: cartao.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(cartao)
        else check(atualizar(cartao) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE cartoes SET arquivado = :arquivado WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun arquivar(id: String, arquivado: Boolean, proprietarioId: String? = null)
}

@Dao
interface FaturaDao {
    @Query("SELECT * FROM faturas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun obterTodas(proprietarioId: String? = null): List<FaturaEntity>

    @Query("SELECT * FROM faturas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): FaturaEntity?

    @Query("SELECT * FROM faturas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (cartao_id = :cartaoId AND mes_referencia = :mesAno) LIMIT 1")
    suspend fun obterPorCartaoEMes(cartaoId: String, mesAno: YearMonth, proprietarioId: String? = null): FaturaEntity?

    @Query("SELECT * FROM faturas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (cartao_id = :cartaoId) ORDER BY data_vencimento DESC")
    suspend fun obterPorCartao(cartaoId: String, proprietarioId: String? = null): List<FaturaEntity>

    @Query("SELECT * FROM faturas WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): FaturaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(fatura: FaturaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(fatura: FaturaEntity): Int

    @Transaction
    suspend fun salvar(fatura: FaturaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(fatura.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: fatura.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(fatura)
        else check(atualizar(fatura) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE faturas SET status = :status WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun atualizarStatus(id: String, status: String, proprietarioId: String? = null)
}

@Dao
interface PlanoParcelasDao {
    @Query("SELECT * FROM planos_parcelas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun obterTodos(proprietarioId: String? = null): List<PlanoParcelasEntity>

    @Query("SELECT * FROM planos_parcelas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): PlanoParcelasEntity?

    @Query("SELECT * FROM planos_parcelas WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): PlanoParcelasEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(plano: PlanoParcelasEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(plano: PlanoParcelasEntity): Int

    @Transaction
    suspend fun salvar(plano: PlanoParcelasEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(plano.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: plano.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(plano)
        else check(atualizar(plano) == 1) { "Registro não encontrado durante atualização." }
    }
}

@Dao
interface RecorrenciaDao {
    @Query("SELECT * FROM recorrencias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (ativa = 1 OR :apenasAtivas = 0) ORDER BY data_inicio DESC")
    suspend fun obterTodas(apenasAtivas: Boolean, proprietarioId: String? = null): List<RecorrenciaEntity>

    @Query("SELECT * FROM recorrencias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): RecorrenciaEntity?

    @Query("SELECT * FROM recorrencias WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): RecorrenciaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(recorrencia: RecorrenciaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(recorrencia: RecorrenciaEntity): Int

    @Transaction
    suspend fun salvar(recorrencia: RecorrenciaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(recorrencia.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: recorrencia.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(recorrencia)
        else check(atualizar(recorrencia) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE recorrencias SET ativa = 0 WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun desativar(id: String, proprietarioId: String? = null)
}

@Dao
interface OrcamentoDao {
    @Query("SELECT * FROM orcamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun obterTodos(proprietarioId: String? = null): List<OrcamentoEntity>

    @Query("SELECT * FROM orcamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (mes_referencia = :mesAno)")
    suspend fun obterPorMes(mesAno: YearMonth, proprietarioId: String? = null): List<OrcamentoEntity>

    @Query("SELECT * FROM orcamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (mes_referencia = :mesAno AND categoria_id = :categoriaId) LIMIT 1")
    suspend fun obterPorMesECategoria(mesAno: YearMonth, categoriaId: String, proprietarioId: String? = null): OrcamentoEntity?

    @Query("SELECT * FROM orcamentos WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): OrcamentoEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(orcamento: OrcamentoEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(orcamento: OrcamentoEntity): Int

    @Transaction
    suspend fun salvar(orcamento: OrcamentoEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(orcamento.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: orcamento.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(orcamento)
        else check(atualizar(orcamento) == 1) { "Registro não encontrado durante atualização." }
    }

    @Transaction
    suspend fun salvarVarios(orcamentos: List<OrcamentoEntity>, proprietarioId: String? = null) {
        orcamentos.forEach { salvar(it, proprietarioId) }
    }
}

@Dao
interface MetaDao {
    @Query("SELECT * FROM metas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (arquivada = 0 OR :incluirArquivadas = 1) ORDER BY nome ASC")
    suspend fun obterTodas(incluirArquivadas: Boolean, proprietarioId: String? = null): List<MetaEntity>

    @Query("SELECT * FROM metas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id) LIMIT 1")
    suspend fun obterPorId(id: String, proprietarioId: String? = null): MetaEntity?

    @Query("SELECT * FROM metas WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): MetaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(meta: MetaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(meta: MetaEntity): Int

    @Transaction
    suspend fun salvar(meta: MetaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(meta.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: meta.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(meta)
        else check(atualizar(meta) == 1) { "Registro não encontrado durante atualização." }
    }

    @Query("UPDATE metas SET arquivada = :arquivada WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (id = :id)")
    suspend fun arquivar(id: String, arquivada: Boolean, proprietarioId: String? = null)
}

@Dao
interface AporteMetaDao {
    @Query("SELECT * FROM aportes_meta WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun obterTodos(proprietarioId: String? = null): List<AporteMetaEntity>

    @Query("SELECT * FROM aportes_meta WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) AND (meta_id = :metaId) ORDER BY data ASC")
    suspend fun obterPorMeta(metaId: String, proprietarioId: String? = null): List<AporteMetaEntity>

    @Query("SELECT * FROM aportes_meta WHERE lancamento_origem_id = :id AND (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) LIMIT 1")
    suspend fun obterPorLancamento(id: String, proprietarioId: String? = null): AporteMetaEntity?

    @Query("SELECT * FROM aportes_meta WHERE id = :id LIMIT 1")
    suspend fun obterParaGravacao(id: String): AporteMetaEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(aporte: AporteMetaEntity)

    @Update(onConflict = OnConflictStrategy.ABORT)
    suspend fun atualizar(aporte: AporteMetaEntity): Int

    @Transaction
    suspend fun salvar(aporte: AporteMetaEntity, proprietarioId: String? = null) {
        val existente = obterParaGravacao(aporte.id)
        check(proprietarioId == null || (existente?.proprietarioId ?: aporte.proprietarioId) == proprietarioId) {
            "Registro de outro perfil."
        }
        if (existente == null) inserir(aporte)
        else check(atualizar(aporte) == 1) { "Registro não encontrado durante atualização." }
    }
}

@Dao
interface AuditoriaDao {
    @Insert
    suspend fun registrar(evento: AuditoriaEntity)

    @Query("SELECT * FROM auditoria WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId) ORDER BY instante DESC")
    suspend fun obterTodos(proprietarioId: String? = null): List<AuditoriaEntity>
}

@Dao
interface BackupMetadadosDao {
    @Query("SELECT * FROM backups_metadados WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun obterTodos(proprietarioId: String? = null): List<BackupMetadadosEntity>

    @Insert
    suspend fun registrar(meta: BackupMetadadosEntity)

    @Query("SELECT * FROM backups_metadados ORDER BY instante DESC LIMIT 7")
    suspend fun obterUltimosSete(): List<BackupMetadadosEntity>
}


@Dao
interface LimpezaDao {
    @Query("DELETE FROM aportes_meta WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar0(proprietarioId: String?)

    @Query("DELETE FROM lancamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar1(proprietarioId: String?)

    @Query("DELETE FROM orcamentos WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar2(proprietarioId: String?)

    @Query("DELETE FROM faturas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar3(proprietarioId: String?)

    @Query("DELETE FROM planos_parcelas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar4(proprietarioId: String?)

    @Query("DELETE FROM recorrencias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar5(proprietarioId: String?)

    @Query("DELETE FROM metas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar6(proprietarioId: String?)

    @Query("DELETE FROM cartoes WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar7(proprietarioId: String?)

    @Query("DELETE FROM categorias WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar8(proprietarioId: String?)

    @Query("DELETE FROM contas WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar9(proprietarioId: String?)

    @Query("DELETE FROM auditoria WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar10(proprietarioId: String?)

    @Query("DELETE FROM backups_metadados WHERE (:proprietarioId IS NULL OR proprietario_id = :proprietarioId)")
    suspend fun limpar11(proprietarioId: String?)

    @Transaction
    suspend fun limpar(proprietarioId: String? = null) {
        limpar0(proprietarioId)
        limpar1(proprietarioId)
        limpar2(proprietarioId)
        limpar3(proprietarioId)
        limpar4(proprietarioId)
        limpar5(proprietarioId)
        limpar6(proprietarioId)
        limpar7(proprietarioId)
        limpar8(proprietarioId)
        limpar9(proprietarioId)
        limpar10(proprietarioId)
        limpar11(proprietarioId)
    }
}
