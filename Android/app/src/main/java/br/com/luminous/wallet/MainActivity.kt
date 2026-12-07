package br.com.luminous.wallet

import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.WindowManager
import androidx.core.view.WindowCompat
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.comum.BiometriaPerfil
import br.com.luminous.wallet.comum.FotosPerfil
import br.com.luminous.wallet.databinding.ActivityMainBinding
import br.com.luminous.wallet.ui.AppContainer
import br.com.luminous.wallet.ui.ContaLuminousDialogFragment
import br.com.luminous.wallet.ui.SelecaoPerfilDialogFragment
import br.com.luminous.wallet.ui.PerfilPessoalDialogFragment
import br.com.luminous.wallet.ui.WalletViewModel
import br.com.luminous.wallet.ui.WalletViewModelFactory
import br.com.luminous.wallet.ui.fragment.*
import br.com.luminous.wallet.homologacao.ContaLuminous
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

open class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val biometria by lazy { BiometriaPerfil(this) }
    private var entradaDialog: AlertDialog? = null
    val viewModel: WalletViewModel by viewModels {
        val base = (application as WalletApplication).container
        val id = SegurancaUtils.obterProprietarioAtivo(this)
        WalletViewModelFactory(if (base.proprietarioId == id) base else AppContainer(this, base.database, id))
    }

    // Android 17+: falar com a API Luminous no PC (http://10.0.2.2) exige permissão de rede local.
    private val permissaoRedeLocal = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && BuildConfig.HOMOLOGACAO_URL.startsWith("http://") && Build.VERSION.SDK_INT >= 37 &&
            checkSelfPermission("android.permission.ACCESS_LOCAL_NETWORK") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissaoRedeLocal.launch("android.permission.ACCESS_LOCAL_NETWORK")
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        binding.root.visibility = View.INVISIBLE
        setContentView(binding.root)
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        val modoNoturno = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isTemaClaro = modoNoturno != Configuration.UI_MODE_NIGHT_YES
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = isTemaClaro
        controller.isAppearanceLightNavigationBars = isTemaClaro
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
                val barras = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
                view.setPadding(barras.left, barras.top, barras.right, 0)
                insets
            }
        }

        configurarNavegacao()
        observarAlertas()
        if ((application as WalletApplication).executarTarefasAutomaticas) {
            lifecycleScope.launch(Dispatchers.IO) {
                WorkManager.getInstance(applicationContext).cancelUniqueWork("luminous_wallet_backup_diario")
            }
        }

        supportFragmentManager.setFragmentResultListener(SelecaoPerfilDialogFragment.RESULTADO, this) { _, resultado ->
            if (resultado.getBoolean(SelecaoPerfilDialogFragment.NOVO)) {
                abrirFormularioPerfil(null, obrigatorio = false)
                return@setFragmentResultListener
            }
            val id = resultado.getString(SelecaoPerfilDialogFragment.ID) ?: return@setFragmentResultListener
            if (SegurancaUtils.perfis(this).any { it.id == id }) {
                solicitarAcesso(id, cancelavel = viewModel.perfilDesbloqueado != null)
            }
        }
        lifecycleScope.launch {
            viewModel.estado.collectLatest { estado ->
                if (estado.dadosCarregados && viewModel.perfilDesbloqueado == viewModel.container.proprietarioId) {
                    binding.root.visibility = View.VISIBLE
                }
            }
        }
    }

    fun abrirSelecaoPerfil() {
        val tag = SelecaoPerfilDialogFragment.RESULTADO
        if (!supportFragmentManager.isStateSaved && supportFragmentManager.findFragmentByTag(tag) == null) {
            SelecaoPerfilDialogFragment.novo(viewModel.perfilDesbloqueado == null)
                .show(supportFragmentManager, tag)
        }
    }

    fun editarPerfilPessoal() {
        val id = viewModel.perfilDesbloqueado ?: return
        if (id == viewModel.container.proprietarioId) abrirFormularioPerfil(id, obrigatorio = false)
    }

    fun abrirContaLuminous() {
        val id = viewModel.perfilDesbloqueado ?: return
        if (id == viewModel.container.proprietarioId) mostrarContaLuminous(id, desbloqueio = false)
    }

    private fun mostrarContaLuminous(id: String, desbloqueio: Boolean, recuperarPin: Boolean = false) {
        if (!ContaLuminous.disponivel || supportFragmentManager.isStateSaved ||
            supportFragmentManager.findFragmentByTag(ContaLuminousDialogFragment.TAG) != null) return
        val email = runCatching { (application as WalletApplication).contaLuminous.vinculo(id)?.email }.getOrNull()
        if (recuperarPin && email == null) return
        ContaLuminousDialogFragment.novo(id, desbloqueio, email, recuperarPin)
            .show(supportFragmentManager, ContaLuminousDialogFragment.TAG)
    }

    fun contaLuminousAutenticada(id: String, desbloqueio: Boolean) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (desbloqueio) abrirCarteira(id)
        supportFragmentManager.setFragmentResult("perfil_pessoal_alterado", bundleOf())
    }

    fun perfilSalvo(id: String, novo: Boolean) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (novo) {
            val perfis = SegurancaUtils.perfis(this)
            if (perfis.size > 1) perfis.forEach { biometria.desativar(it.id) }
        }
        if (novo || id == SegurancaUtils.obterProprietarioAtivo(this)) abrirCarteira(id)
        supportFragmentManager.setFragmentResult("perfil_pessoal_alterado", bundleOf())
    }

    private fun abrirFormularioPerfil(id: String?, obrigatorio: Boolean) {
        val tag = PerfilPessoalDialogFragment.TAG
        if (!supportFragmentManager.isStateSaved && supportFragmentManager.findFragmentByTag(tag) == null) {
            PerfilPessoalDialogFragment.novo(id, obrigatorio).show(supportFragmentManager, tag)
        }
    }

    fun rotuloDigital(id: String): String = if (biometria.cadastrada(id)) "Desativar digital" else "Ativar digital"

    fun configurarDigital() {
        val id = viewModel.perfilDesbloqueado ?: return
        if (id != viewModel.container.proprietarioId) return
        if (!biometria.permitido(id)) {
            Toast.makeText(this, if (!SegurancaUtils.temSenha(this, id)) "Defina um novo PIN em Editar perfil pessoal."
                else "A digital está disponível com um único perfil no aparelho.", Toast.LENGTH_LONG).show()
            return
        }
        val desativar = biometria.cadastrada(id)
        if (!desativar && !biometria.disponivel(id)) {
            Toast.makeText(this, "Cadastre uma biometria compatível nas configurações do Android.", Toast.LENGTH_LONG).show()
            return
        }
        solicitarAcesso(id, cancelavel = true, confirmarSenha = true) {
            fun atualizar() {
                supportFragmentManager.setFragmentResult("perfil_pessoal_alterado", bundleOf())
                Toast.makeText(this, if (desativar) "Digital desativada." else "Digital ativada.", Toast.LENGTH_SHORT).show()
            }
            if (desativar) {
                if (biometria.desativar(id)) atualizar()
                else Toast.makeText(this, "Não foi possível desativar a digital.", Toast.LENGTH_LONG).show()
            } else biometria.ativar(id, ::atualizar) { Toast.makeText(this, it, Toast.LENGTH_LONG).show() }
        }
    }

    private fun abrirCarteira(id: String) {
        viewModel.perfilDesbloqueado = id
        if (!SegurancaUtils.perfilSelecionado(this) || id != viewModel.container.proprietarioId) {
            binding.root.visibility = View.INVISIBLE
            viewModel.selecionarPerfil(applicationContext, id)
        } else {
            binding.root.visibility = View.VISIBLE
            if (!viewModel.estado.value.dadosCarregados) viewModel.carregarTudo()
        }
    }

    override fun onStart() {
        super.onStart()
        retomarAcesso()
    }

    fun retomarAcesso() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        if (isFinishing || isDestroyed || supportFragmentManager.isStateSaved ||
            supportFragmentManager.findFragmentByTag(PerfilPessoalDialogFragment.TAG) != null ||
            supportFragmentManager.findFragmentByTag(ContaLuminousDialogFragment.TAG) != null) return
        val perfis = SegurancaUtils.perfis(this)
        val ativo = perfis.firstOrNull { it.id == SegurancaUtils.obterProprietarioAtivo(this) } ?: perfis.singleOrNull()
        when {
            perfis.isEmpty() -> abrirFormularioPerfil(null, obrigatorio = true)
            supportFragmentManager.findFragmentByTag(SelecaoPerfilDialogFragment.RESULTADO) != null -> Unit
            ativo == null -> abrirSelecaoPerfil()
            viewModel.perfilDesbloqueado == ativo.id -> abrirCarteira(ativo.id)
            else -> solicitarAcesso(ativo.id, cancelavel = false)
        }
    }

    override fun onStop() {
        if (!isChangingConfigurations) viewModel.perfilDesbloqueado = null
        binding.root.visibility = View.INVISIBLE
        biometria.cancelar()
        entradaDialog?.dismiss()
        entradaDialog = null
        super.onStop()
    }

    private fun solicitarAcesso(
        id: String,
        cancelavel: Boolean,
        confirmarSenha: Boolean = false,
        autorizado: () -> Unit = { abrirCarteira(id) }
    ) {
        if (entradaDialog != null) return
        val perfil = SegurancaUtils.perfil(this, id)
        val senha = SegurancaUtils.temSenha(this, id)
        val numerica = SegurancaUtils.credencialNumerica(this, id)
        val rotulo = if (numerica) "PIN" else "senha"
        val credencial = EditText(this).apply {
            hint = if (!numerica) "Senha local" else if (senha) "PIN local" else "PIN de 4 dígitos"
            inputType = if (!numerica) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(if (senha) 128 else 4))
            isSaveEnabled = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            }
        }
        val campos = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, 0, pad, 0)
            FotosPerfil.foto(context, perfil.foto)?.takeIf { it.isFile }?.let { foto ->
                val lado = pad * 3
                addView(ImageView(context).apply {
                    setImageURI(Uri.fromFile(foto))
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                }, LinearLayout.LayoutParams(lado, lado).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
            }
            addView(credencial)
            val vinculado = ContaLuminous.disponivel &&
                runCatching { (application as WalletApplication).contaLuminous.vinculo(id) != null }.getOrDefault(false)
            if (!confirmarSenha && vinculado) {
                addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    setText(R.string.conta_luminous_usar_senha)
                    setOnClickListener {
                        entradaDialog?.dismiss()
                        mostrarContaLuminous(id, desbloqueio = true)
                    }
                })
            }
            if (!confirmarSenha) {
                addView(MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    setText(R.string.conta_esqueci_pin)
                    setOnClickListener {
                        if (vinculado) {
                            entradaDialog?.dismiss()
                            mostrarContaLuminous(id, desbloqueio = true, recuperarPin = true)
                        } else {
                            com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                                .setTitle(R.string.conta_esqueci_pin).setMessage(R.string.conta_recuperar_pin_local)
                                .setPositiveButton(R.string.fechar, null).show()
                        }
                    }
                })
            }
        }
        val usarDigital = !confirmarSenha && biometria.cadastrada(id) && biometria.disponivel(id)
        val trocarPerfil = !confirmarSenha && !cancelavel && SegurancaUtils.perfis(this).size > 1
        val dialog = com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
            .setTitle(if (confirmarSenha) "Confirmar $rotulo · ${perfil.nomeExibicao}" else "Desbloquear · ${perfil.nomeExibicao}")
            .setView(campos)
            .setCancelable(cancelavel)
            .setPositiveButton(if (confirmarSenha) R.string.confirmar else R.string.desbloquear_perfil, null)
            .apply {
                if (cancelavel) setNegativeButton(R.string.cancelar, null)
                if (usarDigital) setNeutralButton("Usar digital", null)
                else if (trocarPerfil) setNeutralButton("Trocar perfil", null)
            }
            .create()
        entradaDialog = dialog
        dialog.setOnDismissListener {
            if (entradaDialog === dialog) entradaDialog = null
            credencial.text.clear()
        }
        if (usarDigital || numerica) {
            val teclado = if (usarDigital) WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                else WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or teclado)
        }
        dialog.show()
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        dialog.window?.setDimAmount(1f)
        fun liberar() {
            if (entradaDialog !== dialog || !dialog.isShowing || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
            dialog.dismiss()
            autorizado()
        }
        val confirmar = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        fun mostrarTecladoNumerico() {
            if (!numerica || !dialog.isShowing) return
            credencial.requestFocus()
            credencial.post {
                if (dialog.isShowing) dialog.window?.let {
                    WindowCompat.getInsetsController(it, credencial).show(androidx.core.view.WindowInsetsCompat.Type.ime())
                }
            }
        }
        fun tentarDigital() {
            if (entradaDialog !== dialog || !dialog.isShowing || !confirmar.isEnabled ||
                !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) || supportFragmentManager.isStateSaved) return
            biometria.desbloquear(id, ::liberar, ::mostrarTecladoNumerico) {
                credencial.error = it
                mostrarTecladoNumerico()
            }
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            if (usarDigital) tentarDigital()
            else if (trocarPerfil) {
                dialog.dismiss()
                abrirSelecaoPerfil()
            }
        }
        confirmar.setOnClickListener {
            val digitado = credencial.text.toString()
            confirmar.isEnabled = false
            lifecycleScope.launch {
                try {
                    val valido = withContext(Dispatchers.IO) { SegurancaUtils.verificarCredencial(applicationContext, id, digitado) }
                    if (!dialog.isShowing) return@launch
                    if (valido) liberar() else {
                        val segundos = SegurancaUtils.segundosDeBloqueio(this@MainActivity, id)
                        credencial.error = if (segundos > 0) "Tente novamente em $segundos s."
                            else if (numerica) "PIN incorreto." else "Senha incorreta."
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    credencial.error = "Não foi possível verificar a credencial."
                } finally {
                    confirmar.isEnabled = true
                }
            }
        }
        if (usarDigital) credencial.post { tentarDigital() }
        else mostrarTecladoNumerico()
    }

    private fun configurarNavegacao() {
        if (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) == null) trocarFragment(R.id.nav_inicio)
        binding.bottomNavigation.menu.findItem(R.id.nav_familia).icon =
            androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_people)?.mutate()?.apply {
                setTint(getColor(R.color.luminous_teal))
            }
        binding.bottomNavigation.setOnItemReselectedListener { trocarFragment(it.itemId) }
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            trocarFragment(item.itemId)
            true
        }
    }

    fun abrirCartoes() = trocarFragment(R.id.nav_cartoes)

    fun voltarMovimento() = trocarFragment(R.id.nav_lancamentos)

    fun navegarParaAba(idAba: Int) { binding.bottomNavigation.selectedItemId = idAba }

    private fun trocarFragment(id: Int) {
        if (supportFragmentManager.isStateSaved) return
        val tag = "aba_$id"
        val selecionado = supportFragmentManager.findFragmentByTag(tag) ?: when (id) {
            R.id.nav_lancamentos -> LancamentosFragment()
            R.id.nav_cartoes -> CartoesFragment()
            R.id.nav_familia -> FamiliaFragment()
            R.id.nav_planejar -> PlanejarFragment()
            R.id.nav_mais -> MaisFragment()
            else -> InicioFragment()
        }
        val transacao = supportFragmentManager.beginTransaction().setReorderingAllowed(true)
        supportFragmentManager.fragments.filter { it.id == R.id.nav_host_fragment && it != selecionado }.forEach {
            transacao.hide(it).setMaxLifecycle(it, androidx.lifecycle.Lifecycle.State.STARTED)
        }
        if (selecionado.isAdded) transacao.show(selecionado) else transacao.add(R.id.nav_host_fragment, selecionado, tag)
        transacao.setMaxLifecycle(selecionado, androidx.lifecycle.Lifecycle.State.RESUMED).commit()
    }

    private fun observarAlertas() {
        lifecycleScope.launch {
            viewModel.mensagemAlerta.collectLatest { msg ->
                if (msg != null) {
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    viewModel.limparMensagem()
                }
            }
        }
    }
}
