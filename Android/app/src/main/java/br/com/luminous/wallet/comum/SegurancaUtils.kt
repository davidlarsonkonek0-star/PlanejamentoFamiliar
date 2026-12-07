package br.com.luminous.wallet.comum

import android.content.Context
import br.com.luminous.wallet.dominio.modelo.PROPRIETARIO_PADRAO
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import androidx.core.content.edit

data class PerfilLocal(val id: String, val nome: String, val apelido: String = "", val foto: String? = null) {
    val nomeExibicao: String get() = apelido.ifBlank { nome }
}

object SegurancaUtils {
    private const val PREFS_NAME = "luminous_wallet_seguranca"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_PIN_ATIVO = "pin_ativo"
    private const val KEY_PROPRIETARIO_ATIVO = "proprietario_ativo"
    private val nomesLegados = linkedMapOf(PROPRIETARIO_PADRAO to "Pai", "mae_cogestora" to "Mãe",
        "filho_dependente" to "Dependente")

    fun sha256(texto: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(texto.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun obterProprietarioAtivo(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_PROPRIETARIO_ATIVO, PROPRIETARIO_PADRAO) ?: PROPRIETARIO_PADRAO
    }

    fun perfilSelecionado(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .contains(KEY_PROPRIETARIO_ATIVO)

    fun salvarProprietarioAtivo(context: Context, proprietarioId: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putString(KEY_PROPRIETARIO_ATIVO, proprietarioId)
        }
    }

    fun temPin(context: Context, perfil: String): Boolean =
        preferencias(context).contains("pin.$perfil.hash")

    fun exigePinLegado(context: Context, perfil: String): Boolean =
        perfil == obterProprietarioAtivo(context) && !temSenha(context, perfil) && !temPin(context, perfil) &&
            preferencias(context).getBoolean(KEY_PIN_ATIVO, false)

    fun temSenha(context: Context, perfil: String): Boolean = preferencias(context).contains("perfil.$perfil.senha")

    fun credencialNumerica(context: Context, perfil: String): Boolean =
        !temSenha(context, perfil) || preferencias(context).getBoolean("perfil.$perfil.credencialNumerica", false)

    fun perfis(context: Context): List<PerfilLocal> {
        val prefs = preferencias(context)
        val cadastrados = prefs.all.keys.mapNotNull { chave ->
            chave.takeIf { it.startsWith("perfil.") && it.endsWith(".nome") }
                ?.removePrefix("perfil.")?.removeSuffix(".nome")
        }
        return (nomesLegados.keys + cadastrados).distinct()
            .filter { temSenha(context, it) || temPin(context, it) || exigePinLegado(context, it) }
            .map { perfil(context, it) }
            .sortedBy { it.nomeExibicao.lowercase() }
    }

    fun perfil(context: Context, id: String): PerfilLocal {
        val prefs = preferencias(context)
        return PerfilLocal(id, prefs.getString("perfil.$id.nome", null) ?: nomesLegados[id] ?: "Perfil pessoal",
            prefs.getString("perfil.$id.apelido", "").orEmpty(), prefs.getString("perfil.$id.foto", null))
    }

    fun pinNovoValido(pin: String): Boolean = pin.length in 4..128 && pin.all { it in '0'..'9' }

    @Synchronized
    internal fun aplicarDadosDePerfil(context: Context, id: String, nome: String, apelido: String, foto: String?, assinaturaFoto: String?) {
        require(perfis(context).any { it.id == id } && nome.length in 1..120 && apelido.length <= 60)
        check(preferencias(context).edit().putString("perfil.$id.nome", nome)
            .putString("perfil.$id.apelido", apelido).putString("perfil.$id.foto", foto)
            .putString("perfil.$id.assinaturaFoto", assinaturaFoto).commit())
    }

    internal fun assinaturaFotoCompartilhada(context: Context, id: String): String? =
        preferencias(context).getString("perfil.$id.assinaturaFoto", null)

    @Synchronized
    fun salvarPerfil(context: Context, id: String?, nome: String, apelido: String, foto: String?,
        senhaAtual: String?, novaSenha: String?): PerfilLocal {
        val nomeLimpo = nome.trim()
        val apelidoLimpo = apelido.trim()
        require(nomeLimpo.length in 1..120 && apelidoLimpo.length <= 60) { "Confira o nome e o apelido." }
        val existentes = perfis(context)
        val perfil = id ?: if (existentes.isEmpty()) PROPRIETARIO_PADRAO else UUID.randomUUID().toString()
        if (id != null) {
            require(existentes.any { it.id == id }) { "Perfil indisponível." }
            if (senhaAtual == null || !verificarCredencial(context, id, senhaAtual)) {
                val espera = segundosDeBloqueio(context, id)
                error(if (espera > 0) "Tente novamente em $espera s." else "A credencial atual está incorreta.")
            }
        }
        require(novaSenha?.let(::pinNovoValido) ?: temSenha(context, perfil)) { "Use um PIN com pelo menos 4 dígitos." }
        val prefs = preferencias(context)
        val atualizar = prefs.edit().putString("perfil.$perfil.nome", nomeLimpo)
            .putString("perfil.$perfil.apelido", apelidoLimpo).putString("perfil.$perfil.foto", foto)
        if (foto != prefs.getString("perfil.$perfil.foto", null)) atualizar.remove("perfil.$perfil.assinaturaFoto")
        if (novaSenha != null) gravarPinDePerfil(context, atualizar, perfil, novaSenha)
        check(atualizar.commit()) { "Não foi possível salvar o perfil." }
        return PerfilLocal(perfil, nomeLimpo, apelidoLimpo, foto)
    }

    internal fun podeRecuperarPerfil(context: Context, id: String): Boolean =
        (id in nomesLegados || runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)) &&
            perfis(context).none { it.id == id } && !preferencias(context).contains("perfil.$id.nome")

    @Synchronized
    internal fun registrarPerfilRecuperado(context: Context, id: String, nome: String, pin: String) {
        require(podeRecuperarPerfil(context, id)) { "Esse perfil já está cadastrado ou tem identificação inválida." }
        val nomeLimpo = nome.trim()
        require(nomeLimpo.length in 1..120 && pinNovoValido(pin)) { "Confira o nome e use um PIN numérico." }
        val atualizar = preferencias(context).edit().putString("perfil.$id.nome", nomeLimpo)
        gravarPinDePerfil(context, atualizar, id, pin)
        check(atualizar.commit()) { "Não foi possível cadastrar o perfil recuperado." }
    }

    @Synchronized
    internal fun redefinirPinComContaConfirmada(context: Context, perfil: String, pin: String) {
        require(pinNovoValido(pin) && perfis(context).any { it.id == perfil })
        val perfilAtual = perfil(context, perfil)
        val atualizar = preferencias(context).edit()
            .putString("perfil.$perfil.nome", perfilAtual.nome)
        gravarPinDePerfil(context, atualizar, perfil, pin)
        check(atualizar.commit()) { "Não foi possível redefinir o PIN." }
    }

    private fun gravarPinDePerfil(context: Context, atualizar: android.content.SharedPreferences.Editor, perfil: String, pin: String) {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val encoder = Base64.getEncoder()
        atualizar.putString("perfil.$perfil.salt", encoder.encodeToString(salt))
            .putString("perfil.$perfil.senha", encoder.encodeToString(assinarSenha(perfil, pin, salt)))
            .putBoolean("perfil.$perfil.credencialNumerica", true)
            .remove("pin.$perfil.hash").remove("pin.$perfil.salt").remove("pin.$perfil.versao")
            .remove("pin.$perfil.falhas").remove("pin.$perfil.ate")
        if (exigePinLegado(context, perfil)) atualizar.remove(KEY_PIN_ATIVO).remove(KEY_PIN_HASH).remove(KEY_PIN_SALT)
    }

    @Synchronized
    fun verificarCredencial(context: Context, perfil: String, credencial: String,
        agora: Long = System.currentTimeMillis()): Boolean {
        if (!temSenha(context, perfil)) return verificarPin(context, perfil, credencial, agora)
        if (segundosDeBloqueio(context, perfil, agora) > 0) return false
        val prefs = preferencias(context)
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(requireNotNull(prefs.getString("perfil.$perfil.salt", null)))
        val hash = decoder.decode(requireNotNull(prefs.getString("perfil.$perfil.senha", null)))
        val valido = credencial.length <= 128 && MessageDigest.isEqual(hash, assinarSenha(perfil, credencial, salt))
        registrarResultado(context, perfil, valido, agora)
        return valido
    }

    @Synchronized
    fun salvarPin(context: Context, perfil: String, pin: String) {
        require(pin.matches(Regex("[0-9]{4}"))) { "O PIN deve conter quatro números." }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val encoder = Base64.getEncoder()
        val salvo = preferencias(context).edit()
            .putString("pin.$perfil.salt", encoder.encodeToString(salt))
            .putString("pin.$perfil.hash", encoder.encodeToString(assinarPin(perfil, pin, salt)))
            .putInt("pin.$perfil.versao", 2)
            .remove("pin.$perfil.falhas")
            .remove("pin.$perfil.ate")
            .commit()
        check(salvo) { "Não foi possível armazenar o PIN." }
    }

    fun segundosDeBloqueio(context: Context, perfil: String, agora: Long = System.currentTimeMillis()): Long =
        ((preferencias(context).getLong("pin.$perfil.ate", 0) - agora).coerceAtLeast(0) + 999) / 1000

    @Synchronized
    fun verificarPin(context: Context, perfil: String, pin: String, agora: Long = System.currentTimeMillis()): Boolean {
        val prefs = preferencias(context)
        if (temSenha(context, perfil) || segundosDeBloqueio(context, perfil, agora) > 0) return false
        val valido = if (temPin(context, perfil)) {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(requireNotNull(prefs.getString("pin.$perfil.salt", null)))
            val hash = decoder.decode(requireNotNull(prefs.getString("pin.$perfil.hash", null)))
            val versao = prefs.getInt("pin.$perfil.versao", 1)
            val comparacao = if (versao == 2) assinarPin(perfil, pin, salt) else derivarPinAnterior(pin, salt)
            MessageDigest.isEqual(hash, comparacao).also {
                if (it && versao != 2) salvarPin(context, perfil, pin)
            }
        } else if (exigePinLegado(context, perfil)) {
            val salt = prefs.getString(KEY_PIN_SALT, "").orEmpty()
            val hash = prefs.getString(KEY_PIN_HASH, "").orEmpty()
            MessageDigest.isEqual(hash.toByteArray(), sha256(pin + salt).toByteArray())
        } else false

        registrarResultado(context, perfil, valido, agora)
        return valido
    }

    private fun registrarResultado(context: Context, perfil: String, valido: Boolean, agora: Long) {
        val prefs = preferencias(context)
        prefs.edit(commit = true) {
            if (valido) {
                remove("pin.$perfil.falhas")
                remove("pin.$perfil.ate")
            } else {
                val falhas = (prefs.getInt("pin.$perfil.falhas", 0) + 1).coerceAtMost(12)
                putInt("pin.$perfil.falhas", falhas)
                if (falhas >= 3) {
                    val segundos = (15L shl (falhas - 3)).coerceAtMost(900)
                    putLong("pin.$perfil.ate", agora + segundos * 1000)
                }
            }
        }
    }

    private fun assinarPin(perfil: String, pin: String, salt: ByteArray) =
        assinarSegredo("luminous.perfil.pin.hmac.v2", perfil, pin.toByteArray(Charsets.US_ASCII), salt)

    private fun assinarSenha(perfil: String, senha: String, salt: ByteArray) =
        assinarSegredo("luminous.perfil.senha.hmac.v1", "$perfil\u0000", senha.toByteArray(Charsets.UTF_8), salt)

    private fun assinarSegredo(alias: String, perfil: String, segredo: ByteArray, salt: ByteArray): ByteArray {
        val keystore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val chave = if (keystore.containsAlias(alias)) {
            requireNotNull(keystore.getKey(alias, null) as? SecretKey) { "Chave do perfil indisponível." }
        } else {
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                    .setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKey()
        }
        return Mac.getInstance("HmacSHA256").apply {
            init(chave)
            update(salt)
            update(perfil.toByteArray(Charsets.UTF_8))
        }.doFinal(segredo)
    }

    private fun derivarPinAnterior(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 130_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun preferencias(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
