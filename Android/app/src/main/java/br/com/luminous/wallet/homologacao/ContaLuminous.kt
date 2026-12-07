package br.com.luminous.wallet.homologacao

import android.content.Context
import br.com.luminous.wallet.BuildConfig
import br.com.luminous.wallet.comum.SegurancaUtils
import org.json.JSONObject

internal data class ContaVinculada(val id: String, val email: String)

internal class ContaLuminous(private val contexto: Context, val http: ApiHttp) {
    private val indice = CofreHomologacao(contexto, http.origem, "vinculos-perfis")

    fun repositorio(perfil: String) = SessaoRemotaRepositorio(http, CofreHomologacao(contexto, http.origem, perfil))

    fun perfilCompartilhado(perfil: String) = PerfilCompartilhadoRepositorio(contexto, http, repositorio(perfil))

    fun vinculo(perfil: String): ContaVinculada? = lerVinculo(indice.ler(VINCULOS)?.optJSONObject(perfil))

    fun recuperarPin(perfil: String, senha: String, novoPin: String) {
        val conta = checkNotNull(vinculo(perfil)) { "Este perfil não tem uma conta Luminous vinculada." }
        require(SegurancaUtils.pinNovoValido(novoPin)) { "Use um PIN numérico de 4 a 128 dígitos." }
        val (_, sessao) = entrar(conta.email, senha, perfil)
        check(sessao.identidadeId == conta.id)
        SegurancaUtils.redefinirPinComContaConfirmada(contexto, perfil, novoPin)
    }

    fun recuperar(perfil: String): SessaoApi? {
        val repositorio = repositorio(perfil)
        val sessao = repositorio.recuperar() ?: return null
        return try {
            vincular(perfil, sessao)
            sessao
        } catch (erro: IllegalStateException) {
            repositorio.limpar(sessao)
            throw erro
        }
    }

    fun entrar(
        email: String,
        senha: String,
        perfil: String?,
        cadastro: Boolean = false,
        criarPerfil: (() -> String)? = null
    ): Pair<String, SessaoApi> {
        var destino = perfil
        val repositorio = repositorio(perfil ?: "entrada")
        if (perfil != null && vinculo(perfil) == null) recuperar(perfil)
        if (cadastro) {
            if (perfil != null && vinculo(perfil) != null) throw ContaDiferenteDoPerfil()
            repositorio.cadastrar(email, senha)
        }
        val sessao = try {
            repositorio.entrar(email, senha) { sessao ->
                val id = vincular(sessao, perfil, criarPerfil)
                destino = id
                repositorio(id)
            }
        } catch (erro: FalhaApi) {
            if (cadastro) throw CadastroConfirmado()
            throw erro
        }
        return checkNotNull(destino) to sessao
    }

    fun concluirOidc(perfil: String, codigo: String, verificador: String, novoPin: String?) {
        val anterior = if (novoPin != null) checkNotNull(vinculo(perfil)) else null
        val sessao = repositorio(perfil).concluirOidc(codigo, verificador) { sessao ->
            if (anterior != null && anterior.id != sessao.identidadeId) throw ContaDiferenteDoPerfil()
            vincular(perfil, sessao)
            repositorio(perfil)
        }
        if (novoPin != null && anterior?.id == sessao.identidadeId) {
            SegurancaUtils.redefinirPinComContaConfirmada(contexto, perfil, novoPin)
        }
    }

    private fun vincular(sessao: SessaoApi, perfil: String?, criarPerfil: (() -> String)?): String =
        indice.atomico {
            val dados = indice.ler(VINCULOS) ?: JSONObject()
            val conta = ContaVinculada(sessao.identidadeId, sessao.email)
            val id = perfil ?: encontrarPerfil(dados, conta.id) ?: checkNotNull(criarPerfil) {
                "Esta conta não está vinculada a um perfil neste aparelho."
            }.invoke()
            validarVinculo(dados, id, conta)
            gravarVinculo(dados, id, conta)
            id
        }

    private fun vincular(perfil: String, sessao: SessaoApi) = vincular(sessao, perfil, criarPerfil = null)

    private fun validarVinculo(dados: JSONObject, perfil: String, conta: ContaVinculada) {
        val atual = lerVinculo(dados.optJSONObject(perfil))
        if (atual != null && atual.id != conta.id) throw ContaDiferenteDoPerfil()
        val outro = encontrarPerfil(dados, conta.id)
        if (outro != null && outro != perfil) throw ContaEmOutroPerfil()
    }

    private fun gravarVinculo(dados: JSONObject, perfil: String, conta: ContaVinculada) {
        if (lerVinculo(dados.optJSONObject(perfil)) == conta) return
        dados.put(perfil, JSONObject().put("id", conta.id).put("email", conta.email))
        indice.gravar(VINCULOS, dados)
    }

    private fun encontrarPerfil(dados: JSONObject, id: String): String? =
        SegurancaUtils.perfis(contexto).firstOrNull { lerVinculo(dados.optJSONObject(it.id))?.id == id }?.id

    private fun lerVinculo(dados: JSONObject?) = dados?.let { ContaVinculada(it.getString("id"), it.getString("email")) }

    companion object {
        private const val VINCULOS = "contas"
        val disponivel: Boolean get() = BuildConfig.HOMOLOGACAO_URL.isNotBlank()
        fun criar(contexto: Context) = ContaLuminous(contexto.applicationContext,
            ApiHttp(BuildConfig.HOMOLOGACAO_URL, BuildConfig.HOMOLOGACAO_CERTIFICADO))
    }
}

internal class ContaEmOutroPerfil : IllegalStateException("Esta conta já está vinculada a outro perfil neste aparelho.")
internal class ContaDiferenteDoPerfil : IllegalStateException("Use a conta Luminous já vinculada a este perfil.")
internal class CadastroConfirmado : Exception()
