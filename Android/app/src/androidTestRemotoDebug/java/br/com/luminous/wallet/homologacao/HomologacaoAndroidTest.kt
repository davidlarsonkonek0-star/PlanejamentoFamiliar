package br.com.luminous.wallet.homologacao

import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import androidx.core.widget.NestedScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.Visibility
import androidx.test.espresso.matcher.ViewMatchers.hasErrorText
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withHint
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.BuildConfig
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.WalletApplication
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dominio.modelo.PROPRIETARIO_PADRAO
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.json.JSONObject
import java.time.LocalDate
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.not
import org.hamcrest.Matchers.startsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class HomologacaoAndroidTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun primeiroCadastroVinculaPerfilEUsaMesmaContaEmOutraSessao() {
        val argumentos = InstrumentationRegistry.getArguments()
        val email = requireNotNull(argumentos.getString("emailContaUnica"))
        val senha = requireNotNull(argumentos.getString("senhaContaUnica"))
        val conta = (contexto.applicationContext as WalletApplication).contaLuminous
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withId(R.id.criar_conta_luminous)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.email_conta_luminous)).inRoot(isDialog()).perform(scrollTo(), replaceText(email))
            onView(withId(R.id.senha_conta_luminous)).inRoot(isDialog()).perform(scrollTo(), replaceText(senha))
            onView(withId(R.id.nome_perfil)).inRoot(isDialog()).perform(scrollTo(), replaceText("Pessoa de teste"))
            onView(withId(R.id.apelido_perfil)).inRoot(isDialog()).perform(scrollTo(), replaceText("Teste"))
            onView(withId(R.id.nova_senha)).inRoot(isDialog()).perform(scrollTo(), replaceText("02468"))
            onView(withId(R.id.confirmar_senha)).inRoot(isDialog()).perform(scrollTo(), replaceText("02468"))
            onView(withText("Criar perfil")).inRoot(isDialog()).perform(acionar())
            aguardarVisivel(R.id.nav_familia)
            val perfil = SegurancaUtils.obterProprietarioAtivo(contexto)
            val vinculo = requireNotNull(conta.vinculo(perfil))
            assertEquals(email, vinculo.email)
            assertEquals("Teste", SegurancaUtils.perfil(contexto, perfil).apelido)
            val externa = conta.repositorio("teste-sessao-independente")
            val sessao = externa.entrar(email, senha)
            try {
                assertEquals(vinculo.id, conta.http.get("/me", sessao.cookie).corpo.getString("id"))
                val repo = conta.perfilCompartilhado(perfil)
                val perfilRemoto = repo.consultar(sessao)
                assertEquals("Pessoa de teste", perfilRemoto.nome)
                val imagem = android.graphics.Bitmap.createBitmap(2, 2, android.graphics.Bitmap.Config.ARGB_8888)
                val bytes = java.io.ByteArrayOutputStream().also {
                    check(imagem.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                }.toByteArray()
                imagem.recycle()
                val foto = FotoCompartilhada("image/png", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
                val atualizado = repo.publicar(sessao, perfilRemoto.copy(apelido = "No painel", foto = foto))
                assertEquals(perfilRemoto.revisao + 1, atualizado.revisao)
                assertEquals(409, assertThrows(FalhaApi::class.java) {
                    repo.publicar(sessao, perfilRemoto.copy(apelido = "Revisão antiga"))
                }.status)
                repo.aplicarNoAparelho(perfil, atualizado)
                assertEquals("No painel", SegurancaUtils.perfil(contexto, perfil).apelido)
                assertTrue(requireNotNull(SegurancaUtils.perfil(contexto, perfil).foto).endsWith(".jpg"))
                val semFoto = repo.publicar(sessao, atualizado.copy(foto = null))
                repo.aplicarNoAparelho(perfil, semFoto)
                assertNull(SegurancaUtils.perfil(contexto, perfil).foto)
            } finally { externa.sair(sessao) }
            onView(withId(R.id.nav_familia)).perform(acionar())
            onView(withId(R.id.abrir_familia_remota)).perform(acionar())
            aguardarTexto(contexto.getString(R.string.familia_sem_vinculo))
            onView(withId(R.id.sair_api)).perform(rolarNoPainel(), acionar())
            aguardarTexto("Sessão remota encerrada.")
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withText(R.string.conta_luminous_usar_senha)).inRoot(isDialog()).perform(acionar())
            onView(withId(R.id.senha_conta_luminous)).inRoot(isDialog()).perform(scrollTo(), replaceText(senha))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(acionar())
            aguardarVisivel(R.id.nav_familia)
            assertEquals(PROPRIETARIO_PADRAO, SegurancaUtils.obterProprietarioAtivo(contexto))
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withText(R.string.conta_esqueci_pin)).inRoot(isDialog()).perform(acionar())
            onView(withId(R.id.senha_conta_luminous)).inRoot(isDialog()).perform(scrollTo(), replaceText("senha-ficticia-incorreta"))
            onView(withId(R.id.pin_recuperacao)).inRoot(isDialog()).perform(scrollTo(), replaceText("01357"))
            onView(withId(R.id.confirmacao_pin_recuperacao)).inRoot(isDialog()).perform(scrollTo(), replaceText("01357"))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(acionar())
            aguardar { onView(withId(R.id.erro_conta)).inRoot(isDialog()).check(matches(withText("Credenciais inválidas."))) }
            onView(withId(R.id.senha_conta_luminous)).inRoot(isDialog()).perform(scrollTo(), replaceText(senha))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(acionar())
            aguardarVisivel(R.id.nav_familia)
            assertTrue(SegurancaUtils.verificarCredencial(contexto, PROPRIETARIO_PADRAO, "01357"))
            assertEquals("No painel", SegurancaUtils.perfil(contexto, PROPRIETARIO_PADRAO).apelido)
        }
        val revogada = requireNotNull(conta.recuperar(PROPRIETARIO_PADRAO))
        conta.http.post("/me/sessoes/atual/revogar", null, conta.repositorio(PROPRIETARIO_PADRAO).csrf(revogada), revogada.cookie)
        ActivityScenario.launch(MainActivity::class.java).use {
            onView(withHint("PIN local")).inRoot(isDialog()).perform(replaceText("01357"))
            onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(acionar())
            aguardarVisivel(R.id.nav_familia)
            onView(withId(R.id.nav_familia)).perform(acionar())
            onView(withId(R.id.pedir_entrada_familia)).perform(acionar())
            aguardarTexto("Confirme a senha da conta vinculada")
            onView(withId(R.id.email_api)).check(matches(allOf(withText(email), not(isEnabled()))))
            entrar(email, senha)
            onView(withHint("Código completo da família")).inRoot(isDialog()).check(matches(isDisplayed()))
        }
    }

    @Test fun conexaoHttpsComCertificadoConfigurado() {
        val http = ApiHttp(BuildConfig.HOMOLOGACAO_URL, BuildConfig.HOMOLOGACAO_CERTIFICADO)
        val resposta = http.get("/auth/csrf")
        assertTrue(resposta.corpo.getString("requestToken").isNotBlank())
    }

    @Test fun loginIsoladoELancamentoIdempotenteViaUsb() {
        val argumentos = InstrumentationRegistry.getArguments()
        val azul = requireNotNull(argumentos.getString("emailAzul"))
        val verde = requireNotNull(argumentos.getString("emailVerde"))
        abrirHomologacao().use {
            onView(withId(R.id.testar_conexao)).perform(acionar())
            aguardarTexto("Conexão HTTPS com a API confirmada.")

            entrar(azul, "senha-incorreta-ficticia")
            aguardarTexto("Credenciais inválidas.")
            entrar(azul, requireNotNull(argumentos.getString("senhaAzul")))
            aguardarTexto("Saldo no servidor: ")
            onView(withText(containsString("Conta Verde"))).check(doesNotExist())
            onView(withText(allOf(startsWith("Conta Azul"), containsString("100,00")))).check(matches(isDisplayed()))

            onView(withText("Registrar em Conta Azul")).perform(scrollTo(), acionar())
            onView(withHint("Valor em reais")).inRoot(isDialog()).perform(replaceText("12,34"))
            onView(withText("Registrar")).inRoot(isDialog()).perform(acionar())
            aguardarTexto("87,66")
            val recibo = resultado()
            assertTrue(recibo.startsWith("Lançamento confirmado pelo servidor."))
            onView(withId(R.id.reenviar_api)).perform(scrollTo(), acionar())
            aguardar { onView(withId(R.id.reenviar_api)).check(matches(isEnabled())) }
            aguardarTexto("87,66")
            assertEquals(recibo, resultado())

            onView(withId(R.id.sair_api)).perform(scrollTo(), acionar())
            aguardarTexto("Sessão remota encerrada.")
            onView(withId(R.id.email_api)).check(matches(allOf(withText(azul), not(isEnabled()))))
            val conta = (contexto.applicationContext as WalletApplication).contaLuminous
            val perfil = SegurancaUtils.obterProprietarioAtivo(contexto)
            assertThrows(ContaDiferenteDoPerfil::class.java) {
                conta.entrar(verde, requireNotNull(argumentos.getString("senhaVerde")), perfil)
            }
            assertEquals(azul, conta.vinculo(perfil)?.email)
            assertNull(conta.recuperar(perfil))
        }
    }

    @Test fun informaIndisponibilidadeSemTunel() {
        abrirHomologacao().use {
            onView(withId(R.id.testar_conexao)).perform(acionar())
            aguardarTexto("Não foi possível conectar à API de homologação.")
        }
    }

    @Test fun atalhoDaFamiliaAbreFormularioDeCodigoDepoisDoLogin() {
        val argumentos = InstrumentationRegistry.getArguments()
        abrirCarteira().use {
            onView(withId(R.id.nav_familia)).perform(acionar())
            onView(withId(R.id.abrir_familia_remota)).check(matches(isDisplayed()))
            onView(withText("Acertar Contas")).check(doesNotExist())
            onView(withText("Gasto Coletivo")).check(doesNotExist())
            onView(withText(R.string.familia_caixa_resumo)).check(doesNotExist())
            onView(withId(R.id.pedir_entrada_familia)).perform(acionar())
            aguardarVisivel(R.id.entrar_api)
            onView(withHint("Código completo da família")).check(doesNotExist())

            entrar(requireNotNull(argumentos.getString("emailVerde")), requireNotNull(argumentos.getString("senhaVerde")))
            onView(withHint("Código completo da família")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText("Ler QR")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText("Enviar pedido")).inRoot(isDialog()).perform(acionar())
            onView(withHint("Código completo da família")).inRoot(isDialog()).check(matches(hasErrorText("Preencha este campo.")))
            onView(withText(R.string.cancelar)).inRoot(isDialog()).perform(acionar())
            aguardarTexto(contexto.getString(R.string.familia_sem_vinculo))
            onView(withId(R.id.sair_api)).perform(scrollTo(), acionar())
            aguardarTexto("Sessão remota encerrada.")
        }
    }

    @Test fun pedidoDiretoExibeAprovacaoERecusaDoPainel() {
        val argumentos = InstrumentationRegistry.getArguments()
        val aprovar = requireNotNull(argumentos.getString("apelidoAprovacao"))
        val recusar = requireNotNull(argumentos.getString("apelidoRecusa"))
        val nomeAprovado = requireNotNull(argumentos.getString("nomeFamiliaAprovada"))
        val nomeRecusado = requireNotNull(argumentos.getString("nomeFamiliaRecusada"))
        abrirCarteira().use {
            onView(withId(R.id.nav_familia)).perform(acionar())
            onView(withId(R.id.abrir_familia_remota)).perform(acionar())
            aguardarVisivel(R.id.entrar_api)
            entrar(requireNotNull(argumentos.getString("emailVerde")), requireNotNull(argumentos.getString("senhaVerde")))
            pedirDireto(aprovar)
            onView(withText("Abrir $nomeAprovado")).check(doesNotExist())
            aguardarDecisao(aprovar, "Aprovado")
            onView(withText("Abrir $nomeAprovado")).perform(scrollTo()).check(matches(isDisplayed()))
            pedirDireto(recusar)
            aguardarDecisao(recusar, "Recusado")
            onView(withText("Abrir $nomeRecusado")).check(doesNotExist())
            onView(withText("Abrir $nomeAprovado")).perform(scrollTo(), acionar())
            val sair = onView(withText("Sair desta família"))
            aguardar { sair.check(matches(allOf(isEnabled(), isDisplayed()))) }
            onView(withText(R.string.familia_caixa_resumo)).check(doesNotExist())
            sair.perform(acionar())
            onView(withText("Sair da família")).inRoot(isDialog()).perform(acionar())
            aguardar { onView(withText("Abrir $nomeAprovado")).check(doesNotExist()) }
        }
    }

    @Test fun administradorEmiteConviteEmQr() {
        val argumentos = InstrumentationRegistry.getArguments()
        val nome = requireNotNull(argumentos.getString("nomeFamiliaQr"))
        abrirCarteira().use {
            onView(withId(R.id.nav_familia)).perform(acionar())
            onView(withId(R.id.abrir_familia_remota)).perform(acionar())
            aguardarVisivel(R.id.entrar_api)
            entrar(requireNotNull(argumentos.getString("emailAzul")), requireNotNull(argumentos.getString("senhaAzul")))
            aguardar { onView(withText("Abrir $nome")).check(matches(isEnabled())) }
            onView(withText("Abrir $nome")).perform(rolarNoPainel(), acionar())
            aguardar { onView(withText("Gerar QR de entrada")).check(matches(isEnabled())) }
            onView(withText(R.string.familia_caixa_resumo)).perform(rolarNoPainel()).check(matches(isDisplayed()))
            onView(withText(startsWith("Saldo do caixa")))
                .perform(rolarNoPainel()).check(matches(isDisplayed()))
            onView(withText("Gerar QR de entrada")).perform(rolarNoPainel(), acionar())
            onView(withText("Gerar QR")).inRoot(isDialog()).perform(acionar())
            val codigoQr = onView(withContentDescription("QR Code de entrada da família")).inRoot(isDialog())
            aguardar { codigoQr.check(matches(isDisplayed())) }
            var codigo = ""
            codigoQr.check { view, erro ->
                if (erro != null) throw erro
                val bitmap = ((view as ImageView).drawable as BitmapDrawable).bitmap
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                val fonte = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
                codigo = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(fonte))).text
            }
            assertTrue(FORMATO_CODIGO_FAMILIA.matches(codigo))
            onView(withText(codigo)).inRoot(isDialog()).check(matches(isDisplayed()))
        }
    }

    @Test fun pedidoDiretoSobreviveAFalhaDeRedeEReenviaUmaVez() {
        val argumentos = InstrumentationRegistry.getArguments()
        val apelido = requireNotNull(argumentos.getString("apelidoReenvio"))
        val idPerfil = UUID.randomUUID().toString()
        val http = ApiHttp(BuildConfig.HOMOLOGACAO_URL, BuildConfig.HOMOLOGACAO_CERTIFICADO)
        val cofre = CofreHomologacao(contexto, http.origem, idPerfil)
        val sessoes = SessaoRemotaRepositorio(http, cofre)
        val sessao = sessoes.entrar(requireNotNull(argumentos.getString("emailVerde")), requireNotNull(argumentos.getString("senhaVerde")))
        try {
            val online = FamiliasRemotasRepositorio(http, sessoes, cofre)
            val familia = online.encontrar(sessao, apelido, 0).familias.single { it.apelido == apelido }
            val semRede = ApiHttp("https://localhost:1/")
            val offline = FamiliasRemotasRepositorio(semRede, SessaoRemotaRepositorio(semRede, cofre), cofre)
            val falha = assertThrows(FalhaApi::class.java) { offline.solicitarDireto(sessao, familia) }
            assertNull(falha.status)

            val reaberto = FamiliasRemotasRepositorio(http, sessoes, CofreHomologacao(contexto, http.origem, idPerfil))
            val pendente = requireNotNull(offline.pendente(sessao))
            assertEquals(pendente, reaberto.pendente(sessao))
            reaberto.reenviar(sessao)
            assertNull(reaberto.pendente(sessao))
            assertEquals("PENDENTE", reaberto.pedidos(sessao).single { it.familiaId == familia.id }.estado)
        } finally {
            sessoes.sair(sessao)
        }
    }

    @Test fun pagamentoPendenteReabreCofreERespeitaRevogacao() {
        val perfil = UUID.randomUUID().toString()
        val cliente = ApiHttp(BuildConfig.HOMOLOGACAO_URL, BuildConfig.HOMOLOGACAO_CERTIFICADO)
        val cofre = CofreHomologacao(contexto, cliente.origem, perfil)
        val sessoes = SessaoRemotaRepositorio(cliente, cofre)
        val cofreSecundario = CofreHomologacao(contexto, cliente.origem, UUID.randomUUID().toString())
        val sessoesSecundarias = SessaoRemotaRepositorio(cliente, cofreSecundario)
        val email = "pagamento-${UUID.randomUUID()}@example.test"
        val senha = "Teste ${UUID.randomUUID()}"
        sessoes.cadastrar(email, senha)
        val primeira = sessoes.entrar(email, senha)
        val segunda = sessoesSecundarias.entrar(email, senha)
        fun post(caminho: String, corpo: JSONObject, sessao: SessaoApi = segunda): JSONObject =
            cliente.post(caminho, corpo.toString(), sessoesSecundarias.csrf(sessao), sessao.cookie,
                UUID.randomUUID().toString()).corpo.getJSONObject("recurso")
        try {
            val repositorio = FamiliasRemotasRepositorio(cliente, sessoes, cofre)
            val conta = post("/me/contas", JSONObject().put("nome", "Conta do teste").put("tipo", "CORRENTE")
                .put("saldoInicialCentavos", "10000"))
            val familiaId = post("/familias", JSONObject().put("nome", "Casa do teste")
                .put("fusoHorario", "America/Sao_Paulo")).getString("id")
            val familia = repositorio.listar(primeira).single { it.id == familiaId }
            val dia = LocalDate.now()
            post("/familias/$familiaId/compromissos", JSONObject().put("nome", "Compromisso do teste")
                .put("valorCentavos", "1234").put("vencimento", dia.toString()))
            val compromisso = repositorio.compromissos(primeira, familia).single()
            val contaApi = ContasRemotasRepositorio(cliente).listar(primeira).single { it.id == conta.getString("id") }
            val semRede = ApiHttp("https://localhost:1/")
            val offline = FamiliasRemotasRepositorio(semRede, SessaoRemotaRepositorio(semRede, cofre), cofre)
            val falha = assertThrows(FalhaApi::class.java) {
                offline.pagar(primeira, familia, compromisso, contaApi, 1234, true, dia)
            }
            assertNull(falha.status)
            val pendente = requireNotNull(offline.pendente(primeira))
            val reaberto = FamiliasRemotasRepositorio(cliente, sessoes, CofreHomologacao(contexto, cliente.origem, perfil))
            assertEquals(pendente, reaberto.pendente(primeira))
            assertNull(FamiliasRemotasRepositorio(cliente, sessoesSecundarias, cofreSecundario).pendente(segunda))

            // A confirmação chega ao servidor, mas não é entregue ao repositório que guardou a intenção.
            cliente.post(pendente.caminho, pendente.corpo, sessoes.csrf(primeira), primeira.cookie, pendente.chave)
            cliente.post("/me/sessoes/${primeira.sessaoId}/revogar", null, sessoesSecundarias.csrf(segunda), segunda.cookie)
            assertEquals(401, assertThrows(FalhaApi::class.java) { reaberto.reenviar(primeira) }.status)
            assertEquals(pendente, reaberto.pendente(segunda))

            val novaSessao = sessoes.entrar(email, senha)
            try {
                reaberto.reenviar(novaSessao)
                assertNull(reaberto.pendente(novaSessao))
                assertEquals(0L, reaberto.compromissos(novaSessao, familia).single().aberto)
                assertEquals(1234L, reaberto.reembolsos(novaSessao, familia).single().devido)
                val transacoes = cliente.get("/familias/$familiaId/pagamentos", novaSessao.cookie).corpo.getJSONArray("itens")
                assertEquals(1, transacoes.length())
            } finally {
                sessoes.sair(novaSessao)
            }
        } finally {
            sessoesSecundarias.sair(segunda)
        }
    }

    private fun pedirDireto(apelido: String) {
        aguardarTexto("Encontrar família")
        onView(withText("Encontrar família")).perform(scrollTo(), acionar())
        aguardar { onView(withHint("Nome da família")).check(matches(isDisplayed())) }
        onView(withHint("Nome da família")).perform(scrollTo(), replaceText(apelido))
        onView(withText("Buscar")).perform(scrollTo(), acionar())
        val pedido = onView(withContentDescription("Pedir entrada em $apelido"))
        aguardar { pedido.check(matches(isEnabled())) }
        pedido.perform(scrollTo(), acionar())
        aguardar { onView(withText("$apelido · Aguardando aprovação")).perform(scrollTo()).check(matches(isDisplayed())) }
    }

    private fun aguardarDecisao(apelido: String, resultado: String) {
        val prazo = SystemClock.uptimeMillis() + 150_000
        while (SystemClock.uptimeMillis() < prazo) {
            try {
                onView(withText("$apelido · $resultado")).perform(scrollTo()).check(matches(isDisplayed()))
                return
            } catch (_: NoMatchingViewException) {
                SystemClock.sleep(600)
            }
        }
        throw AssertionError("O painel não retornou a decisão esperada.")
    }

    private fun abrirHomologacao(): ActivityScenario<MainActivity> {
        val principal = abrirCarteira()
        try {
            onView(withId(R.id.nav_mais)).perform(acionar())
            onView(withId(R.id.item_homologacao_api)).perform(scrollTo(), acionar())
            aguardarVisivel(R.id.testar_conexao)
            return principal
        } catch (erro: Throwable) {
            principal.close()
            throw erro
        }
    }

    private fun abrirCarteira(): ActivityScenario<MainActivity> {
        SegurancaUtils.salvarProprietarioAtivo(contexto, PROPRIETARIO_PADRAO)
        SegurancaUtils.salvarPin(contexto, PROPRIETARIO_PADRAO, "2468")
        val principal = ActivityScenario.launch(MainActivity::class.java)
        try {
            onView(withHint("PIN de 4 dígitos")).inRoot(isDialog()).perform(replaceText("2468"))
            onView(withText("Desbloquear")).inRoot(isDialog()).perform(acionar())
            aguardarVisivel(R.id.nav_mais)
            return principal
        } catch (erro: Throwable) {
            principal.close()
            throw erro
        }
    }

    private fun entrar(email: String, senha: String) {
        val campo = onView(withId(R.id.email_api))
        var editavel = false
        campo.check { view, erro ->
            if (erro != null) throw erro
            editavel = view.isEnabled
            if (!editavel) assertEquals(email, (view as android.widget.EditText).text.toString())
        }
        if (editavel) campo.perform(scrollTo(), replaceText(email))
        onView(withId(R.id.senha_api)).perform(scrollTo(), replaceText(senha))
        onView(withId(R.id.entrar_api)).perform(scrollTo(), acionar())
    }

    private fun aguardarTexto(parte: String) = aguardar {
        onView(withText(containsString(parte))).check(matches(isDisplayed()))
    }

    private fun aguardarVisivel(id: Int) = aguardar { onView(withId(id)).check(matches(isDisplayed())) }

    private fun resultado(): String {
        var texto = ""
        onView(withId(R.id.resultado_api)).check { view, erro ->
            if (erro != null) throw erro
            texto = (view as android.widget.TextView).text.toString()
        }
        return texto
    }

    private fun aguardar(verificar: () -> Unit) {
        val limite = SystemClock.uptimeMillis() + 16_000
        while (true) {
            try { verificar(); return }
            catch (erro: NoMatchingViewException) { if (SystemClock.uptimeMillis() >= limite) throw erro }
            catch (erro: AssertionError) { if (SystemClock.uptimeMillis() >= limite) throw erro }
            SystemClock.sleep(50)
        }
    }

    private fun rolarNoPainel(): ViewAction = object : ViewAction {
        override fun getConstraints() = withEffectiveVisibility(Visibility.VISIBLE)
        override fun getDescription() = "rolar o painel até o controle"
        override fun perform(ui: UiController, view: View) {
            val painel = view.rootView.findViewById<NestedScrollView>(R.id.homologacao_scroll)
            val area = Rect(0, 0, view.width, view.height)
            painel.offsetDescendantRectToMyCoords(view, area)
            painel.scrollTo(0, area.centerY() - painel.height / 2)
            ui.loopMainThreadUntilIdle()
        }
    }

    // A interface do Android de teste pode bloquear a injeção de toque pelo Espresso.
    private fun acionar(): ViewAction = object : ViewAction {
        override fun getConstraints() = allOf(isDisplayed(), isEnabled())
        override fun getDescription() = "acionar controle"
        override fun perform(ui: UiController, view: View) {
            check(view.performClick())
            ui.loopMainThreadUntilIdle()
        }
    }
}
