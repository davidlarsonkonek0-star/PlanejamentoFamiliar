package br.com.luminous.wallet.homologacao

import android.util.Base64
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpCookie
import java.net.Proxy
import java.net.SocketTimeoutException
import java.net.URI
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.net.HttpURLConnection
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.TrustManagerFactory

internal const val COOKIE_CSRF = "__Host-luminous-csrf"
internal const val COOKIE_SESSAO = "__Host-luminous-session"

internal class FalhaApi(
    mensagem: String,
    val status: Int? = null,
    val codigo: String? = null,
    val correlacao: String? = null,
    causa: Throwable? = null
) : Exception(mensagem, causa) {
    val rejeicaoDefinitiva: Boolean
        get() = status != null && status in 400..499 && status !in setOf(401, 408, 429) && codigo != "CSRF_INVALIDO"
}

internal class ApiHttp(url: String, certificado: String = "") {
    private val raiz = URI(url).also {
        // HTTP só é aceito para a API local de desenvolvimento (Docker no PC, visto pelo emulador em 10.0.2.2).
        require((it.scheme == "https" || it.scheme == "http" && it.host in HOSTS_LOCAIS) && it.host != null && it.userInfo == null &&
            it.query == null && it.fragment == null && it.path in setOf("", "/")) {
            "Informe a origem HTTPS da API de homologação."
        }
    }
    /** API Luminous do PlanejamentoFamiliar: HTTP local + JWT (Authorization: Bearer) em vez de cookie e CSRF. */
    val jwt = raiz.scheme == "http"
    val origem = "${raiz.scheme}://${raiz.host.lowercase()}:${if (raiz.port == -1) (if (jwt) 80 else 443) else raiz.port}"
    private val localhost = raiz.host == "localhost" || jwt
    private val tlsLocal = certificado.takeIf { it.isNotBlank() }?.let {
        require(localhost || ipv4Privado(raiz.host)) {
            "O certificado de homologação exige localhost ou um endereço IPv4 de rede privada."
        }
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(Base64.decode(it, Base64.DEFAULT).inputStream())
        val confianca = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
            load(null)
            setCertificateEntry("api-homologacao", cert)
        }
        val gerenciador = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        gerenciador.init(confianca)
        SSLContext.getInstance("TLS").apply { init(null, gerenciador.trustManagers, null) }.socketFactory
    }

    data class Resposta(val corpo: JSONObject, val cookies: Map<String, String>)

    fun get(caminho: String, sessao: String? = null) = executar(caminho, sessao = sessao)

    fun post(caminho: String, corpo: String?, csrf: Csrf, sessao: String? = null, chave: String? = null) =
        executar(caminho, "POST", corpo, sessao, csrf, chave)

    fun put(caminho: String, corpo: String, csrf: Csrf, sessao: String) =
        executar(caminho, "PUT", corpo, sessao, csrf)

    private fun executar(
        caminho: String, metodo: String = "GET", corpo: String? = null, sessao: String? = null,
        csrf: Csrf? = null, chave: String? = null
    ): Resposta {
        require(caminho.startsWith('/'))
        val destino = URI.create("$origem/api/v1$caminho").toURL()
        val conexao = (if (localhost || tlsLocal != null) destino.openConnection(Proxy.NO_PROXY) else destino.openConnection()) as HttpURLConnection
        try {
            tlsLocal?.let { (conexao as? HttpsURLConnection)?.sslSocketFactory = it }
            conexao.requestMethod = metodo
            conexao.instanceFollowRedirects = false
            conexao.connectTimeout = 5_000
            conexao.readTimeout = 8_000
            conexao.useCaches = false
            conexao.setRequestProperty("Accept", "application/json")
            if (jwt) {
                sessao?.let { conexao.setRequestProperty("Authorization", "Bearer $it") }
            } else {
                val cookies = listOfNotNull(sessao?.let { "$COOKIE_SESSAO=$it" }, csrf?.let { "$COOKIE_CSRF=${it.cookie}" })
                if (cookies.isNotEmpty()) conexao.setRequestProperty("Cookie", cookies.joinToString("; "))
                csrf?.let { conexao.setRequestProperty("X-CSRF-Token", it.token) }
            }
            chave?.let { conexao.setRequestProperty("Idempotency-Key", it) }
            if (corpo != null) {
                val bytes = corpo.toByteArray(Charsets.UTF_8)
                conexao.doOutput = true
                conexao.setFixedLengthStreamingMode(bytes.size)
                conexao.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conexao.outputStream.use { it.write(bytes) }
            }
            val status = conexao.responseCode
            val correlacao = conexao.getHeaderField("X-Correlation-Id")
            if (status !in 200..299) {
                val erro = conexao.errorStream?.bufferedReader()?.use { it.readText() }?.let {
                    try { JSONObject(it) } catch (_: JSONException) { null }
                }
                val mensagem = when (status) {
                    401 -> if (erro?.optString("code") == "CREDENCIAIS_INVALIDAS") "Credenciais inválidas." else "Sessão encerrada. Entre novamente."
                    403 -> "A API recusou o acesso a este recurso."
                    429 -> if (erro?.optString("code") == "LIMITE_PEDIDOS_DIRETOS")
                        "Limite de pedidos diretos atingido. Tente novamente mais tarde."
                    else "Limite de tentativas atingido. Aguarde e tente novamente."
                    in 500..599 -> "Serviço de homologação indisponível (HTTP $status)."
                    else -> erro?.optString("message")?.takeIf(String::isNotBlank)
                        ?: erro?.optString("erro")?.takeIf(String::isNotBlank) ?: "A API retornou HTTP $status."
                }
                throw FalhaApi(mensagem, status, erro?.optString("code"), correlacao)
            }
            val resposta = if (status == 204) JSONObject() else conexao.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            val recebidos = conexao.headerFields.entries.filter { it.key.equals("Set-Cookie", ignoreCase = true) }
                .flatMap { it.value }.flatMap(HttpCookie::parse)
                .filter { it.name in setOf(COOKIE_CSRF, COOKIE_SESSAO) && it.secure && it.path == "/" &&
                    it.domain == null && !it.hasExpired() && it.value.matches(Regex("[A-Za-z0-9_-]+")) }
                .associate { it.name to it.value }
            return Resposta(resposta, recebidos)
        } catch (erro: SocketTimeoutException) {
            throw FalhaApi("A API demorou para responder.", causa = erro)
        } catch (erro: SSLException) {
            throw FalhaApi("Falha na conexão TLS. Confira o certificado e a URL de homologação.", causa = erro)
        } catch (erro: IOException) {
            throw FalhaApi("Não foi possível conectar à API de homologação.", causa = erro)
        } catch (erro: JSONException) {
            throw FalhaApi("A API retornou uma resposta incompatível com o contrato.", causa = erro)
        } finally {
            conexao.disconnect()
        }
    }
}

private val HOSTS_LOCAIS = setOf("10.0.2.2", "localhost", "127.0.0.1")

private fun ipv4Privado(host: String): Boolean {
    val partes = host.split('.').map { it.toIntOrNull() ?: return false }
    if (partes.size != 4 || partes.any { it !in 0..255 }) return false
    return partes[0] == 10 || partes[0] == 172 && partes[1] in 16..31 || partes[0] == 192 && partes[1] == 168
}

internal data class Csrf(val token: String, val cookie: String)
