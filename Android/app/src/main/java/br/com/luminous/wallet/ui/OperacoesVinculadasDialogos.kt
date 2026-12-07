package br.com.luminous.wallet.ui

import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.comum.MoneyTextWatcher
import br.com.luminous.wallet.dominio.casodeuso.ResumoCompromisso
import br.com.luminous.wallet.dominio.casodeuso.SolicitacaoParcelas
import br.com.luminous.wallet.dominio.modelo.Lancamento
import br.com.luminous.wallet.ui.DialogosHelper.criarContainer
import br.com.luminous.wallet.ui.DialogosHelper.criarEditText
import br.com.luminous.wallet.ui.DialogosHelper.criarSpinner
import br.com.luminous.wallet.ui.DialogosHelper.criarTextViewBody
import br.com.luminous.wallet.ui.DialogosHelper.escolherData
import br.com.luminous.wallet.ui.DialogosHelper.formulario
import br.com.luminous.wallet.ui.DialogosHelper.lerCentavos
import br.com.luminous.wallet.ui.DialogosHelper.pedirMotivo
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID

object OperacoesVinculadasDialogos {
    fun abrirCompromissos(activity: MainActivity, vm: WalletViewModel) {
        val itens = vm.estado.value.compromissos
        val builder = MaterialAlertDialogBuilder(activity).setTitle("Compromissos")
            .setNegativeButton(R.string.fechar, null)
        if (itens.isEmpty()) builder.setMessage("Cadastre uma despesa prevista em conta para acompanhar os pagamentos.")
        else builder.setItems(itens.map {
            "${it.compromisso.descricao ?: "Despesa prevista"} · ${DataUtils.formatarData(it.compromisso.data)}\n" +
                "${situacao(it)} · ${MoedaUtils.formatarMoeda(it.saldoAberto)} em aberto"
        }.toTypedArray()) { _, i -> detalharCompromisso(activity, vm, itens[i]) }
        builder.show()
    }

    fun detalharCompromisso(activity: MainActivity, vm: WalletViewModel, item: ResumoCompromisso) {
        val contas = vm.estado.value.todasContas.associateBy { it.id }
        val compromisso = item.compromisso
        val texto = buildString {
            appendLine(situacao(item))
            appendLine("Vencimento original · ${DataUtils.formatarData(compromisso.data)}")
            appendLine("Valor original · ${MoedaUtils.formatarMoeda(compromisso.valor)}")
            appendLine("Principal pago · ${MoedaUtils.formatarMoeda(item.principalPago)}")
            appendLine("Em aberto · ${MoedaUtils.formatarMoeda(item.saldoAberto)}")
            item.pagamentos.forEach { pagamento ->
                appendLine()
                appendLine("${DataUtils.formatarData(pagamento.data)} · ${contas[pagamento.contaId]?.nome.orEmpty()}")
                appendLine("Principal ${MoedaUtils.formatarMoeda(pagamento.valor)} · Encargos ${MoedaUtils.formatarMoeda(pagamento.encargos)}")
            }
        }
        MaterialAlertDialogBuilder(activity)
            .setTitle(compromisso.descricao ?: "Despesa prevista")
            .setMessage(texto)
            .setNegativeButton(R.string.fechar, null)
            .apply {
                if (item.saldoAberto > 0) {
                    setPositiveButton("Registrar pagamento") { _, _ -> pagarCompromisso(activity, vm, item) }
                    setNeutralButton("Cancelar saldo aberto") { _, _ ->
                        pedirMotivo(activity, "Cancelar saldo aberto") { motivo ->
                            vm.cancelarCompromisso(compromisso.id, motivo) {
                                Toast.makeText(activity, "Saldo em aberto cancelado.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }.show()
    }

    private fun pagarCompromisso(activity: MainActivity, vm: WalletViewModel, item: ResumoCompromisso) {
        val contas = vm.estado.value.contas
        if (contas.isEmpty()) {
            Toast.makeText(activity, "Cadastre uma conta ativa.", Toast.LENGTH_SHORT).show()
            return
        }
        val layout = criarContainer(activity)
        val conta = criarSpinner(activity).apply {
            contentDescription = "Conta que pagou"
            adapter = ArrayAdapter(activity, R.layout.spinner_texto, android.R.id.text1, contas.map { it.nome })
            setSelection(contas.indexOfFirst { it.id == item.compromisso.contaId }.coerceAtLeast(0))
        }
        val principal = dinheiro(activity, "Principal pago (R$)", item.saldoAberto)
        val encargos = dinheiro(activity, "Encargos opcionais (R$)")
        var data = LocalDate.now()
        val dia = botaoData(activity, "Data do pagamento", data) { data = it }
        val total = criarTextViewBody(activity, "")
        fun atualizar() {
            val soma = runCatching { Math.addExact(MoedaUtils.converterTextoParaCentavos(principal.text.toString()),
                MoedaUtils.converterTextoParaCentavos(encargos.text.toString())) }.getOrNull()
            total.text = soma?.let { "Débito na conta · ${MoedaUtils.formatarMoeda(it)}" }.orEmpty()
        }
        principal.doAfterTextChanged { atualizar() }
        encargos.doAfterTextChanged { atualizar() }
        atualizar()
        listOf(criarTextViewBody(activity, "Em aberto · ${MoedaUtils.formatarMoeda(item.saldoAberto)}"), conta,
            principal, encargos, dia, total).forEach { layout.addView(it) }
        val chave = UUID.randomUUID().toString()
        formulario(activity, "Pagamento de compromisso", layout, "Confirmar pagamento") { dialog ->
            val valor = lerCentavos(activity, principal.text.toString()) ?: return@formulario
            val taxa = lerCentavos(activity, encargos.text.toString()) ?: return@formulario
            if (valor !in 1..item.saldoAberto) {
                principal.error = "Informe um valor positivo até o saldo em aberto."
                return@formulario
            }
            if (data > LocalDate.now()) {
                dia.error = "Selecione a data efetiva do pagamento."
                return@formulario
            }
            vm.pagarCompromisso(item.compromisso.id, contas[conta.selectedItemPosition].id, valor, taxa, data, chave) {
                dialog.dismiss()
                Toast.makeText(activity, "Pagamento registrado.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun editarParcelas(activity: MainActivity, vm: WalletViewModel, parcela: Lancamento, vencimento: LocalDate?) =
        prepararParcelas(activity, vm, parcela, vencimento ?: parcela.data, cancelar = false)

    fun cancelarParcelas(activity: MainActivity, vm: WalletViewModel, parcela: Lancamento) =
        prepararParcelas(activity, vm, parcela, parcela.data, cancelar = true)

    private fun prepararParcelas(activity: MainActivity, vm: WalletViewModel, parcela: Lancamento, base: LocalDate, cancelar: Boolean) {
        val layout = criarContainer(activity)
        val seguintes = MaterialSwitch(activity).apply { text = "Esta e as parcelas futuras seguintes" }
        layout.addView(seguintes)
        val motivo = criarEditText(activity, "Motivo")
        val valor = if (cancelar) null else dinheiro(activity, "Novo valor por parcela (R$)", parcela.valor)
        var data = base
        if (valor != null) {
            layout.addView(valor)
            layout.addView(botaoData(activity, if (parcela.cartaoId == null) "Novo vencimento" else "Mês do vencimento", base) { data = it })
        }
        layout.addView(motivo)
        formulario(activity, if (cancelar) "Cancelar parcelas" else "Editar parcelas", layout, "Revisar") { dialog ->
            val centavos = if (valor != null) lerCentavos(activity, valor.text.toString()) ?: return@formulario else null
            val razao = motivo.text.toString().trim()
            if (razao.isEmpty()) {
                motivo.error = "Informe o motivo."
                return@formulario
            }
            val pedido = SolicitacaoParcelas(parcela.id, seguintes.isChecked, centavos, if (cancelar) null else data)
            val container = vm.container
            activity.lifecycleScope.launch {
                try {
                    val previa = withContext(Dispatchers.IO) { container.gerenciarParcelasUseCase.prever(pedido) }
                    if (!dialog.isShowing || vm.perfilDesbloqueado != container.proprietarioId) return@launch
                    val linhas = previa.mudancas.joinToString("\n\n") { mudanca ->
                        "Parcela ${mudanca.parcela.numeroParcela}/${mudanca.parcela.totalParcelas}\n" +
                            "${MoedaUtils.formatarMoeda(mudanca.valorAtual)} · ${DataUtils.formatarData(mudanca.vencimentoOriginal)} → " +
                            (if (cancelar) "encerrar saldo aberto" else
                                "${MoedaUtils.formatarMoeda(mudanca.novoValor)} · ${DataUtils.formatarData(mudanca.novoVencimento)}") +
                            (mudanca.impedimento?.let { "\n$it" }
                                ?: if (mudanca.retificarFatura) "\nLançar retificação no histórico da fatura." else "")
                    }
                    MaterialAlertDialogBuilder(activity).setTitle("Prévia das parcelas")
                        .setMessage(linhas).setNegativeButton("Voltar", null)
                        .apply {
                            if (previa.mudancas.isNotEmpty() && previa.mudancas.none { it.impedimento != null }) {
                                setPositiveButton(R.string.confirmar) { _, _ ->
                                    vm.aplicarParcelas(previa, razao, UUID.randomUUID().toString()) {
                                        dialog.dismiss()
                                        Toast.makeText(activity, "Alterações registradas.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }.show()
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { Toast.makeText(activity, e.message, Toast.LENGTH_LONG).show() }
            }
        }
    }

    fun retificarFatura(activity: MainActivity, vm: WalletViewModel, compra: Lancamento, estorno: Boolean) {
        val layout = criarContainer(activity)
        val valor = dinheiro(activity, "Valor do evento (R$)")
        val motivo = criarEditText(activity, "Motivo")
        var data = LocalDate.now()
        listOf(criarTextViewBody(activity, "Compra original · ${MoedaUtils.formatarMoeda(compra.valor)}"),
            valor, motivo, botaoData(activity, "Data do evento", data) { data = it }).forEach { layout.addView(it) }
        val chave = UUID.randomUUID().toString()
        formulario(activity, if (estorno) "Registrar estorno" else "Registrar acréscimo", layout, "Confirmar") { dialog ->
            val centavos = lerCentavos(activity, valor.text.toString()) ?: return@formulario
            if (centavos <= 0) valor.error = "Informe um valor maior que zero."
            else if (motivo.text.isNullOrBlank()) motivo.error = "Informe o motivo."
            else vm.retificarFatura(compra.id, centavos, estorno, motivo.text.toString(), data, chave) {
                dialog.dismiss()
                Toast.makeText(activity, "Evento registrado.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dinheiro(activity: MainActivity, rotulo: String, inicial: Long? = null) =
        criarEditText(activity, rotulo, InputType.TYPE_CLASS_NUMBER).apply {
            addTextChangedListener(MoneyTextWatcher(this))
            inicial?.let { setText(MoedaUtils.formatarMoeda(it)) }
        }

    private fun botaoData(activity: MainActivity, rotulo: String, inicial: LocalDate, mudar: (LocalDate) -> Unit) =
        MaterialButton(activity).apply {
            var selecionada = inicial
            text = "$rotulo · ${DataUtils.formatarData(selecionada)}"
            setOnClickListener {
                escolherData(activity, selecionada) { data ->
                    selecionada = data
                    text = "$rotulo · ${DataUtils.formatarData(data)}"
                    mudar(data)
                }
            }
        }

    private fun situacao(item: ResumoCompromisso): String = when {
        item.compromisso.excluido -> "Cancelado"
        item.saldoAberto == 0L -> "Quitado"
        item.compromisso.data < LocalDate.now() -> "Em atraso"
        item.principalPago > 0 -> "Pago em parte"
        else -> "Previsto"
    }
}
