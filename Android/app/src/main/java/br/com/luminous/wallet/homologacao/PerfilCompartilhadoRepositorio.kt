package br.com.luminous.wallet.homologacao

import android.content.Context
import android.util.Base64
import br.com.luminous.wallet.comum.FotosPerfil
import br.com.luminous.wallet.comum.PerfilLocal
import br.com.luminous.wallet.comum.SegurancaUtils
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

internal data class FotoCompartilhada(val tipo: String, val base64: String) {
    fun bytes(): ByteArray {
        require(tipo in setOf("image/jpeg", "image/png") && base64.length <= 699052)
        return Base64.decode(base64, Base64.DEFAULT).also { require(it.size <= 512 * 1024) }
    }
}

internal data class PerfilCompartilhado(val nome: String?, val apelido: String?, val foto: FotoCompartilhada?, val revisao: Long) {
    val vazio get() = nome == null && apelido == null && foto == null && revisao == 1L
}

internal class PerfilCompartilhadoRepositorio(
    private val contexto: Context,
    private val http: ApiHttp,
    private val sessoes: SessaoRemotaRepositorio
) {
    fun consultar(sessao: SessaoApi) = ler(http.get("/me/perfil", sessao.cookie).corpo)

    fun publicar(sessao: SessaoApi, perfil: PerfilCompartilhado): PerfilCompartilhado {
        val foto = perfil.foto?.let { JSONObject().put("tipo", it.tipo).put("base64", it.base64) }
        val dados = JSONObject().put("nome", perfil.nome ?: JSONObject.NULL).put("apelido", perfil.apelido ?: JSONObject.NULL)
            .put("foto", foto ?: JSONObject.NULL).put("expectedRevision", perfil.revisao)
        return ler(http.put("/me/perfil", dados.toString(), sessoes.csrf(sessao), sessao.cookie).corpo)
    }

    fun copiarDoAparelho(perfil: PerfilLocal, revisao: Long) =
        PerfilCompartilhado(perfil.nome, perfil.apelido.ifBlank { null }, fotoLocal(FotosPerfil.foto(contexto, perfil.foto)), revisao)

    fun fotoLocal(arquivo: File?): FotoCompartilhada? = arquivo?.takeIf(File::isFile)?.let {
        require(it.length() in 1..512 * 1024L) { "Escolha uma imagem de até 512 KiB." }
        FotoCompartilhada("image/jpeg", Base64.encodeToString(it.readBytes(), Base64.NO_WRAP))
    }

    fun aplicarNoAparelho(id: String, perfil: PerfilCompartilhado) {
        if (perfil.vazio) return
        val antigo = SegurancaUtils.perfil(contexto, id)
        val nome = perfil.nome ?: antigo.nome
        val apelido = perfil.apelido.orEmpty()
        val fotoAnterior = FotosPerfil.foto(contexto, antigo.foto)
        val atual = perfil.foto
        val bytes = atual?.bytes()
        val assinatura = bytes?.let { Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(it), Base64.NO_WRAP) }
        val mesmaFoto = if (bytes == null) fotoAnterior == null else fotoAnterior?.isFile == true &&
            (assinatura == SegurancaUtils.assinaturaFotoCompartilhada(contexto, id) || bytes.contentEquals(fotoAnterior.readBytes()))
        if (mesmaFoto && antigo.nome == nome && antigo.apelido == apelido) return
        val nova = if (mesmaFoto) antigo.foto else bytes?.let { FotosPerfil.importarCompartilhada(contexto, it) }
        try {
            SegurancaUtils.aplicarDadosDePerfil(contexto, id, nome, apelido, nova, assinatura)
        } catch (erro: Exception) {
            if (!mesmaFoto) FotosPerfil.foto(contexto, nova)?.delete()
            throw erro
        }
        if (!mesmaFoto) fotoAnterior?.delete()
    }

    private fun ler(dados: JSONObject): PerfilCompartilhado {
        fun texto(chave: String) = if (dados.isNull(chave)) null else dados.getString(chave)
        val foto = dados.optJSONObject("foto")?.let { FotoCompartilhada(it.getString("tipo"), it.getString("base64")) }
        return PerfilCompartilhado(texto("nome"), texto("apelido"), foto, dados.getLong("revision"))
    }
}
