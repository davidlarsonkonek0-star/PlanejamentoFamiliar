package br.com.luminous.wallet

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.ui.AppContainer

class PilotoTestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, PilotoTestApplication::class.java.name, context)

    override fun newActivity(cl: ClassLoader, className: String, intent: Intent): Activity =
        if (className == MainActivity::class.java.name && InstrumentationRegistry.getArguments().getString("fonte") == "ampliada") {
            AtividadeFonteAmpliada()
        } else super.newActivity(cl, className, intent)
}

private class AtividadeFonteAmpliada : MainActivity() {
    override fun attachBaseContext(newBase: Context) {
        val configuracao = Configuration(newBase.resources.configuration).apply { fontScale = 1.3f }
        super.attachBaseContext(newBase.createConfigurationContext(configuracao))
    }
}

/** Os testes de tela usam banco em memória e preferências próprias, sem tocar na base instalada. */
class PilotoTestApplication : WalletApplication() {
    override val executarTarefasAutomaticas = false
    override val container: AppContainer by lazy {
        AppContainer(this, Room.inMemoryDatabaseBuilder(this, LuminousWalletDatabase::class.java).build())
    }
    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = super.getSharedPreferences("teste_piloto_$name", mode)
}

