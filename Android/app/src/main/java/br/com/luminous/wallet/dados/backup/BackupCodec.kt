package br.com.luminous.wallet.dados.backup

import br.com.luminous.wallet.dados.mapeador.*
import br.com.luminous.wallet.dominio.modelo.*
import com.google.gson.*
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

data class ManifestoBackup(
    val versaoEsquema: Int = 3,
    val geradoEm: String = Instant.now().toString(),
    val criptografado: Boolean = false,
    val checksum: String,
    val perfilPessoal: String? = null
)

data class PacoteBackup(val manifesto: ManifestoBackup, val dadosJson: String)

/** Serializa java.time sem reflexão nas classes internas do JDK. */
object BackupCodec {
    private fun <T> adaptador(converter: (String) -> T) = object : JsonSerializer<T>, JsonDeserializer<T> {
        override fun serialize(src: T, tipo: java.lang.reflect.Type, contexto: JsonSerializationContext): JsonElement = JsonPrimitive(src.toString())
        override fun deserialize(json: JsonElement, tipo: java.lang.reflect.Type, contexto: JsonDeserializationContext): T = converter(json.asString)
    }

    val gson: Gson = GsonBuilder()
        .registerTypeAdapter(LocalDate::class.java, adaptador(LocalDate::parse))
        .registerTypeAdapter(YearMonth::class.java, adaptador(YearMonth::parse))
        .registerTypeAdapter(Instant::class.java, adaptador(Instant::parse))
        .create()

    private fun checksum(texto: String): String = MessageDigest.getInstance("SHA-256")
        .digest(texto.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    fun codificar(dados: DadosTabelas, perfilPessoal: String? = null): String {
        val json = gson.toJson(dados)
        return gson.toJson(PacoteBackup(ManifestoBackup(checksum = checksum(json), perfilPessoal = perfilPessoal), json))
    }

    fun decodificar(conteudo: String, perfilPessoal: String? = null): DadosTabelas {
        val raiz = JsonParser.parseString(conteudo).asJsonObject
        val manifesto = raiz.getAsJsonObject("manifesto") ?: error("Manifesto ausente.")
        val versao = manifesto.get("versaoEsquema")?.asInt
        require(versao == 2 || versao == 3) { "Versão de backup incompatível." }
        if (versao == 3 && perfilPessoal != null) {
            require(manifesto.get("perfilPessoal")?.asString == perfilPessoal) { "Backup pessoal de outro perfil ou sem identificação." }
        }
        require(manifesto.get("criptografado")?.asBoolean == false) { "Backup criptografado não suportado nesta versão." }
        Instant.parse(manifesto.get("geradoEm").asString)
        val json = raiz.get("dadosJson").asString
        require(checksum(json) == manifesto.get("checksum").asString) { "Arquivo corrompido: falha na verificação de checksum." }
        val tabelas = JsonParser.parseString(json).asJsonObject
        val campos = mapOf(
            "contas" to "nome tipo saldoInicial arquivada",
            "categorias" to "nome tipo arquivada",
            "lancamentos" to "tipo valor data situacao excluido",
            "cartoes" to "nome limite diaFechamento diaVencimento arquivado",
            "faturas" to "cartaoId mesReferencia dataFechamento dataVencimento status",
            "planosParcelas" to "valorTotal quantidadeParcelas dataPrimeiraParcela",
            "recorrencias" to "descricao tipo valor frequencia dataInicio ativa",
            "orcamentos" to "mesReferencia categoriaId limite",
            "metas" to "nome valorAlvo arquivada",
            "aportesMeta" to "metaId valor data",
            "auditoria" to "entidade entidadeId operacao instante",
            "backupsMetadados" to "versaoEsquema instante checksum criptografado"
        )
        campos.forEach { (tabela, obrigatorios) ->
            val lista = tabelas.get(tabela)
            require(lista != null && lista.isJsonArray) { "Tabela ausente ou inválida: $tabela." }
            val ids = mutableSetOf<String>()
            lista.asJsonArray.forEach { registro ->
                val objeto = registro.asJsonObject
                ("id proprietarioId $obrigatorios").split(' ').forEach { campo ->
                    require(objeto.has(campo) && !objeto.get(campo).isJsonNull) { "Campo ausente: $tabela.$campo." }
                }
                require(ids.add(objeto.get("id").asString)) { "Identificador duplicado em $tabela." }
                require(objeto.get("id").asString.isNotBlank() && objeto.get("proprietarioId").asString.isNotBlank()) { "Identificador vazio." }
            }
        }
        val dados = gson.fromJson(json, DadosTabelas::class.java)
        val idsAjuste = dados.categorias.filter { it.nome.equals("Ajuste de saldo", true) }.map { it.id }.toSet()
        return dados.copy(lancamentos = dados.lancamentos.map {
            if (it.descricao == "Ajuste de saldo manual" && it.contaId != null && it.cartaoId == null &&
                it.tipo in setOf(TipoLancamento.RECEITA, TipoLancamento.DESPESA) && it.categoriaId in idsAjuste) {
                it.copy(ajusteSaldo = true)
            } else it
        }).also { validar(it) }
    }

    private fun validar(d: DadosTabelas) {
        val contas = d.contas.associate { it.id to it.proprietarioId }
        val categorias = d.categorias.associate { it.id to it.proprietarioId }
        val cartoes = d.cartoes.associate { it.id to it.proprietarioId }
        val faturas = d.faturas.associateBy { it.id }
        val donosFaturas = d.faturas.associate { it.id to it.proprietarioId }
        val planos = d.planosParcelas.associate { it.id to it.proprietarioId }
        val recorrencias = d.recorrencias.associate { it.id to it.proprietarioId }
        val metas = d.metas.associate { it.id to it.proprietarioId }
        val lancamentos = d.lancamentos.associate { it.id to it.proprietarioId }
        val itensPorId = d.lancamentos.associateBy { it.id }
        val eventos = d.lancamentos.filter { !it.excluido && it.vinculoId != null }.groupBy { it.vinculoId }
        fun referencia(id: String?, donos: Map<String, String>, proprietarioId: String) {
            require(id == null || donos[id] == proprietarioId) { "Referência ausente ou de outro perfil no backup." }
        }
        d.contas.forEach { require(it.nome.isNotBlank()); it.paraDominio() }
        d.categorias.forEach { require(it.nome.isNotBlank()); it.paraDominio() }
        d.cartoes.forEach {
            require(it.nome.isNotBlank() && it.limite > 0 && it.diaFechamento in 1..31 && it.diaVencimento in 1..31)
            referencia(it.contaPagamentoPadraoId, contas, it.proprietarioId)
        }
        d.faturas.forEach { require(cartoes[it.cartaoId] == it.proprietarioId && it.dataVencimento >= it.dataFechamento); it.paraDominio() }
        d.planosParcelas.forEach {
            require(it.quantidadeParcelas >= 2 && it.valorTotal >= it.quantidadeParcelas)
            referencia(it.contaId, contas, it.proprietarioId); referencia(it.cartaoId, cartoes, it.proprietarioId); referencia(it.categoriaId, categorias, it.proprietarioId)
        }
        d.recorrencias.forEach {
            require(it.valor > 0 && (it.dataFim == null || it.dataFim >= it.dataInicio))
            referencia(it.contaId, contas, it.proprietarioId); referencia(it.cartaoId, cartoes, it.proprietarioId); referencia(it.categoriaId, categorias, it.proprietarioId)
            it.paraDominio()
        }
        d.lancamentos.forEach {
            it.paraDominio()
            referencia(it.contaId, contas, it.proprietarioId); referencia(it.contaDestinoId, contas, it.proprietarioId); referencia(it.cartaoId, cartoes, it.proprietarioId)
            referencia(it.faturaId, donosFaturas, it.proprietarioId); referencia(it.planoParcelasId, planos, it.proprietarioId); referencia(it.recorrenciaId, recorrencias, it.proprietarioId); referencia(it.categoriaId, categorias, it.proprietarioId)
            require(it.faturaId == null || faturas[it.faturaId]?.cartaoId == it.cartaoId) { "Cartão da fatura inconsistente." }
            referencia(it.vinculoId, lancamentos, it.proprietarioId)
            val origem = it.vinculoId?.let(itensPorId::get)
            when (it.tipo) {
                TipoLancamento.RECEITA -> require(it.contaId != null && it.cartaoId == null)
                TipoLancamento.DESPESA -> require((it.contaId == null) != (it.cartaoId == null))
                TipoLancamento.TRANSFERENCIA -> require(it.contaId != null && it.contaDestinoId != null && it.contaId != it.contaDestinoId && it.cartaoId == null)
                TipoLancamento.PAGAMENTO_FATURA -> require(it.contaId != null && it.cartaoId != null && it.faturaId != null)
                TipoLancamento.PAGAMENTO_COMPROMISSO -> require(origem != null && origem.tipo == TipoLancamento.DESPESA &&
                    origem.cartaoId == null && origem.situacao == StatusLancamento.PREVISTO &&
                    it.faturaId == null && it.situacao == StatusLancamento.EFETIVADO)
                TipoLancamento.ESTORNO_CARTAO, TipoLancamento.AJUSTE_CARTAO ->
                    require(origem != null && !origem.excluido && origem.tipo == TipoLancamento.DESPESA &&
                        origem.faturaId == it.faturaId && it.situacao == StatusLancamento.EFETIVADO)
            }
            val vinculados = eventos[it.id].orEmpty()
            require(vinculados.filter { e -> e.tipo == TipoLancamento.PAGAMENTO_COMPROMISSO }.sumOf { e -> e.valor } <= it.valor)
            val acrescimos = vinculados.filter { e -> e.tipo == TipoLancamento.AJUSTE_CARTAO }.sumOf { e -> e.valor }
            require(vinculados.filter { e -> e.tipo == TipoLancamento.ESTORNO_CARTAO }.sumOf { e -> e.valor } <= Math.addExact(it.valor, acrescimos))
            require(it.cartaoId == null || it.faturaId != null) { "Lançamento no cartão sem fatura." }
        }
        d.orcamentos.forEach { require(categorias[it.categoriaId] == it.proprietarioId && it.limite > 0) }
        d.metas.forEach { require(it.nome.isNotBlank() && it.valorAlvo > 0) }
        d.aportesMeta.forEach {
            require(metas[it.metaId] == it.proprietarioId && it.valor > 0)
            referencia(it.lancamentoOrigemId, lancamentos, it.proprietarioId)
            referencia(it.contaReservaId, contas, it.proprietarioId)
            if (it.contaReservaId != null && it.lancamentoOrigemId != null) {
                val origem = itensPorId[it.lancamentoOrigemId]
                require(origem?.tipo == TipoLancamento.TRANSFERENCIA && !origem.excluido &&
                    origem.situacao == StatusLancamento.EFETIVADO && origem.valor == it.valor &&
                    origem.contaDestinoId == it.contaReservaId) { "Aporte com transferência inconsistente." }
            }
        }
        d.auditoria.forEach { it.paraDominio() }
        d.faturas.forEach { f ->
            val ativos = d.lancamentos.filter { it.faturaId == f.id && !it.excluido }
            val total = ativos.filter { it.tipo in setOf(TipoLancamento.DESPESA, TipoLancamento.AJUSTE_CARTAO) }.sumOf { it.valor }
            val pago = ativos.filter { it.tipo == TipoLancamento.PAGAMENTO_FATURA && it.situacao == StatusLancamento.EFETIVADO }.sumOf { it.valor }
            require(pago <= total) { "Pagamento superior ao total da fatura." }
        }
    }
}
