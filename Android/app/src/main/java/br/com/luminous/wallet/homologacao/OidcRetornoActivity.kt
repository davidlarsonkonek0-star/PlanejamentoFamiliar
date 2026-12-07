package br.com.luminous.wallet.homologacao

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import br.com.luminous.wallet.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow

class OidcRetornoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        if (intent.action == Intent.ACTION_VIEW && uri?.scheme == "br.com.luminous.wallet.oidc" &&
            uri.host == "login" && uri.path == "/retorno" && uri.fragment == null) {
            val valor = uri.getQueryParameter("codigo")
            if (valor != null && valor.length in 1..4096 && valor.all {
                    it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it == '-' || it == '_'
                }) {
                codigo.value = valor
                startActivity(Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            }
        }
        finish()
    }

    companion object {
        internal val codigo = MutableStateFlow<String?>(null)
    }
}
