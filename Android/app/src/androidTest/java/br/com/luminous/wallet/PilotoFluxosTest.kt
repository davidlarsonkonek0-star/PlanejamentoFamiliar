package br.com.luminous.wallet

import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import android.view.View
import android.widget.AdapterView
import android.widget.EditText
import androidx.test.espresso.UiController
import androidx.test.espresso.ViewAction
import androidx.lifecycle.lifecycleScope
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onData
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.*
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dominio.casodeuso.preverParcelamento
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.ui.LancamentoDialogFragment
import br.com.luminous.wallet.ui.DiarioPiloto
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.YearMonth

@RunWith(AndroidJUnit4::class)
class PilotoFluxosTest {
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PilotoTestApplication
    private val container get() = app.container
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun preparar() = runBlocking {
        container.database.limpezaDao().limpar()
        LuminousWalletDatabase.popularCategoriasPadrao(container.database.categoriaDao())
        app.getSharedPreferences("luminous_wallet_seguranca",0).edit().clear().commit()
        SegurancaUtils.salvarProprietarioAtivo(app, PROPRIETARIO_PADRAO)
        SegurancaUtils.salvarPin(app, PROPRIETARIO_PADRAO, "2468")
        app.getSharedPreferences("luminous_piloto",0).edit().clear().commit()
        app.getSharedPreferences("luminous_wallet_ultimo_uso",0).edit().clear().commit()
        Unit
    }
    @After fun fechar() { scenario?.close() }

    private fun abrir() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        desbloquear("2468")
        aguardar { it.viewModel.estado.value.dadosCarregados && !it.viewModel.carregando.value }
    }
    private fun desbloquear(pin: String) {
        onView(withHint("PIN de 4 dígitos")).inRoot(isDialog()).perform(replaceText(pin), fecharTeclado())
        onView(withText("Desbloquear")).inRoot(isDialog()).perform(clicar())
    }

    private fun abrirCartoes() {
        onView(withId(R.id.nav_lancamentos)).perform(clicar())
        onView(withId(R.id.nav_cartoes)).perform(scrollTo(), clicar())
    }

    private fun aguardar(condicao: (MainActivity) -> Boolean) {
        val limite=SystemClock.uptimeMillis()+8000
        var pronto=false
        do {
            scenario!!.onActivity { pronto=condicao(it) }
            if (pronto) return
            SystemClock.sleep(40)
        } while (SystemClock.uptimeMillis()<limite)
        fail("O estado esperado da tela não chegou no prazo.")
    }
    private fun capturar(nome: String) {
        val saida = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("screencap -p /data/local/tmp/luminous-piloto-$nome.png")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(saida).use { it.readBytes() }
    }

    private val semInjecao get() =
        InstrumentationRegistry.getArguments().getString("semInjecao") == "true"

    private fun clicar(): ViewAction {
        if (!semInjecao) return click()
        return object : ViewAction {
            override fun getConstraints() = allOf(isDisplayed(), isEnabled())
            override fun getDescription() = "ativar a ação de clique da view"

            override fun perform(ui: UiController, view: View) {
                ui.loopMainThreadUntilIdle()
                var alvo = view
                while (true) {
                    if (alvo is EditText && alvo.requestFocus()) break
                    if (alvo.performClick()) break
                    val pai = alvo.parent
                    if (pai is AdapterView<*>) {
                        val posicao = pai.getPositionForView(alvo)
                        check(posicao != AdapterView.INVALID_POSITION &&
                            pai.performItemClick(alvo, posicao, pai.getItemIdAtPosition(posicao)))
                        break
                    }
                    check(pai is View) { "A view não oferece uma ação de clique." }
                    alvo = pai
                }
                ui.loopMainThreadUntilIdle()
            }
        }
    }

    private fun fecharTeclado(): ViewAction {
        if (!semInjecao) return closeSoftKeyboard()
        return object : ViewAction {
            override fun getConstraints() = isDisplayed()
            override fun getDescription() = "ocultar o teclado da janela"

            override fun perform(ui: UiController, view: View) {
                view.context.getSystemService(InputMethodManager::class.java)
                    .hideSoftInputFromWindow(view.windowToken, 0)
                ui.loopMainThreadUntilIdle()
            }
        }
    }

    private fun criarConta() = runBlocking {
        container.gerenciarCadastrosUseCase.salvarConta(null,"Conta de teste",TipoConta.CONTA_BANCARIA,100000L).getOrThrow()
    }

    @Test fun primeiroUsoPedeContaSemCriarCarteiraAutomatica() {
        app.getSharedPreferences("luminous_wallet_seguranca", 0).edit().clear().commit()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withText("Criar perfil pessoal")).inRoot(isDialog()).check(matches(isDisplayed()))
        preencherPerfil("Pessoa de teste", "Teste")
        onView(withText("Criar perfil")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.estado.value.dadosCarregados && !it.viewModel.carregando.value }
        assertEquals("Teste", SegurancaUtils.perfis(app).single().nomeExibicao)
        capturar("primeiro_uso")
        onView(withId(R.id.btn_primeira_conta)).perform(scrollTo(),clicar())
        onView(withId(R.id.et_nome_cadastro)).perform(scrollTo(),replaceText("Minha conta"),fecharTeclado())
        onView(withId(R.id.et_saldo_cadastro)).perform(scrollTo(),replaceText("1250,50"),fecharTeclado())
        onView(withId(android.R.id.button1)).perform(clicar())
        aguardar { it.viewModel.estado.value.contas.size==1 && !it.viewModel.carregando.value }
        scenario!!.onActivity {
            assertEquals("Minha conta",it.viewModel.estado.value.contas.single().nome)
            assertEquals(125050L,it.viewModel.estado.value.resumoGeral!!.saldoTotalContas)
        }
        assertEquals(1,runBlocking { container.contaRepositorio.obterTodas().size })
        capturar("inicio")
    }

    @Test fun rascunhoEChaveSobrevivemRecriacaoESalvamUmaVez() {
        criarConta(); abrir()
        onView(allOf(withId(R.id.btn_novo_lancamento),isDisplayed())).perform(scrollTo(),clicar())
        onView(withId(R.id.et_valor)).perform(replaceText("1234"),fecharTeclado())
        onView(withId(R.id.et_descricao)).perform(scrollTo(),replaceText("Mercado do piloto"),fecharTeclado())
        var chave=""
        scenario!!.onActivity { chave=(it.supportFragmentManager.findFragmentByTag("lancamento") as LancamentoDialogFragment).rascunho.chave }
        scenario!!.recreate()
        aguardar { !it.viewModel.carregando.value && it.viewModel.estado.value.dadosCarregados }
        onView(withId(R.id.et_descricao)).check(matches(withText("Mercado do piloto")))
        onView(withId(R.id.et_valor)).perform(scrollTo())
        capturar("registro")
        scenario!!.onActivity { assertEquals(chave,(it.supportFragmentManager.findFragmentByTag("lancamento") as LancamentoDialogFragment).rascunho.chave) }
        onView(withId(R.id.btn_salvar)).check(matches(isDisplayed())).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.size==1 && !it.viewModel.carregando.value }
        assertEquals(1234L,runBlocking { container.lancamentoRepositorio.obterTodos().single().valor })
        assertEquals(98766L,runBlocking { container.calcularSaldosUseCase.calcularResumoGeral().saldoTotalContas })
    }

    @Test fun erroDeValorMantemFormularioEPermiteCorrigir() {
        criarConta(); abrir()
        onView(allOf(withId(R.id.btn_novo_lancamento),isDisplayed())).perform(scrollTo(),clicar())
        onView(withId(R.id.et_descricao)).perform(scrollTo(),replaceText("Texto preservado"),fecharTeclado())
        onView(withId(R.id.btn_salvar)).check(matches(isDisplayed())).perform(clicar())
        aguardar { it.viewModel.resultadoFormulario.value?.sucesso==false }
        onView(withId(R.id.tv_erro_formulario)).check(matches(isDisplayed()))
        onView(withId(R.id.et_descricao)).check(matches(withText("Texto preservado")))
        onView(withId(R.id.et_valor)).perform(scrollTo(),replaceText("900"),fecharTeclado())
        onView(withId(R.id.btn_salvar)).check(matches(isDisplayed())).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.size==1 && !it.viewModel.carregando.value }
        assertEquals(900L,runBlocking { container.lancamentoRepositorio.obterTodos().single().valor })
    }

    @Test fun editarAtualizaSaldoEPreservaBuscaAposTrocarAbaERecriar() {
        val conta=criarConta()
        val cat=runBlocking { container.categoriaRepositorio.obterPorTipo(TipoCategoria.DESPESA).first { it.nome == "Alimentação" } }
        val l=runBlocking { container.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA,1000L,LocalDate.now(),StatusLancamento.EFETIVADO,
            contaId=conta.id,categoriaId=cat.id,descricao="Mercado").getOrThrow() }
        abrir()
        onView(withId(R.id.nav_lancamentos)).perform(clicar())
        onView(withId(R.id.et_busca)).perform(replaceText("Mercado"),fecharTeclado())
        onView(withId(R.id.sp_filtro_conta)).perform(scrollTo(),clicar())
        onData(equalTo("Conta de teste")).perform(clicar())
        onView(allOf(withId(R.id.btn_opcoes_lancamento),isDescendantOfA(withId(R.id.container_lancamentos)))).perform(scrollTo(),clicar())
        onView(withText(R.string.editar)).perform(clicar())
        onView(withId(R.id.et_valor)).perform(replaceText("2500"),fecharTeclado())
        onView(withId(R.id.btn_salvar)).check(matches(isDisplayed())).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.singleOrNull()?.valor==2500L && !it.viewModel.carregando.value }
        assertEquals(l.id,runBlocking { container.lancamentoRepositorio.obterTodos().single().id })
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.nav_lancamentos)).perform(clicar())
        scenario!!.recreate()
        aguardar { it.viewModel.estado.value.dadosCarregados && !it.viewModel.carregando.value }
        onView(withId(R.id.et_busca)).check(matches(withText("Mercado")))
        scenario!!.onActivity { assertEquals(conta.id,it.viewModel.estado.value.filtroContaId) }
        assertEquals(97500L,runBlocking { container.calcularSaldosUseCase.calcularSaldoAtual(conta.id) })
    }

    @Test fun observacaoDoPilotoFicaLocalEPodeSerExportada() {
        criarConta(); abrir()
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.btn_observacao_piloto)).perform(scrollTo(),clicar())
        onView(withId(R.id.et_relato_piloto)).perform(scrollTo(),replaceText("Demorei para encontrar a categoria."),fecharTeclado())
        capturar("observacao")
        onView(withId(android.R.id.button1)).perform(clicar())
        aguardar { DiarioPiloto(app).quantidade()==1 }
        assertTrue(DiarioPiloto(app).exportar(BuildConfig.VERSION_NAME).contains("Demorei para encontrar a categoria."))
    }

    @Test fun categoriaPersonalizadaPodeSerCriadaPeloGerenciador() {
        criarConta(); abrir()
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.btn_gerenciar_categorias)).perform(scrollTo(),clicar())
        onView(withId(R.id.btn_novo_cadastro)).perform(clicar())
        onView(withId(R.id.et_nome_cadastro)).perform(scrollTo(),replaceText("Pets"),fecharTeclado())
        onView(withId(android.R.id.button1)).perform(clicar())
        aguardar { it.viewModel.estado.value.categorias.any { c -> c.nome=="Pets" } && !it.viewModel.carregando.value }
        onView(withText("Pets")).perform(scrollTo()).check(matches(isDisplayed()))
        capturar("categorias")
    }

    @Test fun registroRapidoPermiteSalvarLogoAposDigitarValor() {
        criarConta(); abrir()
        onView(allOf(withId(R.id.btn_novo_lancamento),isDisplayed())).perform(scrollTo(),clicar())
        try {
            onView(withId(R.id.et_valor)).inRoot(isDialog())
                .perform(clicar(), if (semInjecao) replaceText("1234") else typeText("1234"))
        } catch (e: Throwable) { capturar("falha_teclado"); throw e }
        onView(withId(R.id.btn_salvar)).inRoot(isDialog()).check(matches(isDisplayed())).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.size==1 && !it.viewModel.carregando.value }
        val l=runBlocking { container.lancamentoRepositorio.obterTodos().single() }
        assertEquals(1234L,l.valor)
        assertEquals("Alimentação",runBlocking { container.categoriaRepositorio.obterPorId(l.categoriaId!!)!!.nome })
    }

    @Test fun sugestoesArquivadasNaoVoltamAoNovoFormulario() {
        val antiga=criarConta()
        val ativa=runBlocking { container.gerenciarCadastrosUseCase.salvarConta(null,"Conta ativa",TipoConta.CARTEIRA,0L).getOrThrow() }
        val cat=runBlocking { container.categoriaRepositorio.obterPorTipo(TipoCategoria.DESPESA).first { it.nome=="Alimentação" } }
        runBlocking {
            container.gerenciarCadastrosUseCase.arquivarConta(antiga.id,true).getOrThrow()
            container.gerenciarCadastrosUseCase.arquivarCategoria(cat.id,true).getOrThrow()
        }
        app.getSharedPreferences("luminous_wallet_ultimo_uso",0).edit()
            .putString("ultima_conta_id",antiga.id).putString("ultima_categoria_id",cat.id).commit()
        abrir()
        onView(allOf(withId(R.id.btn_novo_lancamento),isDisplayed())).perform(scrollTo(),clicar())
        onView(withId(R.id.et_valor)).perform(replaceText("100"),fecharTeclado())
        onView(withId(R.id.btn_salvar)).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.size==1 && !it.viewModel.carregando.value }
        val l=runBlocking { container.lancamentoRepositorio.obterTodos().single() }
        assertEquals(ativa.id,l.contaId)
        assertNotEquals(cat.id,l.categoriaId)
        assertFalse(runBlocking { container.categoriaRepositorio.obterPorId(l.categoriaId!!)!!.arquivada })
    }

    @Test fun primeiroAcessoETrocaDePerfilIsolamDados() {
        val contaPai = criarConta()
        runBlocking {
            val categoria = container.categoriaRepositorio.obterPorTipo(TipoCategoria.DESPESA).first { it.nome == "Alimentação" }
            container.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA, 1000L, LocalDate.now(),
                StatusLancamento.EFETIVADO, contaId = contaPai.id, categoriaId = categoria.id).getOrThrow()
            container.gerenciarOrcamentoUseCase.definirLimite(YearMonth.now(), categoria.id, 15000L)
        }
        abrir()
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.item_perfil_familiar)).perform(scrollTo(), clicar())
        onView(withText("Criar outro perfil")).inRoot(isDialog()).perform(clicar())
        preencherPerfil("Lia de teste", "Lia")
        onView(withText("Criar perfil")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.container.proprietarioId != PROPRIETARIO_PADRAO && it.viewModel.estado.value.dadosCarregados }
        val idLia = SegurancaUtils.perfis(app).single { it.nome == "Lia de teste" }.id
        scenario!!.onActivity { tela ->
            val estado = tela.viewModel.estado.value
            assertTrue(estado.contas.isEmpty())
            assertTrue(estado.lancamentosMes.isEmpty())
            assertTrue(estado.orcamentos.isEmpty())
            assertEquals(0L, estado.resumoGeral!!.saldoTotalContas)
            assertTrue(estado.categorias.all { it.proprietarioId == idLia })
            assertFalse(br.com.luminous.wallet.comum.BiometriaPerfil(tela).permitido(idLia))
        }
        val outro = br.com.luminous.wallet.ui.AppContainer(app, container.database, idLia)
        runBlocking {
            val conta = outro.gerenciarCadastrosUseCase.salvarConta(null, "Conta da Lia", TipoConta.CARTEIRA, 5000L).getOrThrow()
            assertNull(container.contaRepositorio.obterPorId(conta.id))
            assertNull(outro.contaRepositorio.obterPorId(contaPai.id))
            assertTrue(outro.transferirUseCase.executar(conta.id, contaPai.id, 100L, LocalDate.now()).isFailure)
        }
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.item_perfil_familiar)).perform(scrollTo(), clicar())
        onView(withText("Pai")).perform(clicar())
        desbloquear("1357")
        onView(withHint("PIN de 4 dígitos")).inRoot(isDialog()).perform(object : ViewAction {
            override fun getConstraints() = isAssignableFrom(EditText::class.java)
            override fun getDescription() = "aguardar o resultado da verificação do PIN"
            override fun perform(ui: UiController, view: View) {
                val campo = view as EditText
                val limite = SystemClock.uptimeMillis() + 8_000
                while (campo.error == null && SystemClock.uptimeMillis() < limite) ui.loopMainThreadForAtLeast(50)
                assertEquals("PIN incorreto.", campo.error?.toString())
            }
        })
        desbloquear("2468")
        aguardar { it.viewModel.container.proprietarioId == PROPRIETARIO_PADRAO && it.viewModel.estado.value.dadosCarregados }
        scenario!!.onActivity {
            val estado = it.viewModel.estado.value
            assertEquals(contaPai.id, estado.contas.single().id)
            assertEquals(1, estado.lancamentosMes.size)
            assertEquals(1, estado.orcamentos.size)
            assertEquals(99000L, estado.resumoGeral!!.saldoTotalContas)
        }
    }

    @Test fun atualizarPinPreservaContaEProprietario() {
        val conta = criarConta()
        abrir()
        onView(withId(R.id.nav_mais)).perform(clicar())
        onView(withId(R.id.item_configuracoes_perfil)).perform(scrollTo(), clicar())
        preencherPerfil("Rui de teste", "Rui")
        onView(withId(R.id.credencial_atual)).inRoot(isDialog()).perform(scrollTo(), replaceText("2468"), fecharTeclado())
        onView(withText("Salvar perfil")).inRoot(isDialog()).perform(clicar())
        aguardar { SegurancaUtils.temSenha(it, PROPRIETARIO_PADRAO) }
        assertFalse(SegurancaUtils.temPin(app, PROPRIETARIO_PADRAO))
        scenario!!.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        onView(withText("Desbloquear · Rui")).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withHint("PIN local")).inRoot(isDialog()).check { campo, erro ->
            if (erro != null) throw erro
            assertEquals(android.text.InputType.TYPE_CLASS_NUMBER, (campo as EditText).inputType and android.text.InputType.TYPE_MASK_CLASS)
        }.perform(replaceText("013579"), fecharTeclado())
        onView(withText("Desbloquear")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.estado.value.dadosCarregados && it.viewModel.estado.value.contas.singleOrNull()?.id == conta.id }
        assertEquals(PROPRIETARIO_PADRAO, SegurancaUtils.perfis(app).single().id)
    }

    private fun preencherPerfil(nome: String, apelido: String) {
        onView(withId(R.id.nome_perfil)).inRoot(isDialog()).perform(scrollTo(), replaceText(nome))
        onView(withId(R.id.apelido_perfil)).inRoot(isDialog()).perform(scrollTo(), replaceText(apelido))
        onView(withId(R.id.nova_senha)).inRoot(isDialog()).perform(scrollTo(), replaceText("013579"))
        onView(withId(R.id.confirmar_senha)).inRoot(isDialog()).perform(scrollTo(), replaceText("013579"), fecharTeclado())
    }

    @Test fun fotoPerfilEhRedimensionadaECopiadaParaAreaPrivada() {
        val origem = java.io.File.createTempFile("foto-teste-", ".png", app.cacheDir)
        val destino = java.io.File.createTempFile("avatar-teste-", ".jpg", app.cacheDir)
        val fotos = br.com.luminous.wallet.comum.FotosPerfil
        var permanente: java.io.File? = null
        try {
            val bitmap = android.graphics.Bitmap.createBitmap(1200, 800, android.graphics.Bitmap.Config.ARGB_8888)
            origem.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            fotos.preparar(app, android.net.Uri.fromFile(origem), destino)
            permanente = fotos.foto(app, fotos.persistir(app, destino))
            assertTrue(origem.delete())
            assertTrue(destino.delete())
            val opcoes = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(permanente!!.path, opcoes)
            assertEquals(512, opcoes.outWidth)
            assertEquals(341, opcoes.outHeight)
        } finally {
            permanente?.delete()
            origem.delete()
            destino.delete()
        }
    }

    @Test fun faturaMostraItensEAceitaPagamentoParcialEQuitacao() {
        val conta = criarConta()
        val cartao = Cartao(nome = "Cartão de teste", limite = 100000L, diaFechamento = 10, diaVencimento = 17)
        runBlocking {
            container.cartaoRepositorio.salvar(cartao)
            container.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA, 10000L, LocalDate.now(),
                StatusLancamento.EFETIVADO, cartaoId = cartao.id, descricao = "Compra fictícia de teste").getOrThrow()
        }
        abrir()
        abrirCartoes()
        onView(withText("Detalhes e pagamento")).perform(scrollTo(), clicar())
        onView(withText(containsString("Compra fictícia de teste"))).inRoot(isDialog()).check(matches(isDisplayed()))
        capturar("verificacao-fatura")
        onView(withText("Pagar fatura")).inRoot(isDialog()).perform(clicar())
        onView(withHint("Valor do pagamento (R$)")).inRoot(isDialog()).perform(scrollTo(), replaceText("4000"), fecharTeclado())
        onView(withText("Registrar pagamento")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.estado.value.cartoes.singleOrNull()?.faturas?.singleOrNull()?.restante == 6000L }
        onView(withText("Detalhes e pagamento")).perform(scrollTo(), clicar())
        onView(withText(containsString("Pagamento de fatura"))).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText("Pagar fatura")).inRoot(isDialog()).perform(clicar())
        onView(withText("Registrar pagamento")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.estado.value.cartoes.singleOrNull()?.faturas?.singleOrNull()?.restante == 0L }
        onView(withText("Nenhuma fatura com valor em aberto.")).check(matches(isDisplayed()))
        onView(withText("Ver faturas por mês")).perform(scrollTo(), clicar())
        onView(withText(containsString("Paga"))).inRoot(isDialog()).perform(clicar())
        onView(withText(containsString("Compra fictícia de teste"))).inRoot(isDialog()).check(matches(isDisplayed()))
        runBlocking { assertEquals(90000L, container.calcularSaldosUseCase.calcularSaldoAtual(conta.id)) }
    }

    @Test fun formulariosRecusamLimiteNegativoPrazoZeroEParcelamentoIncompleto() {
        criarConta()
        abrir()
        abrirCartoes()
        onView(withId(R.id.btn_novo_cartao)).perform(scrollTo(), clicar())
        onView(withHint("Ex: Nubank Mastercard")).perform(scrollTo(), replaceText("Cartão inválido"))
        onView(withHint("Limite Total (R$)")).perform(scrollTo(), replaceText("-20,00"))
        onView(withHint("Ex: 10")).perform(scrollTo(), replaceText("10"))
        onView(withHint("Ex: 17")).perform(scrollTo(), replaceText("17"), fecharTeclado())
        onView(withText("Salvar")).perform(clicar())
        onView(withHint("Limite Total (R$)")).check(matches(hasErrorText("O limite deve ser maior que zero.")))
        onView(withText(R.string.cancelar)).perform(clicar())

        onView(withId(R.id.btn_compra_parcelada)).perform(scrollTo(), clicar())
        onView(withHint("Valor total (R$)")).perform(scrollTo(), replaceText("10000"))
        onView(withHint("Número de parcelas")).perform(scrollTo(), replaceText("0"), fecharTeclado())
        onView(withText("Confirmar")).perform(clicar())
        onView(withText("Nova compra parcelada")).check(matches(isDisplayed()))
        onView(withText("Escolher primeiro vencimento")).perform(scrollTo(), clicar())
        onView(withId(android.R.id.button1)).perform(clicar())
        onView(withText("Informe de 2 a 360 parcelas.")).perform(scrollTo()).check(matches(isDisplayed()))
        onView(withText("Confirmar")).perform(clicar())
        onView(withText("Nova compra parcelada")).check(matches(isDisplayed()))
        onView(withText(R.string.cancelar)).perform(clicar())

        onView(withId(R.id.nav_planejar)).perform(clicar())
        onView(withId(R.id.btn_nova_meta)).perform(scrollTo(), clicar())
        onView(withHint("Ex: Viagem, Carro Novo")).perform(scrollTo(), replaceText("Meta inválida"))
        onView(withHint("Valor Alvo (R$)")).perform(scrollTo(), replaceText("10000"))
        onView(withHint("Ex: 8")).perform(scrollTo(), replaceText("0"), fecharTeclado())
        onView(withText("Criar Meta")).perform(clicar())
        onView(withHint("Ex: 8")).check(matches(hasErrorText("Informe um prazo maior que zero ou deixe em branco.")))
        runBlocking {
            assertTrue(container.cartaoRepositorio.obterTodos().isEmpty())
            assertTrue(container.metaRepositorio.obterTodas().isEmpty())
            assertTrue(container.lancamentoRepositorio.obterTodos().isEmpty())
        }
    }

    @Test fun vencimentoExplicitoPreveMesmoCicloGravado() = runBlocking {
        criarConta()
        val cartao = Cartao(nome = "Cartão dia 31", limite = 100000L, diaFechamento = 15, diaVencimento = 31)
        container.cartaoRepositorio.salvar(cartao)
        val anoBissexto = generateSequence(LocalDate.now().year + 1) { it + 1 }
            .first { java.time.Year.isLeap(it.toLong()) }
        val primeira = LocalDate.of(anoBissexto, 2, 29)
        val previa = preverParcelamento(10000L, 3, primeira, cartao)
        val plano = container.registrarParcelamentoUseCase.executar(10000L, 3, primeira, cartaoId = cartao.id,
            primeiraDataEhVencimento = true).getOrThrow()
        val itens = container.lancamentoRepositorio.obterPorParcelamento(plano.id)
        assertEquals(listOf(29, 31, 30), itens.map { it.data.dayOfMonth })
        assertEquals(previa.map { it.valor to it.data }, itens.map { it.valor to it.data })
        assertEquals(itens.map { it.data }, itens.map { container.faturaRepositorio.obterPorId(it.faturaId!!)!!.dataVencimento })
        val futura = itens.first()
        container.editarLancamentoUseCase.editarParcelaFutura(futura.id, 3500L, LocalDate.of(anoBissexto, 5, 31)).getOrThrow()
        val movida = container.lancamentoRepositorio.obterPorId(futura.id)!!
        assertEquals(LocalDate.of(anoBissexto, 5, 31), movida.data)
        assertEquals(3500L, movida.valor)
        val segunda = itens[1]
        val conta = container.contaRepositorio.obterTodas().single()
        container.pagarFaturaUseCase.executar(segunda.faturaId!!, conta.id, 500L, LocalDate.now()).getOrThrow()
        assertTrue(container.editarLancamentoUseCase.editarParcelaFutura(segunda.id, 3300L, segunda.data).isFailure)
        assertTrue(container.lixeiraLancamentoUseCase.excluir(segunda.id, "Teste").isFailure)
        container.lixeiraLancamentoUseCase.excluir(movida.id, "Teste").getOrThrow()
        assertEquals(movida.id, container.lancamentoRepositorio.obterLixeira().single().id)
    }

    @Test fun navegacaoOfereceFamiliaCentralECartoesDentroDeMovimento() {
        abrir()
        onView(withId(R.id.nav_familia)).perform(clicar())
        onView(withId(R.id.familia_descricao)).check(matches(isDisplayed()))
        capturar("verificacao-familia")
        abrirCartoes()
        onView(withText("Cartões e Faturas")).check(matches(isDisplayed()))
        onView(withId(R.id.btn_voltar_movimento)).perform(scrollTo(), clicar())
        onView(withId(R.id.nav_cartoes)).check(matches(isDisplayed()))
    }

    @Test fun bloqueioProgressivoIsolaTentativasPorPerfil() {
        val mae = "mae_cogestora"
        SegurancaUtils.salvarPin(app, mae, "1357")
        val agora = 100000L
        repeat(3) { assertFalse(SegurancaUtils.verificarPin(app, PROPRIETARIO_PADRAO, "1111", agora)) }
        assertEquals(15L, SegurancaUtils.segundosDeBloqueio(app, PROPRIETARIO_PADRAO, agora))
        assertFalse(SegurancaUtils.verificarPin(app, PROPRIETARIO_PADRAO, "2468", agora))
        assertTrue(SegurancaUtils.verificarPin(app, mae, "1357", agora))
        assertFalse(SegurancaUtils.verificarPin(app, PROPRIETARIO_PADRAO, "1111", agora + 15001L))
        assertEquals(30L, SegurancaUtils.segundosDeBloqueio(app, PROPRIETARIO_PADRAO, agora + 15001L))
        assertTrue(SegurancaUtils.verificarPin(app, PROPRIETARIO_PADRAO, "2468", agora + 45002L))
    }

    @Test fun comentaLancamentoComAutorEDataSemMudarSaldo() {
        val conta = criarConta()
        val lancamento = runBlocking {
            container.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA, 2000, LocalDate.now(),
                StatusLancamento.EFETIVADO, contaId = conta.id, descricao = "Observação original").getOrThrow()
        }
        abrir()
        onView(withId(R.id.nav_lancamentos)).perform(clicar())
        fun abrirComentarios() {
            onView(allOf(withId(R.id.btn_opcoes_lancamento), isDescendantOfA(withId(R.id.container_lancamentos))))
                .perform(scrollTo(), clicar())
            onView(withText("Comentários")).perform(clicar())
        }
        abrirComentarios()
        onView(withHint("Novo comentário")).inRoot(isDialog()).perform(scrollTo(), replaceText("Comprovante conferido"), fecharTeclado())
        onView(withText("Publicar")).inRoot(isDialog()).perform(clicar())
        aguardar { !it.viewModel.carregando.value }
        abrirComentarios()
        onView(withText(containsString("Comprovante conferido"))).inRoot(isDialog()).check(matches(isDisplayed()))
        runBlocking {
            val evento = container.auditoriaRepositorio.obterTodos().single { it.operacao == "COMENTARIO" }
            assertEquals(lancamento.id, evento.entidadeId)
            assertEquals(PROPRIETARIO_PADRAO, evento.proprietarioId)
            assertTrue(evento.instante.isAfter(java.time.Instant.EPOCH))
            assertEquals("Observação original", container.lancamentoRepositorio.obterPorId(lancamento.id)!!.descricao)
            assertEquals(98000L, container.calcularSaldosUseCase.calcularSaldoAtual(conta.id))
        }
    }

    @Test fun csvPermiteSelecionarQualPossivelDuplicataImportar() {
        val conta = criarConta()
        runBlocking {
            container.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA, 1500, LocalDate.now(),
                StatusLancamento.EFETIVADO, contaId = conta.id, descricao = "Mercado fictício").getOrThrow()
        }
        abrir()
        val data = LocalDate.now()
        val tabela = container.importarCsvUseCase.ler("Data;Valor;Descricao\n$data;-15,00;Mercado fictício\n$data;-15,00;Mercado fictício")
        scenario!!.onActivity {
            br.com.luminous.wallet.ui.ImportacaoCsvDialogos.abrir(it,
                it.lifecycleScope, it.viewModel, tabela, it.viewModel.estado.value.contas)
        }
        onView(withText("Revisar")).inRoot(isDialog()).perform(clicar())
        val revisarDuplicatas = onView(withText("Revisar duplicatas")).inRoot(isDialog())
        val limite = SystemClock.uptimeMillis() + 8_000
        var previaAberta = false
        do {
            revisarDuplicatas.check { _, erro -> previaAberta = erro == null }
            if (!previaAberta) SystemClock.sleep(40)
        } while (!previaAberta && SystemClock.uptimeMillis() < limite)
        revisarDuplicatas.perform(clicar())
        onView(withText(startsWith("3 ·"))).inRoot(isDialog()).perform(clicar())
        onView(withText("Confirmar importação (1)")).inRoot(isDialog()).perform(clicar())
        aguardar { it.viewModel.estado.value.lancamentosMes.size == 2 }
        assertEquals(97000L, runBlocking { container.calcularSaldosUseCase.calcularSaldoAtual(conta.id) })
    }

    @Test fun temasFonteETecladoMantemAcaoDeSalvarAcessivel() {
        criarConta()
        val modoAnterior = androidx.appcompat.app.AppCompatDelegate.getDefaultNightMode()
        abrir()
        try {
            for ((modo, nome) in listOf(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO to "claro",
                androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES to "escuro")) {
                scenario!!.onActivity { androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(modo) }
                aguardar { tela ->
                    val noite = tela.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    noite == if (nome == "escuro") android.content.res.Configuration.UI_MODE_NIGHT_YES
                        else android.content.res.Configuration.UI_MODE_NIGHT_NO
                }
                if (InstrumentationRegistry.getArguments().getString("fonte") == "ampliada") {
                    scenario!!.onActivity { assertEquals(1.3f, it.resources.configuration.fontScale, 0.01f) }
                }
                onView(allOf(withId(R.id.btn_novo_lancamento), isDisplayed())).perform(scrollTo(), clicar())
                onView(withId(R.id.et_valor)).inRoot(isDialog()).perform(replaceText("1234"), object : ViewAction {
                    override fun getConstraints() = isAssignableFrom(EditText::class.java)
                    override fun getDescription() = "mostrar o teclado real e aguardar os insets do IME"
                    override fun perform(ui: UiController, view: View) {
                        val campo = view as EditText
                        val fundo = androidx.core.content.ContextCompat.getColor(view.context, R.color.luminous_surface)
                        assertTrue("Contraste insuficiente no valor no tema $nome.",
                            androidx.core.graphics.ColorUtils.calculateContrast(campo.currentTextColor, fundo) >= 4.5)
                        view.requestFocus()
                        view.context.getSystemService(InputMethodManager::class.java)
                            .showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
                        val limite = SystemClock.uptimeMillis() + 5_000
                        fun tecladoVisivel() = androidx.core.view.ViewCompat.getRootWindowInsets(view)
                            ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
                        while (!tecladoVisivel() && SystemClock.uptimeMillis() < limite) ui.loopMainThreadForAtLeast(50)
                        assertTrue("Teclado físico do sistema não apareceu na janela de formulário.", tecladoVisivel())
                    }
                })
                onView(withId(R.id.btn_salvar)).inRoot(isDialog())
                    .check(matches(allOf(isCompletelyDisplayed(), isEnabled())))
                    .check { view, erro ->
                        if (erro != null) throw erro
                        val botao = view as com.google.android.material.button.MaterialButton
                        val cores = requireNotNull(botao.backgroundTintList)
                        val fundo = cores.getColorForState(botao.drawableState, cores.defaultColor)
                        assertTrue("Contraste insuficiente no botão Salvar no tema $nome.",
                            androidx.core.graphics.ColorUtils.calculateContrast(botao.currentTextColor, fundo) >= 4.5)
                    }
                capturar("revisao-$nome-teclado")
                onView(withId(R.id.btn_cancelar)).inRoot(isDialog()).perform(clicar())
            }
        } finally {
            scenario!!.onActivity { androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(modoAnterior) }
        }
    }
}
