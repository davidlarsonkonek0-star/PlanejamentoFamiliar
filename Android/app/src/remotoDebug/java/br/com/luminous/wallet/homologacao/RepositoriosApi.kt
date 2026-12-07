package br.com.luminous.wallet.homologacao

import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

internal data class ContaApi(val id: String, val nome: String, val moeda: String, val saldoCentavos: Long,
    val arquivada: Boolean, val revision: Long)

internal class ContasRemotasRepositorio(private val http: ApiHttp) {
    fun listar(sessao: SessaoApi): List<ContaApi> = buildList {
        var offset: Int? = 0
        while (offset != null) {
            val pagina = http.get("/me/contas?offset=$offset&limit=100", sessao.cookie).corpo
            val itens = pagina.getJSONArray("itens")
            for (indice in 0 until itens.length()) {
                val conta = itens.getJSONObject(indice)
                add(ContaApi(conta.getString("id"), conta.getString("nome"), conta.getString("moeda"),
                    conta.getString("saldoCentavos").toLong(), conta.getBoolean("arquivada"), conta.getLong("revision")))
            }
            val proximo = if (pagina.isNull("proximoOffset")) null else pagina.getInt("proximoOffset")
            if (proximo != null && proximo <= offset) throw FalhaApi("A paginação retornada pela API é inválida.")
            offset = proximo
        }
    }
}

internal data class ComandoApi(val chave: String, val corpo: String, val estado: EstadoComando = EstadoComando.PENDENTE)
internal enum class EstadoComando { PENDENTE, CONFIRMADO, REJEITADO }
internal enum class NaturezaApi { DESPESA, RECEITA }

internal class LancamentosRemotosRepositorio(private val http: ApiHttp, private val sessoes: SessaoRemotaRepositorio,
    private val cofre: CofreHomologacao) {

    fun ultimo(sessao: SessaoApi): ComandoApi? = cofre.ler("comando-${sessao.identidadeId}")?.let {
        ComandoApi(it.getString("chave"), it.getString("corpo"), EstadoComando.valueOf(it.getString("estado")))
    }

    fun preparar(sessao: SessaoApi, conta: ContaApi, natureza: NaturezaApi, centavos: Long,
        competencia: LocalDate, efetivacao: LocalDate, observacao: String?): ComandoApi = cofre.atomico {
        check(ultimo(sessao)?.estado != EstadoComando.PENDENTE) { "Resolva o lançamento pendente antes de iniciar outro." }
        val corpo = JSONObject().put("contaId", conta.id).put("natureza", natureza.name)
            .put("valorCentavos", centavos.toString()).put("competencia", competencia.toString())
            .put("efetivacao", efetivacao.toString()).put("expectedRevision", conta.revision)
        observacao?.let { corpo.put("observacao", it) }
        ComandoApi(UUID.randomUUID().toString(), corpo.toString()).also { guardar(sessao, it) }
    }

    fun enviar(sessao: SessaoApi, comando: ComandoApi): String {
        val atual = ultimo(sessao)
        require(atual?.chave == comando.chave && atual.corpo == comando.corpo && atual.estado != EstadoComando.REJEITADO) {
            "O comando não está disponível para esta identidade."
        }
        val csrf = sessoes.csrf(sessao)
        val resposta = try {
            http.post("/me/lancamentos", comando.corpo, csrf, sessao.cookie, comando.chave).corpo
        } catch (erro: FalhaApi) {
            if (erro.rejeicaoDefinitiva) marcar(sessao, comando, EstadoComando.REJEITADO)
            throw erro
        }
        if (resposta.getString("idempotencyReceipt") != comando.chave || resposta.getString("syncState") != "CONFIRMADO") {
            throw FalhaApi("O servidor não confirmou o recibo desta operação.")
        }
        val id = resposta.getJSONObject("recurso").getString("id")
        marcar(sessao, comando, EstadoComando.CONFIRMADO)
        return id
    }

    private fun guardar(sessao: SessaoApi, comando: ComandoApi) {
        cofre.gravar("comando-${sessao.identidadeId}", JSONObject().put("chave", comando.chave)
            .put("corpo", comando.corpo).put("estado", comando.estado.name))
    }

    private fun marcar(sessao: SessaoApi, comando: ComandoApi, estado: EstadoComando): Unit = cofre.atomico {
        val atual = ultimo(sessao)
        if (atual?.chave == comando.chave && atual.estado == EstadoComando.PENDENTE) {
            guardar(sessao, comando.copy(estado = estado))
        }
    }
}
