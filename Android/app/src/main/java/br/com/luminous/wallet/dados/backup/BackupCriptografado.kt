package br.com.luminous.wallet.dados.backup

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal object BackupCriptografado {
    private const val VERSAO = "LWB2"
    private const val SHA256 = "PBKDF2-SHA256"
    private const val SHA1 = "PBKDF2-SHA1"
    private val aleatorio = SecureRandom()

    fun protegido(texto: String): Boolean = texto.startsWith("$VERSAO\n")

    fun cifrar(texto: String, senha: String): String {
        require(senha.length >= 12) { "Use uma senha de backup com pelo menos 12 caracteres." }
        val salt = ByteArray(16).also(aleatorio::nextBytes)
        val iv = ByteArray(12).also(aleatorio::nextBytes)
        val kdf = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            SHA256
        } catch (_: java.security.NoSuchAlgorithmException) {
            SHA1
        }
        val dados = cipher(Cipher.ENCRYPT_MODE, senha, salt, iv, kdf).doFinal(texto.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return listOf(VERSAO, kdf, encoder.encodeToString(salt), encoder.encodeToString(iv),
            encoder.encodeToString(dados)).joinToString("\n")
    }

    fun decifrar(texto: String, senha: String): String {
        val partes = texto.split('\n', limit = 6)
        require(partes.size == 5 && partes[0] == VERSAO) { "Formato de backup protegido inválido." }
        val kdf = partes[1]
        val decoder = Base64.getDecoder()
        val salt = decoder.decode(partes[2])
        val iv = decoder.decode(partes[3])
        require(salt.size == 16 && iv.size == 12) { "Cabeçalho de backup inválido." }
        val cifrado = decoder.decode(partes[4])
        return try {
            cipher(Cipher.DECRYPT_MODE, senha, salt, iv, kdf).doFinal(cifrado).toString(Charsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("Senha incorreta ou arquivo corrompido.")
        }
    }

    private fun cipher(modo: Int, senha: String, salt: ByteArray, iv: ByteArray, kdf: String): Cipher {
        val (algoritmo, iteracoes) = when (kdf) {
            SHA256 -> "PBKDF2WithHmacSHA256" to 600_000
            SHA1 -> "PBKDF2WithHmacSHA1" to 1_400_000
            else -> throw IllegalArgumentException("Derivação de chave incompatível.")
        }
        val factory = try {
            SecretKeyFactory.getInstance(algoritmo)
        } catch (_: java.security.NoSuchAlgorithmException) {
            throw IllegalArgumentException("Este backup requer Android 8 ou superior para ser aberto.")
        }
        // A representação ASCII preserva senhas Unicode entre implementações de PBKDF2 do Android.
        val bytes = senha.toByteArray(StandardCharsets.UTF_8)
        val chars = Base64.getEncoder().encodeToString(bytes).toCharArray()
        bytes.fill(0)
        val spec = PBEKeySpec(chars, salt, iteracoes, 256)
        chars.fill('\u0000')
        val chave = try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(modo, SecretKeySpec(chave, "AES"), GCMParameterSpec(128, iv))
                updateAAD("$VERSAO\n$kdf".toByteArray(Charsets.US_ASCII))
            }
        } finally {
            chave.fill(0)
        }
    }
}
