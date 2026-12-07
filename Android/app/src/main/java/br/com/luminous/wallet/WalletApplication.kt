package br.com.luminous.wallet

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import br.com.luminous.wallet.ui.AppContainer
import br.com.luminous.wallet.homologacao.ContaLuminous

open class WalletApplication : Application() {
    open val executarTarefasAutomaticas = true
    open val container: AppContainer by lazy { AppContainer(this) }
    internal val contaLuminous by lazy { ContaLuminous.criar(this) }

    override fun onCreate() {
        super.onCreate()
        val prefs = getSharedPreferences("luminous_prefs", Context.MODE_PRIVATE)
        val modoDark = prefs.getInt("dark_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(modoDark)
    }
}
