package br.com.luminous.wallet

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val TEST_DB = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LuminousWalletDatabase::class.java.canonicalName
    )

    @Test
    @Throws(IOException::class)
    fun migrate2To3() {
        var db: SupportSQLiteDatabase = helper.createDatabase(TEST_DB, 2).apply {
            close()
        }

        db = helper.runMigrationsAndValidate(TEST_DB, 3, true, LuminousWalletDatabase.MIGRATION_2_3)
    }
}
