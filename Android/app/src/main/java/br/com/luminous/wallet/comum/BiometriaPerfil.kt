package br.com.luminous.wallet.comum

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class BiometriaPerfil(private val activity: FragmentActivity) {
    private val prefs = activity.applicationContext.getSharedPreferences("luminous_biometria_perfil", Context.MODE_PRIVATE)
    private var prompt: BiometricPrompt? = null
    private var aliasEmCriacao: String? = null

    fun permitido(id: String) = SegurancaUtils.temSenha(activity, id) &&
        SegurancaUtils.perfis(activity).singleOrNull()?.id == id

    fun disponivel(id: String) = permitido(id) && BiometricManager.from(activity)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    fun cadastrada(id: String) = permitido(id) && prefs.contains("$id.alias")

    fun ativar(id: String, sucesso: () -> Unit, erro: (String) -> Unit) {
        if (!disponivel(id)) return erro("Digital indisponível para este perfil.")
        if (prompt != null) return
        val alias = "luminous.bio.${UUID.randomUUID()}"
        try {
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
            if (Build.VERSION.SDK_INT >= 30) spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            else @Suppress("DEPRECATION") spec.setUserAuthenticationValidityDurationSeconds(-1)
            aliasEmCriacao = alias
            val chave = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                init(spec.build())
            }.generateKey()
            val cifra = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, chave) }
            autenticar("Ativar digital", cifra, erro) { autenticada ->
                check(permitido(id))
                val cifraPerfil = autenticada.doFinal(id.toByteArray(Charsets.UTF_8))
                val anterior = prefs.getString("$id.alias", null)
                check(prefs.edit().putString("$id.alias", alias)
                    .putString("$id.iv", codificar(autenticada.iv)).putString("$id.token", codificar(cifraPerfil)).commit())
                aliasEmCriacao = null
                anterior?.let(::apagarChave)
                sucesso()
            }
        } catch (_: Exception) {
            limparTentativa()
            erro("Não foi possível ativar a digital.")
        }
    }

    fun desbloquear(id: String, sucesso: () -> Unit, alternativa: () -> Unit, erro: (String) -> Unit) {
        val rotulo = if (SegurancaUtils.credencialNumerica(activity, id)) "PIN" else "senha"
        if (!cadastrada(id) || !disponivel(id)) return erro("Digital indisponível. Use $rotulo.")
        if (prompt != null) return
        val segundos = SegurancaUtils.segundosDeBloqueio(activity, id)
        if (segundos > 0) return erro("Tente novamente em $segundos s.")
        try {
            val alias = requireNotNull(prefs.getString("$id.alias", null))
            val chave = keystore().getKey(alias, null) as? SecretKey ?: throw KeyPermanentlyInvalidatedException()
            val iv = decodificar(requireNotNull(prefs.getString("$id.iv", null)))
            val token = decodificar(requireNotNull(prefs.getString("$id.token", null)))
            val cifra = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, chave, GCMParameterSpec(128, iv)) }
            autenticar("Desbloquear com digital", cifra, erro, "Usar $rotulo", alternativa) { autenticada ->
                check(permitido(id) && SegurancaUtils.segundosDeBloqueio(activity, id) == 0L)
                check(MessageDigest.isEqual(autenticada.doFinal(token), id.toByteArray(Charsets.UTF_8)))
                sucesso()
            }
        } catch (_: KeyPermanentlyInvalidatedException) {
            desativar(id)
            erro("A biometria mudou. Use $rotulo e ative a digital novamente.")
        } catch (_: Exception) {
            erro("Não foi possível verificar a digital. Use $rotulo.")
        }
    }

    fun desativar(id: String): Boolean {
        val alias = prefs.getString("$id.alias", null)
        if (alias == null) return true
        val removida = prefs.edit().remove("$id.alias").remove("$id.iv").remove("$id.token").commit()
        if (removida) apagarChave(alias)
        return removida
    }

    fun cancelar() {
        val aberto = prompt
        limparTentativa()
        aberto?.cancelAuthentication()
    }

    private fun autenticar(titulo: String, cifra: Cipher, erro: (String) -> Unit, rotuloAlternativa: String = "Cancelar",
        alternativa: () -> Unit = {}, verificar: (Cipher) -> Unit) {
        lateinit var atual: BiometricPrompt
        atual = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (prompt !== atual) return
                try { verificar(requireNotNull(result.cryptoObject?.cipher)) }
                catch (_: Exception) { erro("Não foi possível concluir com a digital.") }
                finally { limparTentativa() }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (prompt !== atual) return
                limparTentativa()
                when (errorCode) {
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON -> alternativa()
                    BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_CANCELED -> Unit
                    else -> erro(errString.toString())
                }
            }
        })
        prompt = atual
        atual.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(titulo)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText(rotuloAlternativa)
            .build(), BiometricPrompt.CryptoObject(cifra))
    }

    private fun limparTentativa() {
        prompt = null
        aliasEmCriacao?.let(::apagarChave)
        aliasEmCriacao = null
    }

    private fun keystore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun apagarChave(alias: String) { runCatching { keystore().deleteEntry(alias) } }
    private fun codificar(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decodificar(texto: String) = Base64.decode(texto, Base64.DEFAULT)
}
