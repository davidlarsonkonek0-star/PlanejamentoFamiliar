package br.com.luminous.wallet.homologacao

import android.net.Uri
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

@RunWith(AndroidJUnit4::class)
class PilotoLanAndroidTest {
    @Test fun confirmaPedidoOuPagamentoPelaRedeLocal() {
        val argumentos = InstrumentationRegistry.getArguments()
        val email = argumentos.getString("emailPiloto")
        assumeTrue("Informe as credenciais fictícias do piloto LAN.", email != null)
        val api = ApiHttp(BuildConfig.HOMOLOGACAO_URL, BuildConfig.HOMOLOGACAO_CERTIFICADO)
        val familia = requireNotNull(argumentos.getString("familiaPiloto"))
        val nome = requireNotNull(argumentos.getString("nomePiloto"))
        fun csrf(cookie: String? = null): Csrf {
            val resposta = api.get("/auth/csrf", cookie)
            return Csrf(resposta.corpo.getString("requestToken"), resposta.cookies.getValue(COOKIE_CSRF))
        }

        val dados = JSONObject().put("email", email).put("senha", argumentos.getString("senhaPiloto"))
            .put("nomeDispositivo", "Verificação LAN Android")
        val login = api.post("/auth/sessoes", dados.toString(), csrf())
        val cookie = login.cookies.getValue(COOKIE_SESSAO)
        val sessao = login.corpo.getString("sessaoId")
        try {
            val caminho = "/familias/$familia"
            if (argumentos.getString("etapaPiloto") == "pagamento") {
                val itens = api.get("$caminho/compromissos", cookie).corpo.getJSONArray("itens")
                val compromisso = (0 until itens.length()).map(itens::getJSONObject)
                    .single { it.getString("nome") == "Compromisso de verificação LAN" }
                assertEquals("3000", compromisso.getString("pagoCentavos"))
                assertEquals("5000", compromisso.getString("abertoCentavos"))
            } else {
                val encontrados = api.get("/familias/descoberta?busca=${Uri.encode(nome)}", cookie)
                    .corpo.getJSONArray("itens")
                assertTrue((0 until encontrados.length()).any { encontrados.getJSONObject(it).getString("id") == familia })
                val chave = UUID.randomUUID().toString()
                val pedido = api.post("$caminho/solicitacoes-entrada/diretas", "{}", csrf(cookie), cookie, chave).corpo
                val repeticao = api.post("$caminho/solicitacoes-entrada/diretas", "{}", csrf(cookie), cookie, chave).corpo
                assertEquals("PENDENTE", pedido.getJSONObject("recurso").getString("estado"))
                assertEquals(chave, repeticao.getString("idempotencyReceipt"))
                assertEquals(pedido.getJSONObject("recurso").getString("id"), repeticao.getJSONObject("recurso").getString("id"))
            }
        } finally {
            api.post("/me/sessoes/$sessao/revogar", null, csrf(cookie), cookie)
        }
    }
}
