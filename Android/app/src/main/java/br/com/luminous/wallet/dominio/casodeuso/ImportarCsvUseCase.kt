package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

data class TabelaCsv(val cabecalhos: List<String>, val linhas: List<List<String>>)
data class MapeamentoCsv(
    val data: Int, val valor: Int, val tipo: Int? = null, val descricao: Int? = null,
    val categoria: Int? = null, val situacao: Int? = null
)
data class LinhaCsv(
    val numero: Int,
    val data: LocalDate,
    val valor: Long,
    val tipo: TipoLancamento,
    val situacao: StatusLancamento,
    val descricao: String?,
    val categoriaId: String?,
    val categoriaNome: String?,
    val duplicada: Boolean
)
data class PreviaCsv(val linhas: List<LinhaCsv>, val erros: List<String>)

class ImportarCsvUseCase(
    private val contas: ContaRepositorio,
    private val categorias: CategoriaRepositorio,
    private val lancamentos: LancamentoRepositorio,
    private val registrar: RegistrarLancamentoUseCase,
    private val transacao: Transacao
) {
    fun ler(texto: String): TabelaCsv {
        val limpo = texto.removePrefix("\uFEFF")
        val opcoes = listOf(';', ',', '\t').mapNotNull { separador ->
            runCatching { separar(limpo, separador) }.getOrNull()
        }
        val registros = opcoes.filter { (it.firstOrNull()?.size ?: 0) in 2..64 }
            .maxByOrNull { it.first().size } ?: error("CSV inválido. Use cabeçalho e colunas separadas por vírgula, ponto e vírgula ou tabulação.")
        val cabecalhos = registros.first().map(String::trim)
        require(cabecalhos.none { it.isEmpty() }) { "Cada coluna precisa ter um nome no cabeçalho." }
        require(registros.size in 2..5001) { "Inclua de 1 a 5.000 registros no arquivo." }
        return TabelaCsv(cabecalhos, registros.drop(1))
    }

    suspend fun previa(tabela: TabelaCsv, mapa: MapeamentoCsv, contaId: String): PreviaCsv {
        require(contas.obterPorId(contaId)?.arquivada == false) { "Selecione uma conta ativa." }
        val colunas = listOfNotNull(mapa.data, mapa.valor, mapa.tipo, mapa.descricao, mapa.categoria, mapa.situacao)
        require(colunas.all { it in tabela.cabecalhos.indices } && colunas.toSet().size == colunas.size) {
            "Associe cada campo a uma coluna diferente."
        }
        val ativas = categorias.obterTodas()
        val existentes = lancamentos.obterPorConta(contaId, incluirExcluidos = true)
            .filter { it.contaId == contaId && it.cartaoId == null }
            .mapTo(mutableSetOf()) {
                chave(contaId, it.tipo, it.valor, it.data, it.descricao, it.categoriaId)
            }
        val validas = mutableListOf<LinhaCsv>()
        val erros = mutableListOf<String>()
        tabela.linhas.forEachIndexed { indice, linha ->
            val numero = indice + 2
            try {
                require(linha.size == tabela.cabecalhos.size) { "Quantidade de colunas diferente do cabeçalho." }
                fun lerCampo(posicao: Int?) = posicao?.let { linha[it].trim().ifEmpty { null } }
                val textoData = requireNotNull(lerCampo(mapa.data)) { "Data obrigatória." }
                val data = runCatching { DataUtils.parseData(textoData) }.getOrElse { LocalDate.parse(textoData) }
                val assinado = valorEmCentavos(requireNotNull(lerCampo(mapa.valor)) { "Valor obrigatório." })
                val tipo = when (lerCampo(mapa.tipo)?.uppercase(Locale.ROOT)) {
                    "RECEITA", "CRÉDITO", "CREDITO" -> TipoLancamento.RECEITA
                    "DESPESA", "DÉBITO", "DEBITO" -> TipoLancamento.DESPESA
                    null -> if (assinado < 0) TipoLancamento.DESPESA else TipoLancamento.RECEITA
                    else -> error("Tipo inválido. Importe apenas receitas e despesas.")
                }
                require(assinado != 0L && assinado != Long.MIN_VALUE && !(assinado < 0 && tipo == TipoLancamento.RECEITA)) {
                    "Valor inválido para o tipo informado."
                }
                val situacao = when (lerCampo(mapa.situacao)?.uppercase(Locale.ROOT)) {
                    "PREVISTO" -> StatusLancamento.PREVISTO
                    "EFETIVADO" -> StatusLancamento.EFETIVADO
                    null -> if (data > LocalDate.now()) StatusLancamento.PREVISTO else StatusLancamento.EFETIVADO
                    else -> error("Situação inválida.")
                }
                require(situacao != StatusLancamento.EFETIVADO || data <= LocalDate.now()) { "Data futura exige situação prevista." }
                val tipoCategoria = if (tipo == TipoLancamento.RECEITA) TipoCategoria.RECEITA else TipoCategoria.DESPESA
                val categoria = lerCampo(mapa.categoria)?.let { nome ->
                    ativas.singleOrNull { it.tipo == tipoCategoria && it.nome.equals(nome, true) && !it.nome.equals("Ajuste de saldo", true) }
                        ?: error("Categoria ativa não encontrada para este tipo.")
                }
                val valor = kotlin.math.abs(assinado)
                val descricao = lerCampo(mapa.descricao)
                val duplicada = !existentes.add(chave(contaId, tipo, valor, data, descricao, categoria?.id))
                validas += LinhaCsv(numero, data, valor, tipo, situacao, descricao, categoria?.id, categoria?.nome, duplicada)
            } catch (e: java.time.DateTimeException) {
                erros += "Registro $numero · Data inválida. Use DD/MM/AAAA ou AAAA-MM-DD."
            } catch (e: ArithmeticException) {
                erros += "Registro $numero · Valor fora do intervalo suportado."
            } catch (e: IllegalArgumentException) {
                erros += "Registro $numero · ${e.message}"
            } catch (e: IllegalStateException) {
                erros += "Registro $numero · ${e.message}"
            }
        }
        return PreviaCsv(validas, erros)
    }

    suspend fun importar(
        tabela: TabelaCsv,
        mapa: MapeamentoCsv,
        contaId: String,
        previaConfirmada: PreviaCsv,
        duplicatasConfirmadas: Set<Int>,
        chaveImportacao: String
    ): Int = transacao.executar {
        require(previaConfirmada.erros.isEmpty()) { "Corrija os registros inválidos antes de importar." }
        val suspeitas = previaConfirmada.linhas.filter { it.duplicada }.map { it.numero }.toSet()
        require(duplicatasConfirmadas.all { it in suspeitas }) { "Revise a seleção de duplicatas." }
        val atuais = previa(tabela, mapa, contaId)
        require(atuais.erros.isEmpty()) { "O arquivo ou o mapeamento mudou. Revise a importação." }
        val porNumero = atuais.linhas.associateBy { it.numero }
        var salvos = 0
        for (linha in previaConfirmada.linhas) {
            if (linha.duplicada && linha.numero !in duplicatasConfirmadas) continue
            val id = "csv:$chaveImportacao:${linha.numero}"
            if (lancamentos.obterPorChaveIdempotencia(id) != null) continue
            val atual = porNumero[linha.numero]
            require(atual != null && atual.copy(duplicada = linha.duplicada) == linha &&
                (!atual.duplicada || linha.duplicada)) {
                "Os lançamentos mudaram desde a prévia. Revise as possíveis duplicatas novamente."
            }
            registrar.executar(linha.tipo, linha.valor, linha.data, linha.situacao, contaId = contaId,
                categoriaId = linha.categoriaId, descricao = linha.descricao, chaveIdempotencia = id).getOrThrow()
            salvos++
        }
        salvos
    }

    private fun chave(conta: String, tipo: TipoLancamento, valor: Long, data: LocalDate, descricao: String?, categoria: String?): String {
        val campos = listOf(conta, tipo.name, valor.toString(), data.toString(), descricao.orEmpty().trim(), categoria.orEmpty())
        val bytes = campos.joinToString("") { "${it.length}:$it" }.toByteArray(Charsets.UTF_8)
        return "csv:" + MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun valorEmCentavos(texto: String): Long {
        val valor = texto.replace("R$", "").replace(Regex("[\\s\\u00A0\\u202F]"), "")
        val normalizado = when {
            valor.matches(Regex("[+-]?[0-9]+([.,][0-9]{1,2})?")) -> valor.replace(',', '.')
            valor.matches(Regex("[+-]?[0-9]{1,3}(\\.[0-9]{3})+(,[0-9]{1,2})?")) -> valor.replace(".", "").replace(',', '.')
            else -> throw IllegalArgumentException("Valor monetário inválido.")
        }
        return BigDecimal(normalizado).movePointRight(2).longValueExact()
    }

    private fun separar(texto: String, separador: Char): List<List<String>> {
        val registros = mutableListOf<List<String>>()
        val linha = mutableListOf<String>()
        val campo = StringBuilder()
        var aspas = false
        var fechado = false
        var i = 0
        fun fecharCampo() {
            linha.add(campo.toString())
            campo.clear()
            fechado = false
        }
        fun fecharLinha() {
            fecharCampo()
            if (linha.any { it.isNotBlank() }) registros.add(linha.toList())
            linha.clear()
        }
        while (i < texto.length) {
            val c = texto[i++]
            if (aspas) {
                if (c != '"') campo.append(c)
                else if (texto.getOrNull(i) == '"') {
                    campo.append('"')
                    i++
                } else {
                    aspas = false
                    fechado = true
                }
            } else when (c) {
                separador -> fecharCampo()
                '\n' -> fecharLinha()
                '\r' -> {
                    if (texto.getOrNull(i) == '\n') i++
                    fecharLinha()
                }
                '"' -> {
                    require(campo.isEmpty() && !fechado)
                    aspas = true
                }
                else -> {
                    require(!fechado)
                    campo.append(c)
                }
            }
            require(registros.size <= 5001 && linha.size <= 64)
        }
        require(!aspas)
        fecharLinha()
        return registros
    }
}
