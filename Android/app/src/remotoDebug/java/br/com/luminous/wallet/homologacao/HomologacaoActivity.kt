package br.com.luminous.wallet.homologacao

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.BuildConfig
import br.com.luminous.wallet.R
import br.com.luminous.wallet.WalletApplication
import br.com.luminous.wallet.databinding.ActivityHomologacaoBinding
import br.com.luminous.wallet.ui.fragment.FamiliaFragment.Companion.EXTRA_ENCONTRAR_FAMILIA
import br.com.luminous.wallet.ui.fragment.FamiliaFragment.Companion.EXTRA_PEDIR_ENTRADA
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

class HomologacaoActivity : AppCompatActivity() {
    private lateinit var tela: ActivityHomologacaoBinding
    private lateinit var sessoes: SessaoRemotaRepositorio
    private lateinit var contaLuminous: ContaLuminous
    private lateinit var perfilLocal: String
    private var contaVinculada: ContaVinculada? = null
    private lateinit var contas: ContasRemotasRepositorio
    private lateinit var lancamentos: LancamentosRemotosRepositorio
    private var familia: PainelFamilia? = null
    private var sessao: SessaoApi? = null
    private var contasVisiveis = emptyList<ContaApi>()
    private var ultimo: ComandoApi? = null
    private var ocupado = false
    private var contasConsultadas = false
    private var abrirPedidoAposLogin = false
    private var abrirBuscaAposLogin = false
    private var termoAposLogin = ""
    private var focarSenha = false
    private var versaoOperacao = 0L
    private var leituraQr: AlertDialog? = null
    private var aposPermitirCamera: ((String) -> Unit)? = null
    private val permissaoCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
        val callback = aposPermitirCamera
        aposPermitirCamera = null
        if (callback != null && !isFinishing) {
            if (concedida) mostrarLeitorQr(callback)
            else Toast.makeText(this, "Permita a câmera para ler o QR ou cole o código.", Toast.LENGTH_LONG).show()
        }
    }
    private val dataBr = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    // Android 17+: acessar a rede local (API no PC via 10.0.2.2) exige esta permissão em tempo de execução.
    private val permissaoRedeLocal = registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedida ->
        if (!concedida) Toast.makeText(this, "Permita o acesso à rede local para falar com a API do PC.", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        perfilLocal = intent.getStringExtra("perfil_local") ?: run { finish(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        tela = ActivityHomologacaoBinding.inflate(layoutInflater)
        setContentView(tela.root)
        ViewCompat.setOnApplyWindowInsetsListener(tela.root) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.updatePadding(left = barras.left, top = barras.top, right = barras.right, bottom = maxOf(barras.bottom, teclado.bottom))
            insets
        }
        tela.endereco.text = BuildConfig.HOMOLOGACAO_URL
        if (BuildConfig.HOMOLOGACAO_URL.startsWith("http://") && android.os.Build.VERSION.SDK_INT >= 37 &&
            checkSelfPermission(PERMISSAO_REDE_LOCAL) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissaoRedeLocal.launch(PERMISSAO_REDE_LOCAL)
        }
        tela.voltar.setOnClickListener { finish() }
        val modoFamilia = intent.getBooleanExtra("modo_familia", false)
        try {
            contaLuminous = (application as WalletApplication).contaLuminous
            val cliente = contaLuminous.http
            val cofre = CofreHomologacao(applicationContext, cliente.origem, perfilLocal)
            sessoes = contaLuminous.repositorio(perfilLocal)
            contas = ContasRemotasRepositorio(cliente)
            lancamentos = LancamentosRemotosRepositorio(cliente, sessoes, cofre)
            if (modoFamilia) {
                abrirPedidoAposLogin = (savedInstanceState ?: intent.extras)?.getBoolean(EXTRA_PEDIR_ENTRADA) == true
                abrirBuscaAposLogin = (savedInstanceState ?: intent.extras)?.getBoolean(EXTRA_ENCONTRAR_FAMILIA) == true
                termoAposLogin = savedInstanceState?.getString("termo_familia").orEmpty()
                val preferencias = getSharedPreferences("luminous_familia_ativa", MODE_PRIVATE)
                val chave = "${cliente.origem}|$perfilLocal"
                familia = PainelFamilia(tela.painelFamiliaApi, FamiliasRemotasRepositorio(cliente, sessoes, cofre),
                    contas, ::executar, ::mensagem, ::lerQr) { id ->
                    preferencias.edit().putString(chave, id).apply()
                }.apply { familiaPreferida = preferencias.getString(chave, null) }
                tela.tituloHomologacao.text = "Família na homologação"
                if (abrirPedidoAposLogin) tela.resultadoApi.setText(R.string.familia_login_para_pedido)
                if (abrirBuscaAposLogin) mensagem("Entre na sua conta para buscar uma família pelo nome.")
            }
        } catch (_: Exception) {
            tela.resultadoApi.text = "Configuração inválida. Confira a URL da API (HTTPS, ou http://10.0.2.2:8080/ no emulador)."
            tela.testarConexao.isEnabled = false
            tela.entrarApi.isEnabled = false
            return
        }
        tela.testarConexao.setOnClickListener {
            executar {
                withContext(Dispatchers.IO) { sessoes.testarConexao() }
                mensagem(if (contaLuminous.http.jwt) "Conexão com a API Luminous local confirmada." else "Conexão HTTPS com a API confirmada.")
            }
        }
        tela.entrarApi.setOnClickListener { entrar() }
        tela.esqueciSenhaApi.setOnClickListener { tela.resultadoApi.setText(R.string.conta_recuperar_senha_indisponivel) }
        tela.atualizarContasApi.setOnClickListener { sessao?.let { atual -> executar { consultar(atual) } } }
        tela.reenviarApi.setOnClickListener {
            val atual = sessao ?: return@setOnClickListener
            val comando = ultimo ?: return@setOnClickListener
            executar { enviar(atual, comando) }
        }
        tela.sairApi.setOnClickListener {
            val atual = sessao ?: return@setOnClickListener
            executar {
                try {
                    withContext(Dispatchers.IO) { sessoes.sair(atual) }
                    mensagem("Sessão remota encerrada.")
                } catch (erro: FalhaApi) {
                    mensagem("Sessão removida do aparelho. A API não confirmou a revogação. ${textoErro(erro)}")
                } finally { limparTela() }
            }
        }
        executar {
            sessao = withContext(Dispatchers.IO) {
                contaLuminous.recuperar(perfilLocal)
            }
            contaVinculada = withContext(Dispatchers.IO) { contaLuminous.vinculo(perfilLocal) }
            if (sessao == null && contaVinculada != null) orientarReconexao()
            sessao?.let { consultar(it) }
        }
        if (modoFamilia) lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(6_000)
                    atualizarVinculosAutomaticamente()
                }
            }
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        abrirAtalhoDeEntrada()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(EXTRA_PEDIR_ENTRADA, abrirPedidoAposLogin || familia?.pedidoParaRetomar == true)
        outState.putBoolean(EXTRA_ENCONTRAR_FAMILIA, abrirBuscaAposLogin || familia?.buscaParaRetomar != null)
        outState.putString("termo_familia", familia?.buscaParaRetomar ?: termoAposLogin)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        leituraQr?.dismiss()
        aposPermitirCamera = null
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    private fun entrar() {
        val email = tela.emailApi.text.toString().trim()
        val senha = tela.senhaApi.text.toString()
        if (email.isBlank() || senha.isEmpty()) {
            mensagem("Preencha o e-mail e a senha da conta Luminous.")
            return
        }
        tela.senhaApi.text?.clear()
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(tela.entrarApi.windowToken, 0)
        executar {
            val atual = withContext(Dispatchers.IO) {
                contaLuminous.entrar(email, senha, perfilLocal).second
            }
            sessao = atual
            contaVinculada = ContaVinculada(atual.identidadeId, atual.email)
            mensagem("Sessão iniciada.")
            consultar(atual, manterMensagem = true)
        }
    }

    private suspend fun consultar(atual: SessaoApi, manterMensagem: Boolean = false) {
        familia?.let { painel ->
            painel.atualizar(atual)
            return
        }
        ultimo = withContext(Dispatchers.IO) { lancamentos.ultimo(atual) }
        contasVisiveis = withContext(Dispatchers.IO) { contas.listar(atual) }
        contasConsultadas = true
        if (!manterMensagem) mensagem("Contas e saldos consultados no servidor.")
    }

    private suspend fun enviar(atual: SessaoApi, comando: ComandoApi) {
        val id = try {
            withContext(Dispatchers.IO) { lancamentos.enviar(atual, comando) }
        } finally { ultimo = withContext(Dispatchers.IO) { lancamentos.ultimo(atual) } }
        val confirmacao = "Lançamento confirmado pelo servidor. Registro $id."
        mensagem(confirmacao)
        try {
            consultar(atual, manterMensagem = true)
        } catch (erro: FalhaApi) {
            if (erro.status == 401) throw erro
            contasVisiveis = emptyList()
            contasConsultadas = false
            mensagem("$confirmacao ${textoErro(erro)} Consulte os saldos novamente.")
        }
    }

    private fun executar(acao: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        versaoOperacao++
        renderizar()
        lifecycleScope.launch {
            try { acao() }
            catch (erro: CancellationException) { throw erro }
            catch (erro: FalhaApi) {
                if (erro.status == 401) sessao?.let { atual ->
                    invalidarSessao(atual)
                }
                if (erro.status == 401 && contaVinculada != null && erro.codigo != "CREDENCIAIS_INVALIDAS") orientarReconexao()
                else mensagem(textoErro(erro))
            } catch (_: JSONException) {
                mensagem("A resposta ou a sessão armazenada é incompatível com o contrato da API.")
            } catch (erro: ContaEmOutroPerfil) {
                mensagem(erro.message.orEmpty())
            } catch (erro: ContaDiferenteDoPerfil) {
                mensagem(erro.message.orEmpty())
            } catch (_: Exception) {
                mensagem("Não foi possível concluir a operação de homologação.")
            } finally {
                ocupado = false
                renderizar()
                abrirAtalhoDeEntrada()
            }
        }
    }

    private fun abrirAtalhoDeEntrada() {
        if (ocupado || isFinishing || isDestroyed ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val atual = sessao ?: return
        val painel = familia ?: return
        if (abrirBuscaAposLogin) {
            executar {
                try { painel.encontrar(atual, termoAposLogin) }
                finally { abrirBuscaAposLogin = false }
            }
        } else if (abrirPedidoAposLogin && painel.abrirPedido(atual)) {
            abrirPedidoAposLogin = false
        }
    }

    private suspend fun atualizarVinculosAutomaticamente() {
        val painel = familia ?: return
        val atual = sessao ?: return
        if (ocupado || !painel.podeAtualizarAutomaticamente()) return
        val versao = versaoOperacao
        fun consultaValida() = sessao === atual && versao == versaoOperacao && !ocupado &&
            painel.podeAtualizarAutomaticamente() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        try {
            val vinculos = painel.consultarVinculos(atual)
            if (consultaValida() && painel.aplicarVinculos(vinculos)) renderizar()
        } catch (erro: CancellationException) {
            throw erro
        } catch (erro: FalhaApi) {
            if (erro.status == 401 && consultaValida()) {
                executar {
                    invalidarSessao(atual)
                    orientarReconexao()
                }
            }
        } catch (_: JSONException) {
            // A atualização manual mantém visíveis os erros de contrato.
        }
    }

    private fun lerQr(onCodigo: (String) -> Unit) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            Toast.makeText(this, "Câmera indisponível. Cole o código da família.", Toast.LENGTH_LONG).show()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            mostrarLeitorQr(onCodigo)
        } else {
            aposPermitirCamera = onCodigo
            permissaoCamera.launch(Manifest.permission.CAMERA)
        }
    }

    private fun mostrarLeitorQr(onCodigo: (String) -> Unit) {
        if (leituraQr?.isShowing == true) return
        val visor = DecoratedBarcodeView(this).apply {
            barcodeView.decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
            setStatusText("Aponte a câmera para o QR da família.")
        }
        val corpo = FrameLayout(this).apply {
            addView(visor, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(280)))
        }
        val caixa = MaterialAlertDialogBuilder(this).setTitle("Ler QR da família")
            .setView(corpo).setNegativeButton(R.string.cancelar, null).create()
        leituraQr = caixa
        caixa.setOnDismissListener {
            visor.pause()
            if (leituraQr === caixa) leituraQr = null
        }
        visor.decodeContinuous { resultado ->
            val codigo = resultado.text.trim()
            if (caixa.isShowing) {
                if (FORMATO_CODIGO_FAMILIA.matches(codigo)) {
                    caixa.dismiss()
                    onCodigo(codigo)
                } else visor.setStatusText("Este QR não é um convite de família.")
            }
        }
        caixa.show()
        caixa.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        visor.resume()
    }

    private suspend fun invalidarSessao(atual: SessaoApi) {
        if (familia?.pedidoParaRetomar == true) abrirPedidoAposLogin = true
        familia?.buscaParaRetomar?.let {
            termoAposLogin = it
            abrirBuscaAposLogin = true
        }
        try { withContext(Dispatchers.IO) { sessoes.limpar(atual) } }
        finally { limparTela(preservarDestino = true) }
    }

    private fun orientarReconexao() {
        mensagem("Confirme a senha da conta vinculada para continuar. A carteira pessoal pode ser usada pelo PIN ou pela digital.")
        focarSenha = true
    }

    private fun limparTela(preservarDestino: Boolean = false) {
        sessao = null
        familia?.limpar(preservarDestino)
        ultimo = null
        contasVisiveis = emptyList()
        contasConsultadas = false
    }

    private fun renderizar() {
        tela.testarConexao.isEnabled = !ocupado
        tela.entrarApi.isEnabled = !ocupado
        tela.atualizarContasApi.isEnabled = !ocupado
        tela.sairApi.isEnabled = !ocupado
        tela.painelLogin.isVisible = sessao == null
        tela.emailApi.isEnabled = !ocupado && contaVinculada == null
        contaVinculada?.email?.let { if (tela.emailApi.text.toString() != it) tela.emailApi.setText(it) }
        if (focarSenha && !ocupado && sessao == null) {
            focarSenha = false
            tela.senhaApi.requestFocus()
        }
        tela.painelContasApi.isVisible = sessao != null
        tela.identidadeApi.text = sessao?.email
        familia?.let { painel ->
            tela.familiaAtivaApi.isVisible = sessao != null && painel.nomeAtivo != null
            tela.familiaAtivaApi.text = painel.nomeAtivo?.let { "Família ativa · $it" }
            tela.atualizarContasApi.isVisible = false
            tela.listaContasApi.isVisible = false
            tela.reenviarApi.isVisible = false
            painel.renderizar(sessao, ocupado)
            return
        }
        val estado = ultimo?.estado
        tela.reenviarApi.isVisible = estado == EstadoComando.PENDENTE || estado == EstadoComando.CONFIRMADO
        tela.reenviarApi.isEnabled = !ocupado
        tela.reenviarApi.text = if (estado == EstadoComando.PENDENTE) "Reenviar lançamento pendente" else "Verificar confirmação novamente"
        tela.estadoLancamentoApi.isVisible = estado != null
        tela.estadoLancamentoApi.text = when (estado) {
            EstadoComando.PENDENTE -> getString(R.string.estado_aguardando_envio)
            EstadoComando.CONFIRMADO -> "Lançamento confirmado pelo servidor."
            EstadoComando.REJEITADO -> "Lançamento recusado pelo servidor. Revise os dados e tente novamente."
            null -> ""
        }
        tela.listaContasApi.removeAllViews()
        if (contasVisiveis.isEmpty() && contasConsultadas) {
            tela.listaContasApi.addView(TextView(this).apply { text = "Nenhuma conta autorizada para esta sessão." })
        }
        for (conta in contasVisiveis) {
            val moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).apply { currency = Currency.getInstance(conta.moeda) }
            val saldo = moeda.format(BigDecimal.valueOf(conta.saldoCentavos, 2))
            val arquivada = if (conta.arquivada) " · arquivada" else ""
            tela.listaContasApi.addView(TextView(this).apply {
                text = "${conta.nome}$arquivada\nSaldo no servidor: $saldo"
                textSize = 16f
                setPadding(0, dp(12), 0, dp(4))
            })
            if (!conta.arquivada) tela.listaContasApi.addView(MaterialButton(this).apply {
                text = "Registrar em ${conta.nome}"
                isEnabled = !ocupado && estado != EstadoComando.PENDENTE
                setOnClickListener { abrirLancamento(conta) }
            })
        }
    }

    private fun abrirLancamento(conta: ContaApi) {
        val atual = sessao ?: return
        val formulario = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(8))
        }
        val natureza = Spinner(this).apply {
            contentDescription = "Tipo do lançamento"
            adapter = ArrayAdapter(this@HomologacaoActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Despesa", "Receita"))
        }
        val valor = EditText(this).apply {
            hint = "Valor em reais"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            isSingleLine = true
        }
        val observacao = EditText(this).apply { hint = "Observação opcional"; isSingleLine = true }
        var data = LocalDate.now()
        val dataButton = MaterialButton(this).apply {
            fun rotulo() = "Competência e efetivação: ${data.format(dataBr)}"
            text = rotulo()
            setOnClickListener {
                DatePickerDialog(this@HomologacaoActivity, { _, ano, mes, dia ->
                    data = LocalDate.of(ano, mes + 1, dia)
                    text = rotulo()
                }, data.year, data.monthValue - 1, data.dayOfMonth).show()
            }
        }
        listOf(natureza, valor, dataButton, observacao).forEach { formulario.addView(it) }
        val dialogo = MaterialAlertDialogBuilder(this).setTitle("Novo lançamento · ${conta.nome}")
            .setView(android.widget.ScrollView(this).apply { addView(formulario) })
            .setNegativeButton(R.string.cancelar, null).setPositiveButton("Registrar", null).show()
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val entrada = valor.text.toString().trim().replace(',', '.')
            val centavos = if (entrada.matches(Regex("[0-9]+(?:\\.[0-9]{1,2})?"))) {
                try { BigDecimal(entrada).movePointRight(2).longValueExact() } catch (_: ArithmeticException) { null }
            } else null
            if (centavos == null || centavos <= 0L) {
                valor.error = "Informe um valor positivo com até duas casas decimais."
                return@setOnClickListener
            }
            val tipo = NaturezaApi.entries[natureza.selectedItemPosition]
            val nota = observacao.text.toString().trim().ifBlank { null }
            dialogo.dismiss()
            executar {
                val comando = withContext(Dispatchers.IO) { lancamentos.preparar(atual, conta, tipo, centavos, data, data, nota) }
                enviar(atual, comando)
            }
        }
    }

    private fun mensagem(texto: String) { tela.resultadoApi.text = texto }
    private fun textoErro(erro: FalhaApi) = listOfNotNull(erro.message, erro.correlacao?.let { "Referência $it." }).joinToString(" ")
    private fun dp(valor: Int) = (valor * resources.displayMetrics.density).toInt()
}

private const val PERMISSAO_REDE_LOCAL = "android.permission.ACCESS_LOCAL_NETWORK"
