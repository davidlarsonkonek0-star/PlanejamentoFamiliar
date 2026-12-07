package br.com.luminous.wallet.homologacao

import android.net.Uri
import org.json.JSONObject
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

internal data class FamiliaApi(val id: String, val nome: String, val papel: String) {
    val administra get() = papel == "RESPONSAVEL" || papel == "ADMINISTRADOR"
}
internal data class PedidoApi(val familiaId: String, val familia: String, val estado: String)
internal data class FamiliaDisponivel(val id: String, val apelido: String)
internal data class PaginaDescoberta(val familias: List<FamiliaDisponivel>, val proximoOffset: Int?)
internal data class CompromissoApi(val id: String, val nome: String, val aberto: Long, val vencimento: LocalDate, val revision: Long)
internal data class ReembolsoApi(val devido: Long)
internal data class CaixaCasaApi(val saldo: BigDecimal, val compromissosAbertos: BigDecimal, val reembolsosDevidos: BigDecimal)
internal data class ComandoFamilia(val caminho: String, val corpo: String, val chave: String)
internal data class ConviteFamilia(val codigoCompleto: String, val expiraEm: OffsetDateTime)
internal val FORMATO_CODIGO_FAMILIA = Regex(
    "(?i)[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}:[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}"
)

internal class FamiliasRemotasRepositorio(
    private val http: ApiHttp,
    private val sessoes: SessaoRemotaRepositorio,
    private val cofre: CofreHomologacao
) {
    fun listar(sessao: SessaoApi) = pagina(sessao, "/familias") { item ->
        val familia = item.getJSONObject("familia")
        FamiliaApi(uuid(familia.getString("id")), familia.getString("nome"), item.getString("papel"))
    }

    fun pedidos(sessao: SessaoApi) = pagina(sessao, "/me/solicitacoes-entrada") {
        PedidoApi(uuid(it.getString("familiaId")), it.getString("familiaNome"), it.getString("estado"))
    }

    fun encontrar(sessao: SessaoApi, busca: String, offset: Int): PaginaDescoberta {
        val pagina = http.get("/familias/descoberta?busca=${Uri.encode(busca)}&offset=$offset&limit=20", sessao.cookie).corpo
        val itens = pagina.getJSONArray("itens")
        val familias = List(itens.length()) { indice ->
            val item = itens.getJSONObject(indice)
            FamiliaDisponivel(uuid(item.getString("id")), item.getString("apelido"))
        }
        return PaginaDescoberta(familias, proximoOffset(pagina, offset))
    }

    fun compromissos(sessao: SessaoApi, familia: FamiliaApi) = pagina(sessao, "/familias/${familia.id}/compromissos") {
        CompromissoApi(uuid(it.getString("id")), it.getString("nome"), it.getString("abertoCentavos").toLong(),
            LocalDate.parse(it.getString("vencimento")), it.getLong("revision"))
    }

    fun reembolsos(sessao: SessaoApi, familia: FamiliaApi) = pagina(sessao, "/familias/${familia.id}/reembolsos") {
        ReembolsoApi(it.getString("devidoCentavos").toLong())
    }

    fun caixa(sessao: SessaoApi, familia: FamiliaApi): CaixaCasaApi {
        val caixa = http.get("/familias/${familia.id}/caixa", sessao.cookie).corpo
        return CaixaCasaApi(
            caixa.getString("saldoCentavos").toBigDecimal(),
            caixa.getString("compromissosAbertosCentavos").toBigDecimal(),
            caixa.getString("reembolsosDevidosCentavos").toBigDecimal()
        )
    }

    fun solicitar(sessao: SessaoApi, codigoCompartilhado: String) {
        val codigo = codigoCompartilhado.trim()
        if (!FORMATO_CODIGO_FAMILIA.matches(codigo)) {
            throw FalhaApi("Cole o código completo de entrada fornecido pelo administrador.")
        }
        val familia = uuid(codigo.substringBefore(':'))
        val corpo = JSONObject().put("codigo", uuid(codigo.substringAfter(':')))
        escrever(sessao, "/familias/$familia/solicitacoes-entrada", corpo)
    }

    fun sair(sessao: SessaoApi, familia: FamiliaApi) {
        val caminho = "/familias/${familia.id}"
        val vinculo = pagina(sessao, "$caminho/integrantes") { it }
            .firstOrNull { it.getString("identidadeId") == sessao.identidadeId }
            ?: throw FalhaApi("Seu vínculo com esta família já está inativo.")
        escrever(sessao, "$caminho/saida", JSONObject().put("expectedRevision", vinculo.getLong("revision")))
    }

    fun emitirConvite(sessao: SessaoApi, familia: FamiliaApi): ConviteFamilia {
        val codigo = UUID.randomUUID().toString()
        val resposta = escrever(sessao, "/familias/${familia.id}/codigos-entrada", JSONObject().put("codigo", codigo))
        return convite(familia.id, codigo, resposta)
    }

    fun criarConta(sessao: SessaoApi, nome: String) = escrever(sessao, "/me/contas",
        JSONObject().put("nome", nome).put("tipo", "CORRENTE").put("saldoInicialCentavos", "0"))

    fun solicitarDireto(sessao: SessaoApi, familia: FamiliaDisponivel) =
        escrever(sessao, "/familias/${familia.id}/solicitacoes-entrada/diretas", JSONObject())

    fun pagar(sessao: SessaoApi, familia: FamiliaApi, compromisso: CompromissoApi, conta: ContaApi,
        valor: Long, reembolsavel: Boolean, data: LocalDate) {
        escrever(sessao, "/familias/${familia.id}/pagamentos", JSONObject().put("contaId", conta.id)
            .put("compromissoId", compromisso.id).put("classificacao", if (reembolsavel) "REEMBOLSAVEL" else "CONTRIBUICAO")
            .put("valorCentavos", valor.toString()).put("data", data.toString())
            .put("expectedRevision", compromisso.revision).put("contaRevision", conta.revision))
    }

    fun pendente(sessao: SessaoApi): ComandoFamilia? = cofre.ler(escopo(sessao))?.let {
        ComandoFamilia(it.getString("caminho"), it.getString("corpo"), it.getString("chave"))
    }

    fun reenviar(sessao: SessaoApi): ConviteFamilia? {
        val comando = pendente(sessao) ?: throw FalhaApi("Nenhuma operação pendente.")
        val resposta = enviar(sessao, comando)
        return if (comando.caminho.endsWith("/codigos-entrada")) {
            val familia = comando.caminho.substringBeforeLast('/').substringAfterLast('/')
            convite(familia, JSONObject(comando.corpo).getString("codigo"), resposta)
        } else null
    }

    private fun convite(familia: String, codigo: String, resposta: JSONObject) = ConviteFamilia(
        "$familia:$codigo", OffsetDateTime.parse(resposta.getJSONObject("recurso").getString("expiraEm"))
    )

    private fun escrever(sessao: SessaoApi, caminho: String, dados: JSONObject): JSONObject {
        val comando = cofre.atomico {
            if (pendente(sessao) != null) throw FalhaApi("Resolva a operação pendente antes de iniciar outra.")
            ComandoFamilia(caminho, dados.toString(), UUID.randomUUID().toString()).also {
                cofre.gravar(escopo(sessao), JSONObject().put("caminho", it.caminho).put("corpo", it.corpo).put("chave", it.chave))
            }
        }
        return enviar(sessao, comando)
    }

    private fun enviar(sessao: SessaoApi, comando: ComandoFamilia): JSONObject {
        val csrf = sessoes.csrf(sessao)
        val resposta = try {
            http.post(comando.caminho, comando.corpo, csrf, sessao.cookie, comando.chave).corpo
        } catch (erro: FalhaApi) {
            if (erro.rejeicaoDefinitiva || erro.codigo == "LIMITE_PEDIDOS_DIRETOS") concluir(sessao, comando)
            if (erro.status == 404 && comando.caminho.endsWith("/solicitacoes-entrada")) {
                throw FalhaApi("Código de entrada inválido ou expirado.", erro.status, erro.codigo, erro.correlacao)
            }
            if (erro.status == 404 && comando.caminho.endsWith("/solicitacoes-entrada/diretas")) {
                throw FalhaApi("Esta família não está disponível para pedidos diretos. Se você recebeu um código, use Pedir entrada com código.",
                    erro.status, erro.codigo, erro.correlacao)
            }
            throw erro
        }
        if (resposta.getString("idempotencyReceipt") != comando.chave || resposta.getString("syncState") != "CONFIRMADO") {
            throw FalhaApi("O servidor não confirmou o recibo desta operação.")
        }
        concluir(sessao, comando)
        return resposta
    }

    private fun concluir(sessao: SessaoApi, comando: ComandoFamilia): Unit = cofre.atomico {
        if (pendente(sessao) == comando) cofre.apagar(escopo(sessao))
    }

    private fun escopo(sessao: SessaoApi) = "familia-comando-${sessao.identidadeId}"
    private fun uuid(valor: String) = UUID.fromString(valor).toString()

    private fun <T> pagina(sessao: SessaoApi, caminho: String, mapear: (JSONObject) -> T): List<T> = buildList {
        var offset: Int? = 0
        while (offset != null) {
            val pagina = http.get("$caminho?offset=$offset&limit=100", sessao.cookie).corpo
            val itens = pagina.getJSONArray("itens")
            for (indice in 0 until itens.length()) add(mapear(itens.getJSONObject(indice)))
            offset = proximoOffset(pagina, offset)
        }
    }

    private fun proximoOffset(pagina: JSONObject, offset: Int): Int? =
        if (pagina.isNull("proximoOffset")) null else pagina.getInt("proximoOffset").also {
            if (it <= offset) throw FalhaApi("A paginação retornada pela API é inválida.")
        }
}
