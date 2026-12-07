package br.com.luminous.wallet.ui

import android.app.Dialog
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import android.os.Bundle
import android.util.Patterns
import android.view.WindowManager
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.WalletApplication
import br.com.luminous.wallet.databinding.DialogContaLuminousBinding
import br.com.luminous.wallet.databinding.CamposContaLuminousBinding
import br.com.luminous.wallet.homologacao.CadastroConfirmado
import br.com.luminous.wallet.homologacao.FalhaApi
import br.com.luminous.wallet.homologacao.OidcRetornoActivity
import br.com.luminous.wallet.comum.SegurancaUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ContaLuminousDialogFragment : DialogFragment() {
    private var tela: DialogContaLuminousBinding? = null
    private var ocupado = false
    private var oidc: LoginOidc? = null

    private data class LoginOidc(val verificador: String, val inicio: Long, val pin: String?)
    private val desbloqueio get() = requireArguments().getBoolean(DESBLOQUEIO)
    private val recuperarPin get() = requireArguments().getBoolean(RECUPERAR_PIN)
    private val perfil get() = requireArguments().getString(PERFIL)

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val campos = DialogContaLuminousBinding.inflate(layoutInflater)
        tela = campos
        val conta = campos.contaLuminous
        val email = requireArguments().getString(EMAIL)
        conta.modosConta.isVisible = !desbloqueio && email == null
        conta.modosConta.check(R.id.entrar_conta_luminous)
        conta.emailContaLuminous.setText(email.orEmpty())
        conta.emailContaLuminous.isEnabled = email == null
        campos.novoPinConta.isVisible = recuperarPin
        campos.confirmaPinConta.isVisible = recuperarPin
        if (recuperarPin) conta.orientacaoContaLuminous.setText(R.string.conta_redefinir_pin_ajuda)
        campos.esqueciSenhaConta.setOnClickListener {
            campos.erroConta.setText(R.string.conta_recuperar_senha_indisponivel)
        }
        conta.modosConta.setOnCheckedChangeListener { _, modo ->
            conta.rotuloSenhaContaLuminous.helperText = if (modo == R.id.criar_conta_luminous)
                getString(R.string.conta_luminous_senha_regra) else null
            campos.erroConta.text = ""
        }
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(when {
                recuperarPin -> R.string.conta_redefinir_pin
                desbloqueio -> R.string.conta_luminous_entrar
                else -> R.string.conta_luminous_vincular
            })
            .setView(campos.root)
            .setPositiveButton(if (recuperarPin) R.string.salvar else if (desbloqueio) R.string.desbloquear_perfil else R.string.confirmar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()
    }

    override fun onStart() {
        super.onStart()
        val caixa = requireDialog() as AlertDialog
        caixa.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        caixa.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        caixa.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { entrar() }
        tela?.entrarOidc?.setOnClickListener { iniciarOidc() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                OidcRetornoActivity.codigo.collect { codigo ->
                    if (codigo != null && OidcRetornoActivity.codigo.compareAndSet(codigo, null)) concluirOidc(codigo)
                }
            }
        }
        lifecycleScope.launch {
            val aplicativo = requireActivity().application as WalletApplication
            val config = try {
                withContext(Dispatchers.IO) { aplicativo.contaLuminous.http.get("/auth/oidc/configuracao").corpo }
            } catch (erro: CancellationException) { throw erro }
            catch (_: Exception) { return@launch }
            val campos = tela ?: return@launch
            campos.entrarOidc.isVisible = config.optBoolean("oidc") && perfil != null
            if (!config.optBoolean("senha", true)) {
                campos.contaLuminous.root.isVisible = false
                campos.esqueciSenhaConta.isVisible = false
                (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isVisible = false
            }
        }
    }

    override fun onStop() {
        tela?.contaLuminous?.senhaContaLuminous?.text?.clear()
        tela?.pinRecuperacao?.text?.clear()
        tela?.confirmacaoPinRecuperacao?.text?.clear()
        super.onStop()
    }

    override fun onDismiss(dialog: android.content.DialogInterface) {
        super.onDismiss(dialog)
        val principal = activity as? MainActivity ?: return
        if (!principal.isChangingConfigurations) {
            principal.window.decorView.post { principal.retomarAcesso() }
        }
    }

    override fun onDestroyView() {
        tela = null
        super.onDestroyView()
    }

    private fun iniciarOidc() {
        val campos = tela ?: return
        val principal = activity as? MainActivity ?: return
        val id = perfil ?: return
        if (ocupado) return
        val anterior = oidc
        if (!desbloqueio && id != principal.viewModel.perfilDesbloqueado && anterior == null) return
        val pin = if (recuperarPin) campos.pinRecuperacao.text.toString() else null
        if (pin != null && (!SegurancaUtils.pinNovoValido(pin) || pin != campos.confirmacaoPinRecuperacao.text.toString())) {
            campos.confirmacaoPinRecuperacao.error = "Informe o mesmo PIN numérico de 4 a 128 dígitos nos dois campos."
            return
        }
        val flags = Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        val verificador = Base64.encodeToString(bytes, flags)
        val desafio = Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verificador.toByteArray()), flags)
        val origem = (principal.application as WalletApplication).contaLuminous.http.origem
        val url = Uri.parse(origem + "/auth/oidc/entrar").buildUpon().appendQueryParameter("desafio", desafio).build()
        oidc = LoginOidc(verificador, SystemClock.elapsedRealtime(), pin)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url))
            campos.erroConta.setText(R.string.conta_oidc_cancelado)
        } catch (_: android.content.ActivityNotFoundException) {
            oidc = null
            campos.erroConta.setText(R.string.conta_oidc_repetir)
        }
    }

    private fun concluirOidc(codigo: String) {
        val campos = tela ?: return
        val principal = activity as? MainActivity ?: return
        val id = perfil ?: return
        val pendente = oidc ?: return
        if (ocupado) return
        if (SystemClock.elapsedRealtime() - pendente.inicio > 5 * 60_000L) {
            oidc = null
            campos.erroConta.setText(R.string.conta_oidc_repetir)
            return
        }
        val repositorio = (principal.application as WalletApplication).contaLuminous
        lifecycleScope.launch {
            ocupar(true)
            campos.erroConta.text = ""
            try {
                withContext(Dispatchers.IO) { repositorio.concluirOidc(id, codigo, pendente.verificador, pendente.pin) }
                oidc = null
                if (recuperarPin) Toast.makeText(principal, R.string.conta_pin_redefinido, Toast.LENGTH_SHORT).show()
                principal.contaLuminousAutenticada(id, desbloqueio = true)
                dismissAllowingStateLoss()
            } catch (erro: CancellationException) { throw erro }
            catch (erro: Exception) {
                campos.erroConta.text = erro.message
            } finally {
                ocupar(false)
            }
        }
    }

    private fun entrar() {
        val campos = tela ?: return
        if (ocupado) return
        val principal = activity as? MainActivity ?: return
        val id = perfil
        if (!desbloqueio && id != principal.viewModel.perfilDesbloqueado) return
        val conta = campos.contaLuminous
        val cadastro = conta.modosConta.checkedRadioButtonId == R.id.criar_conta_luminous
        val (email, senha) = conta.credenciais(cadastro) ?: return
        val pin = campos.pinRecuperacao.text.toString()
        if (recuperarPin && (!SegurancaUtils.pinNovoValido(pin) || pin != campos.confirmacaoPinRecuperacao.text.toString())) {
            campos.confirmacaoPinRecuperacao.error = "Informe o mesmo PIN numérico de 4 a 128 dígitos nos dois campos."
            return
        }
        val repositorio = (principal.application as WalletApplication).contaLuminous
        lifecycleScope.launch {
            ocupar(true)
            campos.erroConta.text = ""
            try {
                val destino = withContext(Dispatchers.IO) {
                    if (recuperarPin) requireNotNull(id).also { repositorio.recuperarPin(it, senha, pin) }
                    else repositorio.entrar(email, senha, id, cadastro).first
                }
                if (recuperarPin) Toast.makeText(principal, R.string.conta_pin_redefinido, Toast.LENGTH_SHORT).show()
                principal.contaLuminousAutenticada(destino, desbloqueio)
                dismissAllowingStateLoss()
            } catch (erro: CancellationException) { throw erro }
            catch (_: CadastroConfirmado) {
                conta.modosConta.check(R.id.entrar_conta_luminous)
                campos.erroConta.setText(R.string.conta_luminous_cadastro_confirmado)
            } catch (erro: FalhaApi) {
                if (erro.codigo == "EMAIL_INDISPONIVEL") campos.erroConta.setText(R.string.conta_luminous_entrar_existente)
                else campos.erroConta.text = erro.message
            } catch (erro: Exception) {
                campos.erroConta.text = erro.message
            } finally {
                ocupar(false)
            }
        }
    }

    private fun ocupar(valor: Boolean) {
        ocupado = valor
        tela?.entrarOidc?.isEnabled = !valor
        isCancelable = !valor
        val caixa = dialog as? AlertDialog ?: return
        caixa.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = !valor
        caixa.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = !valor
    }

    companion object {
        const val TAG = "conta_luminous"
        private const val PERFIL = "perfil"
        private const val DESBLOQUEIO = "desbloqueio"
        private const val EMAIL = "email"
        private const val RECUPERAR_PIN = "recuperar_pin"

        fun novo(perfil: String?, desbloqueio: Boolean, email: String?, recuperarPin: Boolean = false) = ContaLuminousDialogFragment().apply {
            arguments = Bundle().apply {
                putString(PERFIL, perfil)
                putBoolean(DESBLOQUEIO, desbloqueio)
                putString(EMAIL, email)
                putBoolean(RECUPERAR_PIN, recuperarPin)
            }
        }
    }
}

internal fun CamposContaLuminousBinding.credenciais(cadastro: Boolean): Pair<String, String>? {
    val email = emailContaLuminous.text.toString().trim()
    val senha = senhaContaLuminous.text.toString()
    if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
        emailContaLuminous.error = root.context.getString(R.string.conta_luminous_email_invalido)
        return null
    }
    val erroSenha = when {
        cadastro && senha.length !in 12..128 -> R.string.conta_luminous_senha_regra
        senha.isEmpty() -> R.string.conta_luminous_informe_senha
        else -> return email to senha
    }
    senhaContaLuminous.error = root.context.getString(erroSenha)
    return null
}
