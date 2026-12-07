package br.com.luminous.wallet.homologacao

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.BuildConfig
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Confere o app falando com a API Luminous local (PlanejamentoFamiliar via Docker),
 * vista pelo emulador em http://10.0.2.2:8080/. Só roda quando o build aponta para ela.
 */
@RunWith(AndroidJUnit4::class)
class ApiLuminousLocalAndroidTest {
    @Test fun saudeCadastroLoginEContasComJwt() {
        assumeTrue("Gere o build com -PwalletHomologacaoUrl=http://10.0.2.2:8080/", BuildConfig.HOMOLOGACAO_URL.startsWith("http://"))
        if (android.os.Build.VERSION.SDK_INT >= 37) { // Android 17+ bloqueia a rede local sem esta permissão.
            val instrumentacao = InstrumentationRegistry.getInstrumentation()
            instrumentacao.uiAutomation.grantRuntimePermission(instrumentacao.targetContext.packageName,
                "android.permission.ACCESS_LOCAL_NETWORK")
        }
        val api = ApiHttp(BuildConfig.HOMOLOGACAO_URL)
        assertTrue(api.jwt)

        assertEquals("online", api.get("/saude").corpo.getString("status"))

        val email = "android.${UUID.randomUUID().toString().take(8)}@exemplo.test"
        val credenciais = JSONObject().put("email", email).put("senha", "SenhaFicticia123")
        val semCsrf = Csrf("", "")
        api.post("/auth/cadastros", credenciais.toString(), semCsrf)

        val login = api.post("/auth/sessoes", credenciais.put("nomeDispositivo", "Teste Android").toString(), semCsrf).corpo
        assertEquals(email, login.getJSONObject("identidade").getString("email"))
        val token = login.getString("token")

        val contas = api.get("/me/contas?offset=0&limit=100", token).corpo
        assertTrue(contas.has("itens"))
    }
}
