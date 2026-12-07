package br.com.luminous.wallet

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @Test fun migrate2ToCurrent() = validarMigracao(2)
    @Test fun migrate3ToCurrent() = validarMigracao(3)
    @Test fun migrate4ToCurrent() = validarMigracao(4)
    @Test fun migrate5ToCurrent() = validarMigracao(5)

    private fun validarMigracao(versao: Int) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val nome = "migracao-${UUID.randomUUID()}.db"
        criarBancoLegado(context, nome, versao)
        val db = abrirBancoMigrado(context, nome)
        try {
            assertTrue(db.contaDao().obterTodas(true).isEmpty())
        } finally {
            db.close()
            context.deleteDatabase(nome)
        }
    }
}

internal fun abrirBancoMigrado(context: Context, nome: String) =
    Room.databaseBuilder(context, LuminousWalletDatabase::class.java, nome)
        .addMigrations(
            LuminousWalletDatabase.MIGRATION_1_2,
            LuminousWalletDatabase.MIGRATION_2_3,
            LuminousWalletDatabase.MIGRATION_3_4,
            LuminousWalletDatabase.MIGRATION_4_5,
            LuminousWalletDatabase.MIGRATION_5_6
        ).build()

internal fun criarBancoLegado(
    context: Context,
    nome: String,
    versao: Int,
    preparar: (SupportSQLiteDatabase) -> Unit = {}
) {
    val schema = InstrumentationRegistry.getInstrumentation().context.assets
        .open("br.com.luminous.wallet.dados.banco.LuminousWalletDatabase/$versao.json")
        .bufferedReader().use { JsonParser.parseString(it.readText()).asJsonObject.getAsJsonObject("database") }
    val config = SupportSQLiteOpenHelper.Configuration.builder(context).name(nome)
        .callback(object : SupportSQLiteOpenHelper.Callback(versao) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                schema.getAsJsonArray("entities").forEach { entidade ->
                    val dados = entidade.asJsonObject
                    val tabela = dados.get("tableName").asString
                    db.execSQL(dados.get("createSql").asString.replace("\${TABLE_NAME}", tabela))
                    dados.getAsJsonArray("indices")?.forEach { indice ->
                        db.execSQL(indice.asJsonObject.get("createSql").asString.replace("\${TABLE_NAME}", tabela))
                    }
                }
                schema.getAsJsonArray("setupQueries").forEach { db.execSQL(it.asString) }
                preparar(db)
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()
    FrameworkSQLiteOpenHelperFactory().create(config).use { it.writableDatabase }
}
