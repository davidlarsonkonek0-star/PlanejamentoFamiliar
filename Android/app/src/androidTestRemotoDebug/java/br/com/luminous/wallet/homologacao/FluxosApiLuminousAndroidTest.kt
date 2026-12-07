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
import java.time.LocalDate
import java.util.UUID

/**
 * Percorre os fluxos do app contra a API Luminous local usando os mesmos repositórios das telas:
 * login, perfil, contas, lançamento, família (caixa, compromisso, pagamento, reembolso, convite, saída) e logout.
 */
@RunWith(AndroidJUnit4::class)
class FluxosApiLuminousAndroidTest {
    @Test fun fluxosPrincipaisFuncionamNaApiLocal() {
        assumeTrue("Gere o build com -PwalletHomologacaoUrl=http://10.0.2.2:8080/", BuildConfig.HOMOLOGACAO_URL.startsWith("http://"))
        val instrumentacao = InstrumentationRegistry.getInstrumentation()
        val contexto = instrumentacao.targetContext
        if (android.os.Build.VERSION.SDK_INT >= 37) {
            instrumentacao.uiAutomation.grantRuntimePermission(contexto.packageName, "android.permission.ACCESS_LOCAL_NETWORK")
        }
        val http = ApiHttp(BuildConfig.HOMOLOGACAO_URL)
        val perfilLocal = "teste-${UUID.randomUUID()}"
        val cofre = CofreHomologacao(contexto, http.origem, perfilLocal)
        val sessoes = SessaoRemotaRepositorio(http, cofre)

        // 1. Saúde, cadastro e login
        sessoes.testarConexao()
        val email = "android.${UUID.randomUUID().toString().take(8)}@exemplo.test"
        sessoes.cadastrar(email, "SenhaFicticia123")
        val sessao = sessoes.entrar(email, "SenhaFicticia123")
        assertEquals(email, sessao.email)
        assertEquals(sessao.sessaoId, sessoes.recuperar()?.sessaoId)

        // 2. Perfil compartilhado
        val perfis = PerfilCompartilhadoRepositorio(contexto, http, sessoes)
        val perfil = perfis.consultar(sessao)
        val publicado = perfis.publicar(sessao, perfil.copy(nome = "Teste Android", apelido = "Andro"))
        assertEquals("Teste Android", publicado.nome)

        // 3. Contas e lançamento
        val familias = FamiliasRemotasRepositorio(http, sessoes, cofre)
        familias.criarConta(sessao, "Conta Android")
        val contas = ContasRemotasRepositorio(http)
        val conta = contas.listar(sessao).single()
        val lancamentos = LancamentosRemotosRepositorio(http, sessoes, cofre)
        val hoje = LocalDate.now()
        val comando = lancamentos.preparar(sessao, conta, NaturezaApi.RECEITA, 50_00, hoje, hoje, "Teste")
        lancamentos.enviar(sessao, comando)
        assertEquals(EstadoComando.CONFIRMADO, lancamentos.ultimo(sessao)?.estado)
        assertEquals(50_00L, contas.listar(sessao).single().saldoCentavos)

        // 4. Família: criar, caixa, compromisso, pagamento, reembolso e convite
        http.post("/familias", JSONObject().put("nome", "Família Android").toString(), sessoes.csrf(sessao), sessao.cookie,
            UUID.randomUUID().toString())
        val familia = familias.listar(sessao).single()
        familias.caixa(sessao, familia)
        http.post("/familias/${familia.id}/compromissos", JSONObject().put("nome", "Luz").put("valorCentavos", "2000")
            .put("vencimento", hoje.plusDays(5).toString()).toString(), sessoes.csrf(sessao), sessao.cookie, UUID.randomUUID().toString())
        val compromisso = familias.compromissos(sessao, familia).single()
        familias.pagar(sessao, familia, compromisso, contas.listar(sessao).single(), 2000, true, hoje)
        assertEquals(0L, familias.compromissos(sessao, familia).sumOf { it.aberto })
        assertTrue(familias.reembolsos(sessao, familia).isNotEmpty())
        familias.emitirConvite(sessao, familia)

        // 5. Logout
        sessoes.sair(sessao)
        assertEquals(null, sessoes.recuperar())
    }
}
