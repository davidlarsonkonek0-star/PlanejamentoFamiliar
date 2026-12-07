package br.com.luminous.wallet.homologacao

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class CofreHomologacao(context: Context, origem: String, perfilLocal: String) {
    private val escopo = hash("$origem|$perfilLocal")
    private val pasta = context.noBackupFilesDir

    fun <T> atomico(acao: () -> T): T = synchronized(trava, acao)

    fun ler(tipo: String): JSONObject? = atomico {
        val cifrado = try { arquivo(tipo).readFully() } catch (_: FileNotFoundException) { return@atomico null }
        require(cifrado.size > 12) { "O armazenamento de homologação está ilegível." }
        val cifra = Cipher.getInstance("AES/GCM/NoPadding")
        cifra.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, cifrado, 0, 12))
        cifra.updateAAD("$escopo|$tipo".toByteArray())
        JSONObject(cifra.doFinal(cifrado, 12, cifrado.size - 12).toString(Charsets.UTF_8))
    }

    fun gravar(tipo: String, dados: JSONObject) = atomico {
        val cifra = Cipher.getInstance("AES/GCM/NoPadding")
        cifra.init(Cipher.ENCRYPT_MODE, chave())
        cifra.updateAAD("$escopo|$tipo".toByteArray())
        val cifrado = cifra.iv + cifra.doFinal(dados.toString().toByteArray(Charsets.UTF_8))
        val arquivo = arquivo(tipo)
        val stream = arquivo.startWrite()
        try {
            stream.write(cifrado)
            arquivo.finishWrite(stream)
        } catch (erro: Exception) {
            arquivo.failWrite(stream)
            throw erro
        }
    }

    fun apagar(tipo: String) = atomico { arquivo(tipo).delete() }

    private fun arquivo(tipo: String) = AtomicFile(File(pasta, "homologacao-$escopo-${hash(tipo)}.aes"))

    private companion object {
        const val ALIAS = "luminous.homologacao.v1"
        val trava = Any()

        fun hash(valor: String) = MessageDigest.getInstance("SHA-256").digest(valor.toByteArray())
            .joinToString("") { "%02x".format(it) }

        fun chave(): SecretKey {
            val armazenamento = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            return (armazenamento.getKey(ALIAS, null) as? SecretKey) ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
                    init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build())
                }.generateKey()
        }
    }
}
