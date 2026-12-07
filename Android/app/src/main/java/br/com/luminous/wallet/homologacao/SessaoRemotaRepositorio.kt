package br.com.luminous.wallet.homologacao

import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

internal class SessaoApi(val identidadeId: String, val email: String, val sessaoId: String,
    val expiraEm: Instant, val cookie: String)

internal class SessaoRemotaRepositorio(private val http: ApiHttp, private val cofre: CofreHomologacao) {
    fun testarConexao() { if (http.jwt) http.get("/saude") else csrf() }

    fun recuperar(): SessaoApi? = cofre.atomico {
        val dados = cofre.ler("sessao") ?: return@atomico null
        val sessao = sessao(dados, dados.getString("cookie"))
        if (sessao.expiraEm.isAfter(Instant.now())) return@atomico sessao
        cofre.apagar("sessao")
        null
    }

    fun entrar(email: String, senha: String, destino: (SessaoApi) -> SessaoRemotaRepositorio = { this }): SessaoApi {
        val corpo = JSONObject().put("email", email).put("senha", senha)
            .put("nomeDispositivo", "Luminous Wallet Android Homologação").toString()
        return guardar(http.post("/auth/sessoes", corpo, csrf()), destino)
    }

    fun concluirOidc(codigo: String, verificador: String, destino: (SessaoApi) -> SessaoRemotaRepositorio): SessaoApi {
        val corpo = JSONObject().put("codigo", codigo).put("verificador", verificador)
            .put("nomeDispositivo", "Luminous Wallet Android")
        cofre.ler("oidc-dispositivo")?.optString("id")?.takeIf(String::isNotBlank)?.let {
            corpo.put("dispositivoId", it)
        }
        val resposta = http.post("/auth/oidc/sessoes", corpo.toString(), csrf())
        return guardar(resposta, destino) { repositorio ->
            val dispositivoId = UUID.fromString(resposta.corpo.getString("dispositivoId")).toString()
            repositorio.cofre.gravar("oidc-dispositivo", JSONObject().put("id", dispositivoId))
        }
    }

    private fun guardar(resposta: ApiHttp.Resposta, destino: (SessaoApi) -> SessaoRemotaRepositorio,
        preparar: (SessaoRemotaRepositorio) -> Unit = {}): SessaoApi {
        // Na API JWT a "credencial de sessão" é o token devolvido no corpo do login.
        val cookie = (if (http.jwt) resposta.corpo.optString("token").takeIf { it.matches(Regex("""[\w-]+\.[\w-]+\.[\w-]+""")) }
            else resposta.cookies[COOKIE_SESSAO]?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) })
            ?: throw FalhaApi("A API não retornou o cookie de sessão esperado.")
        val sessao = sessao(resposta.corpo, cookie)
        try {
            val repositorio = destino(sessao)
            preparar(repositorio)
            repositorio.cofre.gravar("sessao", resposta.corpo.put("cookie", cookie))
        } catch (erro: Exception) {
            runCatching { sair(sessao) }
            throw erro
        }
        return sessao
    }

    fun cadastrar(email: String, senha: String) {
        val corpo = JSONObject().put("email", email).put("senha", senha).toString()
        http.post("/auth/cadastros", corpo, csrf())
    }

    fun sair(sessao: SessaoApi) {
        try {
            http.post("/me/sessoes/${sessao.sessaoId}/revogar", null, csrf(sessao), sessao.cookie)
        } finally { limpar(sessao) }
    }

    fun limpar(sessao: SessaoApi): Unit = cofre.atomico {
        if (cofre.ler("sessao")?.getString("sessaoId") == sessao.sessaoId) cofre.apagar("sessao")
    }

    fun csrf(sessao: SessaoApi? = null): Csrf {
        if (http.jwt) return Csrf("", "") // JWT não usa CSRF: o token vai no cabeçalho Authorization.
        val resposta = http.get("/auth/csrf", sessao?.cookie)
        val cookie = resposta.cookies[COOKIE_CSRF] ?: throw FalhaApi("A API não retornou o cookie CSRF esperado.")
        val token = resposta.corpo.getString("requestToken")
        return Csrf(token, cookie)
    }

    private fun sessao(dados: JSONObject, cookie: String): SessaoApi {
        val identidade = dados.getJSONObject("identidade")
        return SessaoApi(UUID.fromString(identidade.getString("id")).toString(), identidade.getString("email"),
            UUID.fromString(dados.getString("sessaoId")).toString(),
            OffsetDateTime.parse(dados.getString("expiraEm")).toInstant(), cookie)
    }
}

