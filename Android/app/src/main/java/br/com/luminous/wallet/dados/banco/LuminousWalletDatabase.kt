package br.com.luminous.wallet.dados.banco

import android.content.Context
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration
import br.com.luminous.wallet.dados.conversores.RoomConverters
import br.com.luminous.wallet.dados.dao.*
import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dominio.modelo.PROPRIETARIO_PADRAO
import br.com.luminous.wallet.dominio.modelo.TipoCategoria
import java.util.UUID

@Database(
    entities = [
        ContaEntity::class,
        CategoriaEntity::class,
        LancamentoEntity::class,
        CartaoEntity::class,
        FaturaEntity::class,
        PlanoParcelasEntity::class,
        RecorrenciaEntity::class,
        OrcamentoEntity::class,
        MetaEntity::class,
        AporteMetaEntity::class,
        AuditoriaEntity::class,
        BackupMetadadosEntity::class,
        OutboxEntity::class,
        SyncStateEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class LuminousWalletDatabase : RoomDatabase() {

    abstract fun limpezaDao(): LimpezaDao

    abstract fun contaDao(): ContaDao
    abstract fun categoriaDao(): CategoriaDao
    abstract fun lancamentoDao(): LancamentoDao
    abstract fun cartaoDao(): CartaoDao
    abstract fun faturaDao(): FaturaDao
    abstract fun planoParcelasDao(): PlanoParcelasDao
    abstract fun recorrenciaDao(): RecorrenciaDao
    abstract fun orcamentoDao(): OrcamentoDao
    abstract fun metaDao(): MetaDao
    abstract fun aporteMetaDao(): AporteMetaDao
    abstract fun auditoriaDao(): AuditoriaDao
    abstract fun backupMetadadosDao(): BackupMetadadosDao
    abstract fun outboxDao(): OutboxDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        @Volatile
        private var INSTANCE: LuminousWalletDatabase? = null

        fun obterInstancia(context: Context): LuminousWalletDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return@synchronized it }
                val instancia = Room.databaseBuilder(
                    context.applicationContext,
                    LuminousWalletDatabase::class.java,
                    "luminous_wallet.db"
                )
                    .addCallback(DatabaseCallback(context.applicationContext))
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                INSTANCE = instancia
                instancia
            }
        }

        private class DatabaseCallback(private val context: Context) : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                categoriasPadrao().forEach { categoria ->
                    db.execSQL(
                        "INSERT INTO categorias (id, nome, tipo, arquivada, proprietario_id) VALUES (?, ?, ?, 0, ?)",
                        arrayOf(categoria.id, categoria.nome, categoria.tipo.name, categoria.proprietarioId)
                    )
                }
            }
        }

        /**
         * RF-04 e RF-05: Categorias padrão no primeiro uso.
         */
        suspend fun popularCategoriasPadrao(categoriaDao: CategoriaDao, proprietarioId: String = PROPRIETARIO_PADRAO) {
            categoriasPadrao().forEach { categoriaDao.salvar(it.copy(proprietarioId = proprietarioId)) }
        }

        private fun categoriasPadrao(): List<CategoriaEntity> =
            listOf("Alimentação", "Moradia", "Transporte", "Lazer", "Saúde", "Educação", "Compras", "Ajuste de saldo").map {
                CategoriaEntity(UUID.randomUUID().toString(), it, TipoCategoria.DESPESA, false, "local_usuario")
            } + listOf("Salário", "Rendimentos", "Outras Receitas", "Ajuste de saldo").map {
                CategoriaEntity(UUID.randomUUID().toString(), it, TipoCategoria.RECEITA, false, "local_usuario")
            }

        // Conflitos antigos interrompem a migração inteira, preservando todos os registros.
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS index_lancamentos_chave_idempotencia")
                db.execSQL("CREATE UNIQUE INDEX index_lancamentos_chave_idempotencia ON lancamentos(chave_idempotencia)")
                db.execSQL("DROP INDEX IF EXISTS index_lancamentos_recorrencia_id_data")
                db.execSQL("CREATE UNIQUE INDEX index_lancamentos_recorrencia_id_data ON lancamentos(recorrencia_id, data)")
                db.execSQL("DROP INDEX IF EXISTS index_lancamentos_plano_parcelas_id_numero_parcela")
                db.execSQL("CREATE UNIQUE INDEX index_lancamentos_plano_parcelas_id_numero_parcela ON lancamentos(plano_parcelas_id, numero_parcela)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS outbox_commands (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        idempotency_key TEXT NOT NULL,
                        local_number INTEGER NOT NULL,
                        command_json TEXT NOT NULL,
                        state TEXT NOT NULL
                    )
                """)
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS sync_state (
                        id TEXT PRIMARY KEY NOT NULL,
                        area_id TEXT NOT NULL,
                        device_id TEXT NOT NULL,
                        write_generation INTEGER NOT NULL,
                        last_financial_revision INTEGER NOT NULL,
                        changelog_cursor INTEGER NOT NULL
                    )
                """)
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lancamentos_conta_destino_id_data ON lancamentos(conta_destino_id, data)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lancamentos_excluido_data ON lancamentos(excluido, data)")
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lancamentos ADD COLUMN encargos INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE lancamentos ADD COLUMN ajuste_saldo INTEGER NOT NULL DEFAULT 0")
                db.execSQL("""
                    UPDATE lancamentos SET ajuste_saldo = 1
                    WHERE descricao = 'Ajuste de saldo manual' AND conta_id IS NOT NULL AND cartao_id IS NULL
                      AND tipo IN ('RECEITA', 'DESPESA')
                      AND categoria_id IN (SELECT id FROM categorias WHERE LOWER(nome) = 'ajuste de saldo')
                """.trimIndent())
            }
        }
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE lancamentos ADD COLUMN vinculo_id TEXT")
                db.execSQL("ALTER TABLE aportes_meta ADD COLUMN conta_reserva_id TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_lancamentos_vinculo_id ON lancamentos(vinculo_id)")
            }
        }
    }
}
