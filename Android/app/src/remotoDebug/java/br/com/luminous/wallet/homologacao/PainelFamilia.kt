package br.com.luminous.wallet.homologacao

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.text.InputFilter
import android.text.InputType
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.doOnLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import br.com.luminous.wallet.R
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class PainelFamilia(
    private val raiz: LinearLayout,
    private val familiasApi: FamiliasRemotasRepositorio,
    private val contasApi: ContasRemotasRepositorio,
    private val executar: (suspend () -> Unit) -> Unit,
    private val mensagem: (String) -> Unit,
    private val lerQr: ((String) -> Unit) -> Unit,
    private val selecionarFamilia: (String?) -> Unit = {}
) {
    private val contexto: Context get() = raiz.context
    private var pedidos = emptyList<PedidoApi>()
    private var familias = emptyList<FamiliaApi>()
    private var vinculosConsultados = false
    private var casa: Casa? = null
    private var rolarAteCasa = false
    private var pendente: ComandoFamilia? = null
    private var descoberta: Busca? = null
    private var formularioAtivo: AlertDialog? = null
    var familiaPreferida: String? = null
    var buscaParaRetomar: String? = null
        private set
    var pedidoParaRetomar = false
        private set
    val nomeAtivo get() = casa?.familia?.nome

    private data class Busca(val termo: String, val itens: List<FamiliaDisponivel>, val proximoOffset: Int?)

    private data class Casa(val familia: FamiliaApi, val contas: List<ContaApi>, val compromissos: List<CompromissoApi>,
        val reembolsos: List<ReembolsoApi>, val caixa: CaixaCasaApi?)

    data class Vinculos(val pedidos: List<PedidoApi>, val familias: List<FamiliaApi>)

    suspend fun consultarVinculos(sessao: SessaoApi) = withContext(Dispatchers.IO) {
        Vinculos(familiasApi.pedidos(sessao), familiasApi.listar(sessao))
    }

    fun podeAtualizarAutomaticamente() = descoberta == null && formularioAtivo?.isShowing != true

    fun aplicarVinculos(vinculos: Vinculos): Boolean {
        if (vinculosConsultados && vinculos.pedidos == pedidos && vinculos.familias == familias) return false
        vinculosConsultados = true
        pedidos = vinculos.pedidos
        familias = vinculos.familias
        casa = casa?.let { dados ->
            familias.find { it.id == dados.familia.id && it.papel == dados.familia.papel }
                ?.let { dados.copy(familia = it) }
        }
        if (familiaPreferida != null && familias.none { it.id == familiaPreferida }) {
            familiaPreferida = null
            selecionarFamilia(null)
        }
        return true
    }

    suspend fun atualizar(sessao: SessaoApi) {
        pendente = withContext(Dispatchers.IO) { familiasApi.pendente(sessao) }
        aplicarVinculos(consultarVinculos(sessao))
        val selecionada = familias.firstOrNull { it.id == (casa?.familia?.id ?: familiaPreferida) } ?: familias.singleOrNull()
        casa = null
        rolarAteCasa = false
        if (selecionada != null) abrir(sessao, selecionada)
    }

    private suspend fun abrir(sessao: SessaoApi, familia: FamiliaApi) {
        familiaPreferida = familia.id
        casa = null
        casa = withContext(Dispatchers.IO) {
            Casa(familia, contasApi.listar(sessao).filterNot { it.arquivada }, familiasApi.compromissos(sessao, familia),
                familiasApi.reembolsos(sessao, familia).filter { it.devido > 0 },
                if (familia.administra) familiasApi.caixa(sessao, familia) else null)
        }
        selecionarFamilia(familia.id)
    }

    fun limpar(preservarDestino: Boolean = false) {
        if (!preservarDestino) {
            familiaPreferida = null
            buscaParaRetomar = null
            pedidoParaRetomar = false
        }
        formularioAtivo?.dismiss()
        pedidos = emptyList()
        familias = emptyList()
        vinculosConsultados = false
        casa = null
        pendente = null
        descoberta = null
    }

    fun renderizar(sessao: SessaoApi?, ocupado: Boolean) {
        raiz.isVisible = sessao != null
        raiz.removeAllViews()
        if (sessao == null) return
        val novaOperacao = !ocupado && pendente == null
        if (pendente != null) {
            texto(contexto.getString(R.string.estado_aguardando_envio))
            botao("Reenviar operação pendente", !ocupado) {
                val caminho = pendente?.caminho
                executar {
                    var convite: ConviteFamilia? = null
                    enviar(sessao, "Operação confirmada pelo servidor.", aposConfirmar = {
                        if (caminho?.endsWith("/saida") == true) removerVinculo(caminho.substringBeforeLast('/').substringAfterLast('/'))
                    }) { convite = familiasApi.reenviar(sessao) }
                    convite?.let(::mostrarConvite)
                }
            }
        }
        descoberta?.let { busca ->
            mostrarDescoberta(sessao, busca, ocupado)
            return
        }
        botao(contexto.getString(R.string.familia_encontrar), !ocupado) { executar { encontrar(sessao, "") } }
        botao(contexto.getString(R.string.familia_pedir_com_codigo), novaOperacao) { abrirPedido(sessao) }
        botao("Atualizar famílias e pedidos", !ocupado) { executar { atualizar(sessao) } }
        if (pedidos.isNotEmpty()) texto("Pedidos de entrada", titulo = true)
        for (pedido in pedidos) {
            val estado = when (pedido.estado) {
                "PENDENTE" -> "Aguardando aprovação"
                "APROVADA" -> "Aprovado"
                "RECUSADA" -> "Recusado"
                else -> pedido.estado
            }
            texto("${pedido.familia} · $estado")
        }
        texto("Minhas famílias", titulo = true)
        when {
            !vinculosConsultados && ocupado -> texto(contexto.getString(R.string.familia_consultando))
            !vinculosConsultados -> texto(contexto.getString(R.string.familia_consulta_pendente))
            familias.isEmpty() -> texto(contexto.getString(R.string.familia_sem_vinculo))
            casa == null -> texto(contexto.getString(R.string.familia_selecione))
        }
        for (familia in familias) {
            botao("Abrir ${familia.nome}", !ocupado) {
                executar {
                    abrir(sessao, familia)
                    rolarAteCasa = true
                }
            }
        }
        val dados = casa ?: return
        val tituloCasa = texto("Família aberta · ${dados.familia.nome}", titulo = true)
        if (rolarAteCasa) {
            rolarAteCasa = false
            tituloCasa.doOnLayout {
                val area = Rect(0, 0, it.width, it.height + dp(64))
                it.requestRectangleOnScreen(area, false)
            }
        }
        dados.caixa?.let { caixa ->
            texto(contexto.getString(R.string.familia_caixa_resumo), titulo = true)
            texto(contexto.getString(R.string.familia_caixa_saldo, moeda(caixa.saldo)))
            texto(contexto.getString(R.string.familia_caixa_compromissos, moeda(caixa.compromissosAbertos)))
            texto(contexto.getString(R.string.familia_caixa_reembolsos, moeda(caixa.reembolsosDevidos)))
        }
        if (dados.familia.administra) {
            botao("Gerar QR de entrada", novaOperacao) { confirmarConvite(sessao, dados.familia) }
        }
        if (dados.familia.papel != "RESPONSAVEL") {
            botao("Sair desta família", novaOperacao) { confirmarSaida(sessao, dados.familia) }
        } else {
            texto("O responsável pode sair após transferir a responsabilidade.")
        }
        if (dados.contas.isEmpty()) {
            texto("Cadastre uma conta pessoal no servidor para registrar pagamentos da Casa.")
            botao("Criar conta pessoal remota", novaOperacao) {
                textoFormulario("Criar conta pessoal remota", "Nome da conta de teste", 100, "Criar conta") { nome ->
                    executar { enviar(sessao, "Conta remota criada com saldo inicial zero.") { familiasApi.criarConta(sessao, nome) } }
                }
            }
        }
        texto("Compromissos", titulo = true)
        if (dados.compromissos.isEmpty()) texto(contexto.getString(R.string.familia_sem_compromissos))
        for (compromisso in dados.compromissos) {
            val data = compromisso.vencimento.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            texto("${compromisso.nome} · Em aberto ${moeda(compromisso.aberto)} · Vencimento $data")
            if (compromisso.aberto > 0 && dados.contas.isNotEmpty()) {
                botao("Registrar pagamento de ${compromisso.nome}", novaOperacao) { pagamento(sessao, dados, compromisso) }
            }
        }
        if (dados.reembolsos.isNotEmpty()) {
            texto("Reembolsos autorizados", titulo = true)
            dados.reembolsos.forEach { texto("Valor a receber ${moeda(it.devido)}") }
        }
    }

    suspend fun encontrar(sessao: SessaoApi, termo: String = "", offset: Int = 0) {
        buscaParaRetomar = termo
        val pagina = withContext(Dispatchers.IO) { familiasApi.encontrar(sessao, termo, offset) }
        val anteriores = if (offset == 0) emptyList() else descoberta?.itens.orEmpty()
        descoberta = Busca(termo, (anteriores + pagina.familias).distinctBy { it.id }, pagina.proximoOffset)
    }

    private fun mostrarDescoberta(sessao: SessaoApi, busca: Busca, ocupado: Boolean) {
        botao("Voltar para famílias e pedidos", !ocupado) {
            descoberta = null
            buscaParaRetomar = null
            renderizar(sessao, ocupado = false)
        }
        texto("Encontrar família", titulo = true)
        val campo = EditText(contexto).apply {
            hint = "Nome da família"
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(60))
            setText(busca.termo)
        }
        raiz.addView(campo)
        botao("Buscar", !ocupado) {
            val termo = campo.text.toString().trim()
            val teclado = contexto.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            teclado?.hideSoftInputFromWindow(campo.windowToken, 0)
            executar { encontrar(sessao, termo) }
        }
        if (busca.itens.isEmpty()) texto(contexto.getString(R.string.familia_busca_vazia))
        val vinculadas = familias.mapTo(mutableSetOf()) { it.id }
        val emAnalise = pedidos.filter { it.estado == "PENDENTE" }.mapTo(mutableSetOf()) { it.familiaId }
        for (familia in busca.itens) {
            texto(familia.apelido, titulo = true)
            when (familia.id) {
                in vinculadas -> texto("Você já participa")
                in emAnalise -> texto("Aguardando aprovação")
                else -> raiz.addView(MaterialButton(contexto).apply {
                    text = "Pedir entrada"
                    contentDescription = "Pedir entrada em ${familia.apelido}"
                    isEnabled = !ocupado && pendente == null
                    setOnClickListener {
                        descoberta = null
                        buscaParaRetomar = null
                        executar {
                            enviar(sessao, "Pedido enviado para aprovação.") { familiasApi.solicitarDireto(sessao, familia) }
                        }
                    }
                })
            }
        }
        busca.proximoOffset?.let { offset ->
            botao("Mostrar mais famílias", !ocupado) { executar { encontrar(sessao, busca.termo, offset) } }
        }
        botao(contexto.getString(R.string.familia_pedir_com_codigo), !ocupado && pendente == null) { abrirPedido(sessao) }
    }

    fun abrirPedido(sessao: SessaoApi): Boolean {
        if (pendente != null) return false
        pedidoParaRetomar = true
        textoFormulario(contexto.getString(R.string.familia_pedir_com_codigo), "Código completo da família", 73,
            "Enviar pedido", R.string.familia_codigo_ajuda, usarQr = true, aoFechar = { pedidoParaRetomar = false }) { codigo ->
            executar {
                try { enviar(sessao, "Pedido enviado para aprovação.") { familiasApi.solicitar(sessao, codigo) } }
                catch (erro: FalhaApi) {
                    pedidoParaRetomar = erro.status == 401
                    throw erro
                }
            }
        }
        return true
    }

    private fun confirmarSaida(sessao: SessaoApi, familia: FamiliaApi) {
        val dialogo = MaterialAlertDialogBuilder(contexto)
            .setTitle("Sair de ${familia.nome}")
            .setMessage("Você perderá o acesso a esta família. Para voltar, envie um novo pedido de entrada.")
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton("Sair da família") { _, _ ->
                executar { enviar(sessao, "Você saiu de ${familia.nome}.", { removerVinculo(familia.id) }) {
                    familiasApi.sair(sessao, familia)
                } }
            }
            .show()
        acompanharFormulario(dialogo)
    }

    private fun confirmarConvite(sessao: SessaoApi, familia: FamiliaApi) {
        val dialogo = MaterialAlertDialogBuilder(contexto)
            .setTitle("Gerar QR de entrada")
            .setMessage("O convite para ${familia.nome} vale 48 horas e substitui o código anterior. Cada pedido precisa de aprovação.")
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton("Gerar QR") { _, _ ->
                executar {
                    val convite = try { withContext(Dispatchers.IO) { familiasApi.emitirConvite(sessao, familia) } }
                    finally { pendente = withContext(Dispatchers.IO) { familiasApi.pendente(sessao) } }
                    mostrarConvite(convite)
                }
            }.show()
        acompanharFormulario(dialogo)
    }

    private fun mostrarConvite(convite: ConviteFamilia) {
        val tamanho = 360
        val matriz = QRCodeWriter().encode(convite.codigoCompleto, BarcodeFormat.QR_CODE, tamanho, tamanho)
        val pixels = IntArray(tamanho * tamanho) { indice ->
            if (matriz[indice % tamanho, indice / tamanho]) Color.BLACK else Color.WHITE
        }
        val imagem = Bitmap.createBitmap(pixels, tamanho, tamanho, Bitmap.Config.ARGB_8888)
        val validade = convite.expiraEm.atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm"))
        val corpo = corpoFormulario()
        corpo.addView(ImageView(contexto).apply {
            contentDescription = "QR Code de entrada da família"
            setImageBitmap(imagem)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(224))
        })
        corpo.addView(TextView(contexto).apply {
            text = "Válido até $validade."
        })
        corpo.addView(TextView(contexto).apply {
            text = convite.codigoCompleto
            setTextIsSelectable(true)
        })
        val dialogo = MaterialAlertDialogBuilder(contexto)
            .setTitle("QR de entrada")
            .setView(ScrollView(contexto).apply { addView(corpo) })
            .setPositiveButton(R.string.fechar, null).show()
        acompanharFormulario(dialogo)
    }

    private fun removerVinculo(id: String) {
        familias = familias.filterNot { it.id == id }
        if (casa?.familia?.id == id) casa = null
        if (familiaPreferida == id) {
            familiaPreferida = null
            selecionarFamilia(null)
        }
    }

    private suspend fun enviar(sessao: SessaoApi, confirmacao: String, aposConfirmar: () -> Unit = {}, operacao: () -> Unit) {
        try { withContext(Dispatchers.IO) { operacao() } }
        finally { pendente = withContext(Dispatchers.IO) { familiasApi.pendente(sessao) } }
        aposConfirmar()
        mensagem(confirmacao)
        try { atualizar(sessao) }
        catch (erro: FalhaApi) {
            if (erro.status == 401) throw erro
            mensagem("$confirmacao Atualize a lista para consultar o resultado.")
        }
    }

    private fun pagamento(sessao: SessaoApi, dados: Casa, compromisso: CompromissoApi) {
        val corpo = corpoFormulario()
        val contas = seletor("Conta pessoal remota", dados.contas.map { "${it.nome} · ${moeda(it.saldoCentavos)}" })
        val tipo = seletor("Classificação", listOf("Contribuição", "Reembolsável"))
        val valor = EditText(contexto).apply {
            hint = "Valor em reais"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(BigDecimal.valueOf(compromisso.aberto, 2).toPlainString().replace('.', ','))
        }
        val data = LocalDate.now()
        corpo.addView(TextView(contexto).apply {
            text = "Família: ${dados.familia.nome}\nRegistre um pagamento já realizado em ${data.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}."
        })
        listOf(contas, tipo, valor).forEach { corpo.addView(it) }
        val dialogo = formulario("Pagamento de ${compromisso.nome}", corpo, "Revisar pagamento")
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val entrada = valor.text.toString().trim().replace(',', '.')
            val centavos = if (entrada.matches(Regex("[0-9]+(?:\\.[0-9]{1,2})?"))) {
                try { BigDecimal(entrada).movePointRight(2).longValueExact() } catch (_: ArithmeticException) { null }
            } else null
            if (centavos == null || centavos !in 1..compromisso.aberto) {
                valor.error = "Informe um valor positivo até ${moeda(compromisso.aberto)}."
                return@setOnClickListener
            }
            val conta = dados.contas[contas.selectedItemPosition]
            val reembolsavel = tipo.selectedItemPosition == 1
            val rotulo = if (reembolsavel) "Reembolsável" else "Contribuição"
            MaterialAlertDialogBuilder(contexto).setTitle("Confirmar pagamento")
                .setMessage("Família: ${dados.familia.nome}\nCompromisso: ${compromisso.nome}\n${moeda(centavos)} · $rotulo\nConta pessoal: ${conta.nome}")
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton("Confirmar pagamento") { _, _ ->
                    dialogo.dismiss()
                    executar {
                        enviar(sessao, "Pagamento confirmado pelo servidor.") {
                            familiasApi.pagar(sessao, dados.familia, compromisso, conta, centavos, reembolsavel, data)
                        }
                    }
                }.show().proteger()
        }
    }

    private fun textoFormulario(titulo: String, dica: String, max: Int, acao: String, ajuda: Int? = null, usarQr: Boolean = false,
        aoFechar: (() -> Unit)? = null,
        salvar: (String) -> Unit) {
        val corpo = corpoFormulario()
        if (ajuda != null) corpo.addView(TextView(contexto).apply { setText(ajuda) })
        val campo = EditText(contexto).apply {
            hint = dica
            isSingleLine = true
            isSaveEnabled = false
            filters = arrayOf(InputFilter.LengthFilter(max))
        }
        corpo.addView(campo)
        val dialogo = formulario(titulo, corpo, acao, if (usarQr) "Ler QR" else null)
        if (aoFechar != null) acompanharFormulario(dialogo, aoFechar)
        if (usarQr) dialogo.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            lerQr { codigo ->
                if (dialogo.isShowing) {
                    campo.setText(codigo)
                    campo.error = null
                }
            }
        }
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val entrada = campo.text.toString().trim()
            if (entrada.isEmpty()) { campo.error = "Preencha este campo."; return@setOnClickListener }
            dialogo.dismiss()
            salvar(entrada)
        }
    }

    private fun seletor(rotulo: String, opcoes: List<String>) = Spinner(contexto).apply {
        contentDescription = rotulo
        adapter = ArrayAdapter(contexto, android.R.layout.simple_spinner_dropdown_item, opcoes)
    }

    private fun corpoFormulario() = LinearLayout(contexto).apply {
        orientation = LinearLayout.VERTICAL
        val margem = dp(24)
        setPadding(margem, dp(12), margem, dp(12))
    }

    private fun formulario(titulo: String, corpo: LinearLayout, acao: String, alternativa: String? = null) = MaterialAlertDialogBuilder(contexto)
        .setTitle(titulo).setView(ScrollView(contexto).apply { addView(corpo) })
        .setNegativeButton(R.string.cancelar, null).setPositiveButton(acao, null)
        .apply { if (alternativa != null) setNeutralButton(alternativa, null) }
        .show().also(::acompanharFormulario)

    private fun acompanharFormulario(dialogo: AlertDialog, aoFechar: (() -> Unit)? = null) {
        dialogo.proteger()
        formularioAtivo = dialogo
        dialogo.setOnDismissListener {
            if (formularioAtivo === dialogo) formularioAtivo = null
            aoFechar?.invoke()
        }
    }

    private fun AlertDialog.proteger() = apply { window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }

    private fun texto(valor: String, titulo: Boolean = false) = TextView(contexto).apply {
        text = valor
        textSize = if (titulo) 18f else 16f
        if (titulo) {
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        setPadding(0, dp(8), 0, dp(4))
    }.also { raiz.addView(it) }

    private fun botao(rotulo: String, habilitado: Boolean, acao: () -> Unit) = raiz.addView(MaterialButton(contexto).apply {
        text = rotulo
        isEnabled = habilitado
        setOnClickListener { acao() }
    })

    private fun dp(valor: Int) = (valor * contexto.resources.displayMetrics.density).toInt()
    private fun moeda(centavos: Long) = moeda(BigDecimal.valueOf(centavos))

    private fun moeda(centavos: BigDecimal) = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR"))
        .format(centavos.movePointLeft(2))
}
