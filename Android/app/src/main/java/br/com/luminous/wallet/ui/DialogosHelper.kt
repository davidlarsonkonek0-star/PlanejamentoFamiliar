package br.com.luminous.wallet.ui

import android.app.DatePickerDialog
import android.content.Context
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.PopupMenu
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.text.InputType
import android.widget.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.comum.MoneyTextWatcher
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dominio.casodeuso.RelatorioCompleto
import br.com.luminous.wallet.dominio.casodeuso.ResumoFatura
import br.com.luminous.wallet.dominio.casodeuso.preverParcelamento
import br.com.luminous.wallet.dominio.casodeuso.futuraPendente
import br.com.luminous.wallet.dominio.modelo.*
import java.time.LocalDate
import java.time.YearMonth

object DialogosHelper {

    private fun dpToPx(context: Context, dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).toInt()
    }

    internal fun lerCentavos(context: Context, texto: String): Long? = try {
        MoedaUtils.converterTextoParaCentavos(texto)
    } catch (e: Exception) {
        Toast.makeText(context, "Valor inválido ou acima do limite permitido.", Toast.LENGTH_LONG).show()
        null
    }

    internal fun criarContainer(context: Context): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dpToPx(context, 20)
            setPadding(pad, dpToPx(context, 12), pad, dpToPx(context, 8))
        }
    }

    internal fun criarEditText(
        context: Context,
        hintText: String,
        inputTypeVal: Int = InputType.TYPE_CLASS_TEXT,
        singleLineVal: Boolean = true
    ): EditText {
        return EditText(context).apply {
            hint = hintText
            inputType = inputTypeVal
            isSingleLine = singleLineVal
            setTextColor(context.getColor(R.color.luminous_ink))
            setHintTextColor(context.getColor(R.color.luminous_muted))
            background = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.bg_avatar)
            backgroundTintList = android.content.res.ColorStateList.valueOf(context.getColor(R.color.luminous_background))
            minimumHeight = dpToPx(context, 48)
            setPadding(dpToPx(context, 14), dpToPx(context, 10), dpToPx(context, 14), dpToPx(context, 10))
            textSize = 14f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dpToPx(context, 10))
            layoutParams = params
        }
    }

    internal fun criarTextViewLabel(context: Context, labelText: String): TextView {
        return TextView(context).apply {
            text = labelText
            textSize = 12f
            setTextColor(context.getColor(R.color.luminous_muted))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dpToPx(context, 4))
            layoutParams = params
        }
    }

    internal fun criarTextViewBody(context: Context, bodyText: String, bold: Boolean = false): TextView {
        return TextView(context).apply {
            text = bodyText
            textSize = 14f
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(context.getColor(R.color.luminous_ink))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dpToPx(context, 10))
            layoutParams = params
        }
    }

    internal fun criarSpinner(context: Context): Spinner {
        return Spinner(context).apply {
            minimumHeight = dpToPx(context, 48)
            background = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.bg_avatar)
            backgroundTintList = android.content.res.ColorStateList.valueOf(context.getColor(R.color.luminous_background))
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, dpToPx(context, 10))
            layoutParams = params
        }
    }

    /**
     * RF-11: Registro rápido: valor primeiro, com conta e categoria sugeridas a partir do último uso,
     * e botão de salvar desabilitado durante a gravação para evitar duplo toque (T24).
     */
    fun abrirNovoLancamento(context: Context, viewModel: WalletViewModel) {
        if (viewModel.estado.value.contas.isEmpty()) mostrar(context, CadastroDialogFragment.conta(), "cadastro")
        else mostrar(context, LancamentoDialogFragment.novo(), "lancamento")
    }

    fun abrirEditarLancamento(context: Context, l: Lancamento) {
        mostrar(context, LancamentoDialogFragment.novo(l), "lancamento")
    }

    fun abrirCadastros(context: Context, categoria: Boolean) {
        mostrar(context, CadastrosDialogFragment.novo(categoria), "cadastros")
    }

    fun abrirCadastros(context: Context, tipo: String) {
        mostrar(context, CadastrosDialogFragment.novo(tipo), "cadastros")
    }

    private fun mostrar(context: Context, dialog: androidx.fragment.app.DialogFragment, tag: String) {
        val manager = (context as? androidx.fragment.app.FragmentActivity)?.supportFragmentManager ?: return
        if (!manager.isStateSaved && manager.findFragmentByTag(tag) == null) dialog.show(manager, tag)
    }

    internal fun formulario(
        context: Context,
        titulo: String,
        layout: LinearLayout,
        confirmar: String,
        acaoOpcional: Pair<String, () -> Unit>? = null,
        salvar: (AlertDialog) -> Unit
    ) {
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titulo)
            .setView(rolavel(context, layout))
            .setPositiveButton(confirmar, null)
            .setNegativeButton(R.string.cancelar, null)
            .apply {
                acaoOpcional?.let { (texto, acao) -> setNeutralButton(texto) { _, _ -> acao() } }
            }
            .create()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { salvar(dialog) }
    }

    private fun rolavel(context: Context, conteudo: View) = ScrollView(context).apply {
        addView(conteudo)
    }

    internal fun escolherData(context: Context, inicial: LocalDate, selecionada: (LocalDate) -> Unit) {
        DatePickerDialog(context, { _, ano, mes, dia ->
            selecionada(LocalDate.of(ano, mes + 1, dia))
        }, inicial.year, inicial.monthValue - 1, inicial.dayOfMonth).show()
    }

    fun abrirCompraParcelada(context: Context, viewModel: WalletViewModel) {
        val chave = java.util.UUID.randomUUID().toString()
        val estado = viewModel.estado.value
        val cartoes = estado.cartoes.map { it.cartao }.filterNot { it.arquivado }
        val contas = estado.contas
        if (cartoes.isEmpty() && contas.isEmpty()) {
            Toast.makeText(context, "Cadastre uma conta ou um cartão para parcelar.", Toast.LENGTH_LONG).show()
            return
        }
        val categorias = estado.categorias.filter {
            it.tipo == TipoCategoria.DESPESA && !it.nome.equals("Ajuste de saldo", ignoreCase = true)
        }
        val layout = criarContainer(context)
        val descricao = criarEditText(context, "Descrição da compra")
        val valor = criarEditText(context, "Valor total (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }
        val quantidade = criarEditText(context, "Número de parcelas", InputType.TYPE_CLASS_NUMBER)
        val origem = criarSpinner(context).apply {
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1,
                cartoes.map { "Cartão · ${it.nome}" } + contas.map { "Conta · ${it.nome}" })
        }
        val categoria = criarSpinner(context).apply {
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1,
                listOf("Sem categoria") + categorias.map { it.nome })
        }
        val vencimento = com.google.android.material.button.MaterialButton(context).apply {
            text = "Escolher primeiro vencimento"
            isAllCaps = false
        }
        val previa = criarTextViewBody(context, "")
        var primeiraData: LocalDate? = null

        fun cartaoSelecionado() = cartoes.getOrNull(origem.selectedItemPosition)
        fun atualizarPrevia() {
            val data = primeiraData
            vencimento.text = data?.let(DataUtils::formatarData) ?: "Escolher primeiro vencimento"
            val centavos = runCatching { MoedaUtils.converterTextoParaCentavos(valor.text.toString()) }.getOrDefault(0L)
            val numero = quantidade.text.toString().toIntOrNull()
            previa.text = when {
                data == null || centavos <= 0 || numero == null ->
                    "Informe valor, quantidade e primeiro vencimento para ver as parcelas."
                centavos < numero -> "Cada parcela deve ter pelo menos um centavo."
                else -> runCatching {
                    preverParcelamento(centavos, numero, data, cartaoSelecionado())
                        .mapIndexed { i, parcela ->
                            "${i + 1}/$numero · ${DataUtils.formatarData(parcela.data)} · ${MoedaUtils.formatarMoeda(parcela.valor)}"
                        }.joinToString("\n")
                }.getOrElse { it.message }
            }
        }

        vencimento.setOnClickListener {
            escolherData(context, primeiraData ?: LocalDate.now()) { data ->
                primeiraData = cartaoSelecionado()?.let {
                    DataUtils.ajustarDiaParaMes(YearMonth.from(data), it.diaVencimento)
                } ?: data
                atualizarPrevia()
            }
        }
        origem.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                primeiraData = null
                atualizarPrevia()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        valor.doAfterTextChanged { atualizarPrevia() }
        quantidade.doAfterTextChanged { atualizarPrevia() }

        layout.addView(descricao)
        layout.addView(valor)
        layout.addView(quantidade)
        layout.addView(criarTextViewLabel(context, "Conta ou cartão"))
        layout.addView(origem)
        layout.addView(criarTextViewLabel(context, "Categoria"))
        layout.addView(categoria)
        layout.addView(criarTextViewLabel(context, "Primeiro vencimento (no cartão, escolha o mês da fatura)"))
        layout.addView(vencimento)
        layout.addView(criarTextViewBody(context, "Prévia das parcelas", bold = true))
        layout.addView(previa)
        atualizarPrevia()

        formulario(context, "Nova compra parcelada", layout, "Confirmar") { dialog ->
            val centavos = lerCentavos(context, valor.text.toString()) ?: return@formulario
            val numero = quantidade.text.toString().toIntOrNull() ?: 0
            val data = primeiraData
            if (data == null) {
                Toast.makeText(context, "Escolha o primeiro vencimento.", Toast.LENGTH_SHORT).show()
                return@formulario
            }
            val cartao = cartaoSelecionado()
            val erro = runCatching { preverParcelamento(centavos, numero, data, cartao) }.exceptionOrNull()
            if (erro != null) {
                Toast.makeText(context, erro.message, Toast.LENGTH_LONG).show()
                return@formulario
            }
            viewModel.registrarParcelamento(
                valorTotal = centavos,
                parcelas = numero,
                dataPrimeira = data,
                contaId = contas.getOrNull(origem.selectedItemPosition - cartoes.size)?.id,
                cartaoId = cartao?.id,
                categoriaId = categorias.getOrNull(categoria.selectedItemPosition - 1)?.id,
                descricao = descricao.text.toString().trim().ifBlank { "Compra parcelada" },
                chaveIdempotencia = chave,
                onSucesso = { dialog.dismiss() }
            )
        }
    }

    fun abrirDetalhesFatura(context: Context, viewModel: WalletViewModel, cartao: Cartao, fatura: ResumoFatura) {
        val layout = criarContainer(context)
        val estado = viewModel.estado.value
        val atividade = context as br.com.luminous.wallet.MainActivity
        val contas = estado.todasContas.associateBy { it.id }
        val categorias = estado.todasCategorias.associateBy { it.id }
        layout.addView(criarTextViewBody(context,
            "Vencimento ${DataUtils.formatarData(fatura.fatura.dataVencimento)}\n" +
                "Total ${MoedaUtils.formatarMoeda(fatura.totalFatura)} · Pago ${MoedaUtils.formatarMoeda(fatura.totalPago)}\n" +
                "Restante ${MoedaUtils.formatarMoeda(fatura.restante)}", bold = true))

        if (fatura.totalOriginal != fatura.totalFatura) {
            layout.addView(criarTextViewBody(context, "Compras originais · ${MoedaUtils.formatarMoeda(fatura.totalOriginal)}"))
        }
        if (fatura.credito > 0) {
            layout.addView(criarTextViewBody(context, "Crédito registrado · ${MoedaUtils.formatarMoeda(fatura.credito)}"))
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("Fatura ${DataUtils.formatarMesAnoCurto(fatura.fatura.mesReferencia)} · ${cartao.nome}")
            .setView(rolavel(context, layout))
            .setNegativeButton(R.string.fechar, null)
            .apply {
                if (fatura.restante > 0) setPositiveButton("Pagar fatura", null)
            }.create()

        for (item in fatura.itens) {
            val pagamento = item.tipo == TipoLancamento.PAGAMENTO_FATURA
            val descricao = when (item.tipo) {
                TipoLancamento.ESTORNO_CARTAO -> "Estorno · ${item.descricao.orEmpty()}"
                TipoLancamento.AJUSTE_CARTAO -> "Ajuste · ${item.descricao.orEmpty()}"
                else -> item.descricao?.takeIf { it.isNotBlank() } ?: if (pagamento) "Pagamento" else "Compra"
            }
            val origem = if (pagamento) contas[item.contaId]?.nome else categorias[item.categoriaId]?.nome
            val status = if (item.situacao == StatusLancamento.EFETIVADO) "Efetivado" else "Previsto"
            val detalhes = listOfNotNull(DataUtils.formatarData(item.data), status, origem).joinToString(" · ")
            val custo = item.encargos.takeIf { it > 0 }?.let { "\nEncargos · ${MoedaUtils.formatarMoeda(it)}" }.orEmpty()
            layout.addView(criarTextViewBody(context,
                "$descricao · ${MoedaUtils.formatarMoeda(item.valor)}\n$detalhes$custo"))
            if (item.tipo == TipoLancamento.DESPESA) {
                layout.addView(com.google.android.material.button.MaterialButton(context, null, android.R.attr.borderlessButtonStyle).apply {
                    text = if (item.planoParcelasId != null) "Opções da parcela ${item.numeroParcela}/${item.totalParcelas}"
                        else "Opções da compra"
                    isAllCaps = false
                    setOnClickListener {
                        PopupMenu(context, this).apply {
                            if (item.futuraPendente() && fatura.totalPago == 0L) {
                                menu.add("Editar parcelas").setOnMenuItemClickListener {
                                    dialog.dismiss()
                                    OperacoesVinculadasDialogos.editarParcelas(atividade, viewModel, item, fatura.fatura.dataVencimento)
                                    true
                                }
                                menu.add("Cancelar parcelas").setOnMenuItemClickListener {
                                    dialog.dismiss()
                                    OperacoesVinculadasDialogos.cancelarParcelas(atividade, viewModel, item)
                                    true
                                }
                            }
                            menu.add("Registrar estorno").setOnMenuItemClickListener {
                                dialog.dismiss()
                                OperacoesVinculadasDialogos.retificarFatura(atividade, viewModel, item, true)
                                true
                            }
                            if (fatura.fatura.dataFechamento < LocalDate.now()) {
                                menu.add("Registrar acréscimo").setOnMenuItemClickListener {
                                    dialog.dismiss()
                                    OperacoesVinculadasDialogos.retificarFatura(atividade, viewModel, item, false)
                                    true
                                }
                            }
                        }.show()
                    }
                })
            }

        }
        dialog.show()
        if (fatura.restante > 0) dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            dialog.setOnDismissListener { abrirPagamentoFatura(context, viewModel, fatura) }
            dialog.dismiss()
        }
    }

    fun configurarOpcoesLancamento(
        context: Context,
        ancora: View,
        l: Lancamento,
        viewModel: WalletViewModel,
        estado: EstadoGeral
    ) {
        ancora.setOnClickListener {
            val activity = context as br.com.luminous.wallet.MainActivity
            val parcela = l.planoParcelasId != null
            val fatura = estado.cartoes.flatMap { it.faturas }.firstOrNull { it.fatura.id == l.faturaId }
            val compromisso = estado.compromissos.firstOrNull { it.compromisso.id == l.id }
            val paga = compromisso?.pagamentos?.isNotEmpty() == true
            val fechada = fatura?.fatura?.dataFechamento?.isBefore(LocalDate.now()) == true
            val vinculada = l.tipo.eventoVinculado || (l.tipo == TipoLancamento.DESPESA && fechada)
            PopupMenu(context, ancora).apply {
                if (compromisso != null) {
                    menu.add("Ver compromisso").setOnMenuItemClickListener {
                        OperacoesVinculadasDialogos.detalharCompromisso(activity, viewModel, compromisso)
                        true
                    }
                }
                if (!vinculada && !paga) {
                    val previsto = l.situacao == StatusLancamento.PREVISTO
                    menu.add(if (previsto) "Efetivar" else "Desfazer").setOnMenuItemClickListener {
                        if (previsto) viewModel.efetivar(l.id) else viewModel.desfazerEfetivacao(l.id)
                        true
                    }
                }
                val futura = l.futuraPendente() && !paga && (fatura?.totalPago ?: 0L) == 0L
                if (futura || (!vinculada && !paga && !parcela && !l.ajusteSaldo &&
                        l.tipo != TipoLancamento.PAGAMENTO_FATURA && l.recorrenciaId == null)) {
                    menu.add(context.getString(R.string.editar)).setOnMenuItemClickListener {
                        if (parcela) OperacoesVinculadasDialogos.editarParcelas(activity, viewModel, l, fatura?.fatura?.dataVencimento)
                        else abrirEditarLancamento(context, l)
                        true
                    }
                }
                menu.add("Comentários").setOnMenuItemClickListener {
                    abrirComentarios(activity, viewModel, l.id)
                    true
                }
                if (futura || (!vinculada && !paga && !parcela)) {
                    menu.add(if (parcela) "Cancelar parcelas" else "Excluir").setOnMenuItemClickListener {
                        if (parcela) OperacoesVinculadasDialogos.cancelarParcelas(activity, viewModel, l)
                        else confirmarExclusao(context, viewModel, l)
                        true
                    }
                }
            }.show()
        }
    }

    fun confirmarExclusao(context: Context, viewModel: WalletViewModel, item: Lancamento, aposConfirmar: () -> Unit = {}) {
        if (item.planoParcelasId != null) {
            pedirMotivo(context, "Cancelar parcela futura") { motivo ->
                viewModel.excluir(item.id, motivo)
                aposConfirmar()
            }
            return
        }
        MaterialAlertDialogBuilder(context)
            .setMessage(R.string.confirmar_exclusao)
            .setPositiveButton(R.string.confirmar) { _, _ ->
                viewModel.excluir(item.id)
                aposConfirmar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    internal fun pedirMotivo(context: Context, titulo: String, confirmar: (String) -> Unit) {
        val layout = criarContainer(context)
        val motivo = criarEditText(context, "Motivo")
        layout.addView(motivo)
        formulario(context, titulo, layout, "Confirmar") { dialog ->
            val texto = motivo.text.toString().trim()
            if (texto.isEmpty()) motivo.error = "Informe o motivo."
            else {
                dialog.dismiss()
                confirmar(texto)
            }
        }
    }

    private fun abrirComentarios(activity: br.com.luminous.wallet.MainActivity, vm: WalletViewModel, id: String) {
        val perfil = vm.container.proprietarioId
        activity.lifecycleScope.launch {
            val historico = withContext(Dispatchers.IO) { vm.comentarios(id) }
            if (activity.isFinishing || vm.perfilDesbloqueado != perfil) return@launch
            val layout = criarContainer(activity)
            if (historico.isEmpty()) layout.addView(criarTextViewBody(activity, "Nenhum comentário."))
            for (item in historico.asReversed()) {
                val data = item.instante.atZone(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm"))
                val nome = SegurancaUtils.perfil(activity, item.proprietarioId).nomeExibicao
                layout.addView(criarTextViewBody(activity, "$nome · $data\n${item.depois.orEmpty()}"))
            }
            val comentario = criarEditText(activity, "Novo comentário", singleLineVal = false)
            layout.addView(comentario)
            formulario(activity, "Comentários do lançamento", layout, "Publicar") { dialog ->
                if (comentario.text.isNullOrBlank()) comentario.error = "Escreva um comentário."
                else vm.adicionarComentario(id, comentario.text.toString()) { dialog.dismiss() }
            }
        }
    }

    fun abrirRecorrencias(context: Context, vm: WalletViewModel) {
        val ativas = vm.estado.value.recorrencias
        val builder = MaterialAlertDialogBuilder(context)
            .setTitle("Recorrências")
            .setPositiveButton("Nova recorrência") { _, _ -> abrirNovaRecorrencia(context, vm) }
            .setNegativeButton(R.string.fechar, null)
        if (ativas.isEmpty()) builder.setMessage("Nenhuma recorrência ativa.")
        else builder.setItems(ativas.map { "${it.descricao} · ${MoedaUtils.formatarMoeda(it.valor)}" }.toTypedArray()) { _, i ->
            val item = ativas[i]
            pedirMotivo(context, "Encerrar · ${item.descricao}") { vm.encerrarRecorrencia(item.id, it) }
        }
        builder.show()
    }

    private fun abrirNovaRecorrencia(context: Context, vm: WalletViewModel) {
        val contas = vm.estado.value.contas
        if (contas.isEmpty()) {
            Toast.makeText(context, "Cadastre uma conta ativa.", Toast.LENGTH_SHORT).show()
            return
        }
        val layout = criarContainer(context)
        val descricao = criarEditText(context, "Descrição")
        val valor = criarEditText(context, "Valor (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }
        fun opcoes(texto: String, itens: List<String>) = criarSpinner(context).apply {
            contentDescription = texto
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1, itens)
        }
        val origem = opcoes("Conta", contas.map { it.nome })
        val tipo = opcoes("Tipo", listOf("Despesa", "Receita"))
        val frequencia = opcoes("Frequência", listOf("Semanal", "Mensal", "Anual")).apply { setSelection(1) }
        var data = LocalDate.now()
        val inicio = com.google.android.material.button.MaterialButton(context).apply {
            text = DataUtils.formatarData(data)
            setOnClickListener {
                escolherData(context, data) {
                    data = it
                    text = DataUtils.formatarData(it)
                }
            }
        }
        listOf(descricao, valor, tipo, origem, frequencia, criarTextViewLabel(context, "Primeira ocorrência"), inicio)
            .forEach { layout.addView(it) }
        val id = java.util.UUID.randomUUID().toString()
        formulario(context, "Nova recorrência", layout, "Criar") { dialog ->
            val centavos = lerCentavos(context, valor.text.toString()) ?: return@formulario
            if (descricao.text.isNullOrBlank()) descricao.error = "Informe a descrição."
            else if (centavos <= 0) valor.error = "Informe um valor maior que zero."
            else vm.salvarRecorrencia(Recorrencia(id = id, descricao = descricao.text.toString().trim(),
                tipo = if (tipo.selectedItemPosition == 0) TipoLancamento.DESPESA else TipoLancamento.RECEITA,
                valor = centavos, frequencia = Frequencia.entries[frequencia.selectedItemPosition],
                contaId = contas[origem.selectedItemPosition].id, dataInicio = data)) { dialog.dismiss() }
        }
    }

    fun abrirPagamentoFatura(context: Context, viewModel: WalletViewModel, f: ResumoFatura) {
        val chave = java.util.UUID.randomUUID().toString()
        val estado = viewModel.estado.value
        if (estado.contas.isEmpty()) {
            Toast.makeText(context, "Cadastre uma conta para registrar o pagamento.", Toast.LENGTH_LONG).show()
            return
        }
        val layout = criarContainer(context)
        val saldoPorConta = estado.resumoGeral?.contas.orEmpty().associate { it.conta.id to it.saldoAtual }
        val valor = criarEditText(context, "Valor do pagamento (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
            setText(MoedaUtils.formatarMoeda(f.restante))
        }
        val encargos = criarEditText(context, "Encargos opcionais (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }
        var dataPagamento = LocalDate.now()
        val data = com.google.android.material.button.MaterialButton(context).apply {
            text = DataUtils.formatarData(dataPagamento)
            setOnClickListener {
                escolherData(context, dataPagamento) { escolhida ->
                    dataPagamento = escolhida
                    text = DataUtils.formatarData(escolhida)
                }
            }
        }
        val total = criarTextViewBody(context, "")
        fun atualizarTotal() {
            val soma = runCatching { Math.addExact(MoedaUtils.converterTextoParaCentavos(valor.text.toString()),
                MoedaUtils.converterTextoParaCentavos(encargos.text.toString())) }.getOrNull()
            total.text = soma?.let { "Débito total · ${MoedaUtils.formatarMoeda(it)}" }.orEmpty()
        }
        valor.doAfterTextChanged { atualizarTotal() }
        encargos.doAfterTextChanged { atualizarTotal() }
        atualizarTotal()
        val contas = criarSpinner(context).apply {
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1, estado.contas.map {
                "${it.nome} · ${MoedaUtils.formatarMoeda(saldoPorConta[it.id] ?: it.saldoInicial)}"
            })
        }

        layout.addView(criarTextViewBody(context, "Restante da fatura · ${MoedaUtils.formatarMoeda(f.restante)}", bold = true))
        val contaPadraoId = estado.todosCartoes.firstOrNull { it.id == f.fatura.cartaoId }?.contaPagamentoPadraoId
        contas.setSelection(estado.contas.indexOfFirst { it.id == contaPadraoId }.coerceAtLeast(0))
        layout.addView(criarTextViewLabel(context, "Conta de origem"))
        layout.addView(contas)
        layout.addView(criarTextViewLabel(context, "Valor do pagamento"))
        layout.addView(valor)
        layout.addView(encargos)
        layout.addView(criarTextViewLabel(context, "Data efetiva do pagamento"))
        layout.addView(data)
        layout.addView(total)
        formulario(context, "Pagar Fatura", layout, "Registrar pagamento") { dialog ->
            val centavos = lerCentavos(context, valor.text.toString()) ?: return@formulario
            if (centavos !in 1..f.restante) {
                valor.error = "Informe um valor positivo até ${MoedaUtils.formatarMoeda(f.restante)}."
                return@formulario
            }
            val conta = estado.contas.getOrNull(contas.selectedItemPosition) ?: return@formulario
            val tarifa = lerCentavos(context, encargos.text.toString()) ?: return@formulario
            if (dataPagamento > LocalDate.now()) {
                Toast.makeText(context, "Selecione a data de um pagamento já realizado.", Toast.LENGTH_LONG).show()
                return@formulario
            }
            viewModel.pagarFatura(f.fatura.id, conta.id, centavos, chaveIdempotencia = chave, data = dataPagamento,
                encargos = tarifa) { dialog.dismiss() }
        }
    }

    fun abrirAjustarSaldo(context: Context, vm: WalletViewModel, resumo: br.com.luminous.wallet.dominio.casodeuso.ResumoConta) {
        val layout = criarContainer(context)
        val saldo = criarEditText(context, "Saldo real (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789-,")
            setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL)
        }
        val motivo = criarEditText(context, "Motivo do ajuste")
        layout.addView(criarTextViewBody(context, "Saldo atual · ${MoedaUtils.formatarMoeda(resumo.saldoAtual)}"))
        layout.addView(saldo)
        layout.addView(motivo)
        formulario(context, "Ajustar saldo · ${resumo.conta.nome}", layout, "Confirmar ajuste") { dialog ->
            if (saldo.text.isNullOrBlank()) {
                saldo.error = "Informe o saldo real da conta."
                return@formulario
            }
            val valor = lerCentavos(context, saldo.text.toString()) ?: return@formulario
            if (motivo.text.isNullOrBlank()) {
                motivo.error = "Informe o motivo."
                return@formulario
            }
            vm.ajustarSaldo(resumo.conta.id, valor, motivo.text.toString()) { dialog.dismiss() }
        }
    }

    fun abrirNovaConta(context: Context) {
        mostrar(context, CadastroDialogFragment.conta(), "cadastro")
    }

    fun abrirNovoCartao(context: Context, viewModel: WalletViewModel, cartaoEditar: Cartao? = null) {
        val layout = criarContainer(context)

        val etNome = criarEditText(context, "Ex: Nubank Mastercard").apply {
            if (cartaoEditar != null) setText(cartaoEditar.nome)
        }
        val etLimite = criarEditText(context, "Limite Total (R$)",
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL).apply {
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789-,")
            setRawInputType(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            if (cartaoEditar != null) setText(java.math.BigDecimal.valueOf(cartaoEditar.limite, 2).toPlainString().replace('.', ','))
        }
        val etFechamento = criarEditText(context, "Ex: 10", InputType.TYPE_CLASS_NUMBER).apply {
            if (cartaoEditar != null) setText(cartaoEditar.diaFechamento.toString())
        }
        val etVencimento = criarEditText(context, "Ex: 17", InputType.TYPE_CLASS_NUMBER).apply {
            if (cartaoEditar != null) setText(cartaoEditar.diaVencimento.toString())
        }

        layout.addView(criarTextViewLabel(context, "Nome do cartão"))
        layout.addView(etNome)
        layout.addView(criarTextViewLabel(context, "Limite Total (R$)"))
        layout.addView(etLimite)
        layout.addView(criarTextViewLabel(context, "Dia de fechamento"))
        layout.addView(etFechamento)
        layout.addView(criarTextViewLabel(context, "Dia de vencimento"))
        layout.addView(etVencimento)

        val titulo = if (cartaoEditar != null) "Editar Cartão de Crédito" else "Novo Cartão de Crédito"

        formulario(context, titulo, layout, "Salvar", cartaoEditar?.let { cartao ->
            val acao = if (cartao.arquivado) "Reativar cartão" else "Arquivar cartão"
            acao to { viewModel.arquivarCartao(cartao.id, !cartao.arquivado) }
        }) { dialog ->
            val nome = etNome.text.toString().trim()
            val limite = lerCentavos(context, etLimite.text.toString()) ?: return@formulario
            val fechamento = etFechamento.text.toString().toIntOrNull() ?: 0
            val vencimento = etVencimento.text.toString().toIntOrNull() ?: 0
            when {
                nome.isBlank() -> etNome.error = "Informe o nome do cartão."
                limite <= 0 -> etLimite.error = "O limite deve ser maior que zero."
                fechamento !in 1..31 -> etFechamento.error = "Informe um dia de 1 a 31."
                vencimento !in 1..31 -> etVencimento.error = "Informe um dia de 1 a 31."
                else -> viewModel.salvarCartao(nome, limite, fechamento, vencimento,
                    id = cartaoEditar?.id, arquivado = cartaoEditar?.arquivado ?: false) { dialog.dismiss() }
            }
        }
    }

    fun abrirDefinirOrcamento(context: Context, viewModel: WalletViewModel) {
        val estado = viewModel.estado.value
        val categoriasDespesa = estado.categorias.filter {
            it.tipo == TipoCategoria.DESPESA && !it.nome.equals("Ajuste de saldo", ignoreCase = true)
        }
        if (categoriasDespesa.isEmpty()) {
            Toast.makeText(context, "Nenhuma categoria de despesa disponível.", Toast.LENGTH_SHORT).show()
            return
        }

        val layout = criarContainer(context)

        val spCat = criarSpinner(context).apply {
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1, categoriasDespesa.map { it.nome })
        }
        val etLimite = criarEditText(context, "Limite do Mês (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }

        layout.addView(criarTextViewLabel(context, "Categoria"))
        layout.addView(spCat)
        layout.addView(criarTextViewLabel(context, "Limite do Mês (R$)"))
        layout.addView(etLimite)

        formulario(context, "Definir Orçamento Mensal", layout, "Salvar") { dialog ->
            val catId = categoriasDespesa[spCat.selectedItemPosition].id
            val limite = runCatching { MoedaUtils.converterTextoParaCentavos(etLimite.text.toString()) }.getOrNull()
            if (limite == null || limite <= 0) {
                etLimite.error = "Informe um limite maior que zero."
                return@formulario
            }
            viewModel.definirOrcamento(catId, limite) {
                Toast.makeText(context, R.string.estado_salvo_local, Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
    }

    fun abrirNovaMeta(context: Context, viewModel: WalletViewModel) {
        val layout = criarContainer(context)

        val etNome = criarEditText(context, "Ex: Viagem, Carro Novo")
        val etAlvo = criarEditText(context, "Valor Alvo (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }
        val etMeses = criarEditText(context, "Ex: 8", InputType.TYPE_CLASS_NUMBER)

        layout.addView(criarTextViewLabel(context, "Nome da meta"))
        layout.addView(etNome)
        layout.addView(criarTextViewLabel(context, "Valor Alvo (R$)"))
        layout.addView(etAlvo)
        layout.addView(criarTextViewLabel(context, "Prazo em meses"))
        layout.addView(etMeses)

        formulario(context, "Nova Meta de Economia", layout, "Criar Meta") { dialog ->
            val nome = etNome.text.toString().trim()
            val alvo = lerCentavos(context, etAlvo.text.toString()) ?: return@formulario
            val textoPrazo = etMeses.text.toString()
            val meses = textoPrazo.toIntOrNull()
            when {
                nome.isBlank() -> etNome.error = "Informe o nome da meta."
                alvo <= 0 -> etAlvo.error = "Informe um valor maior que zero."
                textoPrazo.isNotBlank() && (meses == null || meses <= 0) ->
                    etMeses.error = "Informe um prazo maior que zero ou deixe em branco."
                else -> viewModel.salvarMeta(nome, alvo, meses?.let { LocalDate.now().plusMonths(it.toLong()) }) {
                    dialog.dismiss()
                }
            }
        }
    }

    fun abrirEditarMeta(context: Context, vm: WalletViewModel, meta: Meta) {
        val layout = criarContainer(context)
        val nome = criarEditText(context, "Nome da meta").apply { setText(meta.nome) }
        val valor = criarEditText(context, "Valor alvo (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
            setText(MoedaUtils.formatarMoeda(meta.valorAlvo))
        }
        var prazo = meta.prazo
        val data = com.google.android.material.button.MaterialButton(context).apply {
            text = prazo?.let(DataUtils::formatarData) ?: "Escolher prazo"
            setOnClickListener {
                escolherData(context, prazo ?: LocalDate.now()) {
                    prazo = it
                    text = DataUtils.formatarData(it)
                }
            }
        }
        listOf(nome, valor, criarTextViewLabel(context, "Prazo"), data).forEach { layout.addView(it) }
        formulario(context, "Editar meta", layout, "Salvar", "Remover prazo" to {
            vm.editarMeta(meta.id, meta.nome, meta.valorAlvo, null) {}
        }) { dialog ->
            val centavos = lerCentavos(context, valor.text.toString()) ?: return@formulario
            vm.editarMeta(meta.id, nome.text.toString(), centavos, prazo) { dialog.dismiss() }
        }
    }

    fun abrirRegistrarAporte(context: Context, viewModel: WalletViewModel, metaId: String) {
        val contas = viewModel.estado.value.contas
        if (contas.isEmpty()) {
            Toast.makeText(context, "Cadastre uma conta ativa para vincular o aporte.", Toast.LENGTH_SHORT).show()
            return
        }
        val layout = criarContainer(context)
        val valor = criarEditText(context, "Valor do aporte (R$)", InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
        }
        fun seletor(rotulo: String, itens: List<String>) = criarSpinner(context).apply {
            contentDescription = rotulo
            adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1, itens)
        }
        val modo = seletor("Modalidade", if (contas.size >= 2) listOf("Reserva lógica", "Transferência real") else listOf("Reserva lógica"))
        val destino = seletor("Conta da reserva", contas.map { it.nome })
        val origem = seletor("Conta que transfere", contas.map { it.nome })
        val rotuloOrigem = criarTextViewLabel(context, "Conta que transfere")
        val efeito = criarTextViewBody(context, "")
        modo.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                val real = position == 1
                origem.visibility = if (real) View.VISIBLE else View.GONE
                rotuloOrigem.visibility = origem.visibility
                efeito.text = if (real) "Transfere o valor para a conta da reserva e registra um único aporte."
                    else "Separa o valor disponível na conta da reserva, sem mover o saldo bancário."
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) = Unit
        }
        listOf(valor, criarTextViewLabel(context, "Modalidade"), modo, rotuloOrigem, origem,
            criarTextViewLabel(context, "Conta da reserva"), destino, efeito).forEach { layout.addView(it) }
        val chave = java.util.UUID.randomUUID().toString()
        formulario(context, "Registrar aporte", layout, "Confirmar aporte") { dialog ->
            val centavos = lerCentavos(context, valor.text.toString()) ?: return@formulario
            if (centavos <= 0) {
                valor.error = "Informe um valor maior que zero."
                return@formulario
            }
            val reserva = contas[destino.selectedItemPosition]
            val fonte = contas.getOrNull(origem.selectedItemPosition).takeIf { modo.selectedItemPosition == 1 }
            if (fonte?.id == reserva.id) {
                Toast.makeText(context, "Escolha duas contas diferentes.", Toast.LENGTH_SHORT).show()
                return@formulario
            }
            viewModel.registrarAporte(metaId, centavos, reserva.id, fonte?.id, chave) { dialog.dismiss() }
        }
    }

    fun textoTaxaPoupanca(receitas: Long, saidas: Long, taxa: Double?): String {
        val percentual = taxa?.let { String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.1f%%", it) }
        val rotulo = "Taxa de poupança em caixa · ${percentual ?: "não definida sem receitas"}"
        return if (saidas > receitas) {
            "$rotulo\nAs saídas elegíveis de caixa superaram as receitas em ${MoedaUtils.formatarMoeda(saidas - receitas)}."
        } else rotulo
    }

    /**
     * RF-22 a RF-24: Exibe o relatório detalhado do mês com comparação e fluxo de caixa de 3 meses.
     */
    fun abrirRelatorioDetalhado(context: Context, relatorio: RelatorioCompleto?) {
        if (relatorio == null) return

        val scroll = ScrollView(context)
        val layout = criarContainer(context)

        val tvTitulo = criarTextViewBody(context, "Relatório: ${DataUtils.formatarMesAno(relatorio.mesAno)}", bold = true)
        layout.addView(tvTitulo)

        val tvResumo = criarTextViewBody(context, "• Receitas: ${MoedaUtils.formatarMoeda(relatorio.receitas)}\n" +
                "• Despesas por competência · ${MoedaUtils.formatarMoeda(relatorio.despesas)}\n" +
                "• Resultado por competência · ${MoedaUtils.formatarMoeda(relatorio.resultado)}\n" +
                "• Saídas elegíveis de caixa · ${MoedaUtils.formatarMoeda(relatorio.saidasCaixa)}\n" +
                textoTaxaPoupanca(relatorio.receitas, relatorio.saidasCaixa, relatorio.taxaPoupanca))
        layout.addView(tvResumo)

        val tvCatTitulo = criarTextViewBody(context, "Despesas por Categoria (Comparação):", bold = true)
        layout.addView(tvCatTitulo)

        val sbCat = StringBuilder()
        for ((categoriaNome, valorMesAtual, _, diferenca) in relatorio.gastosPorCategoria) {
            val difSinal = if (diferenca >= 0) "+${MoedaUtils.formatarMoeda(diferenca)}" else MoedaUtils.formatarMoeda(
                diferenca
            )
            sbCat.append("• $categoriaNome: ${MoedaUtils.formatarMoeda(valorMesAtual)} (Dif: $difSinal)\n")
        }
        val tvCat = TextView(context).apply {
            text = if (sbCat.isEmpty()) "Sem despesas registradas." else sbCat.toString().trimEnd()
            textSize = 13f
            setTextColor(context.getColor(R.color.luminous_ink))
            setPadding(0, 0, 0, dpToPx(context, 12))
        }
        layout.addView(tvCat)

        layout.addView(criarTextViewBody(context, "Histórico de 3 meses", bold = true))
        for (mes in relatorio.historico) {
            layout.addView(criarTextViewBody(context, DataUtils.formatarMesAno(mes.mes), bold = true))
            val texto = buildString {
                appendLine("Receitas ${MoedaUtils.formatarMoeda(mes.receitas)}")
                appendLine("Despesas ${MoedaUtils.formatarMoeda(mes.despesas)}")
                appendLine("Resultado ${MoedaUtils.formatarMoeda(mes.receitas - mes.despesas)}")
                mes.saldoEmContas?.let { appendLine("Saldo em contas ${MoedaUtils.formatarMoeda(it)}") }
                mes.despesasPorCategoria.forEach { (nome, valor) -> appendLine("$nome · ${MoedaUtils.formatarMoeda(valor)}") }
            }
            layout.addView(criarTextViewBody(context, texto.trimEnd()))
        }

        if (relatorio.projecoes.isNotEmpty()) {
            layout.addView(criarTextViewBody(context, "Projeção de caixa em 30, 60 e 90 dias", bold = true))
            for (item in relatorio.projecoes) {
                val total = item.saldoAtual + item.entradas - item.saidas
                layout.addView(criarTextViewBody(context, "${item.dias} dias · ${DataUtils.formatarData(item.data)}\n" +
                    "Saldo efetivo hoje · ${MoedaUtils.formatarMoeda(item.saldoAtual)}\n" +
                    "Entradas previstas · ${MoedaUtils.formatarMoeda(item.entradas)}\n" +
                    "Saídas previstas e faturas em aberto · ${MoedaUtils.formatarMoeda(item.saidas)}\n" +
                    "Saldo projetado · ${MoedaUtils.formatarMoeda(total)}"))
            }
        }

        val tvFluxoTitulo = criarTextViewBody(context, "Fluxo de Caixa Previsto (Próximos 3 Meses):", bold = true)
        layout.addView(tvFluxoTitulo)

        val sbFluxo = StringBuilder()
        for ((mesAno, receitasPrevistas, despesasPrevistas, saldoPrevisto) in relatorio.fluxoTresMeses) {
            sbFluxo.append("• ${DataUtils.formatarMesAno(mesAno)}:\n" +
                    "   Receitas: ${MoedaUtils.formatarMoeda(receitasPrevistas)} | Despesas: ${MoedaUtils.formatarMoeda(
                        despesasPrevistas
                    )}\n" +
                    "   Saldo Projetado: ${MoedaUtils.formatarMoeda(saldoPrevisto)}\n")
        }
        val tvFluxo = TextView(context).apply {
            text = sbFluxo.toString().trimEnd()
            textSize = 13f
            setTextColor(context.getColor(R.color.luminous_ink))
        }
        layout.addView(tvFluxo)

        scroll.addView(layout)

        MaterialAlertDialogBuilder(context)
            .setTitle("Análise Financeira Completa")
            .setView(scroll)
            .setPositiveButton("Fechar", null)
            .show()
    }
}
