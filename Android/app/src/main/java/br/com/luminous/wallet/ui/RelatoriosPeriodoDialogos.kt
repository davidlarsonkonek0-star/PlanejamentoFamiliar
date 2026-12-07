package br.com.luminous.wallet.ui

import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.casodeuso.PeriodoRelatorio
import br.com.luminous.wallet.ui.DialogosHelper.criarContainer
import br.com.luminous.wallet.ui.DialogosHelper.criarSpinner
import br.com.luminous.wallet.ui.DialogosHelper.criarTextViewLabel
import br.com.luminous.wallet.ui.DialogosHelper.escolherData
import br.com.luminous.wallet.ui.DialogosHelper.formulario
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

object RelatoriosPeriodoDialogos {
    fun abrir(activity: MainActivity, vm: WalletViewModel) {
        val estado = vm.estado.value
        val container = vm.container
        val layout = criarContainer(activity)
        fun seletor(rotulo: String, opcoes: List<String>) = criarSpinner(activity).apply {
            contentDescription = rotulo
            adapter = ArrayAdapter(activity, R.layout.spinner_texto, android.R.id.text1, opcoes)
            layout.addView(criarTextViewLabel(activity, rotulo))
            layout.addView(this)
        }
        val periodo = seletor("Período", listOf("Mensal", "Trimestral", "Anual"))
        var referencia = estado.mesSelecionado
        layout.addView(MaterialButton(activity).apply {
            text = DataUtils.formatarMesAno(referencia)
            contentDescription = "Escolher mês de referência"
            setOnClickListener {
                escolherData(activity, referencia.atDay(1)) {
                    referencia = YearMonth.from(it)
                    text = DataUtils.formatarMesAno(referencia)
                    contentDescription = "Mês de referência · $text"
                }
            }
        })
        val conta = seletor("Conta", listOf("Todas as contas") + estado.todasContas.map { it.nome })
        val categoria = seletor("Categoria", listOf("Todas as categorias") + estado.todasCategorias.map { it.nome })
        formulario(activity, "Relatório por período", layout, "Consultar") { dialog ->
            val faixa = PeriodoRelatorio.entries[periodo.selectedItemPosition]
            val mes = referencia
            val contaId = estado.todasContas.getOrNull(conta.selectedItemPosition - 1)?.id
            val categoriaId = estado.todasCategorias.getOrNull(categoria.selectedItemPosition - 1)?.id
            val consultar = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            consultar.isEnabled = false
            activity.lifecycleScope.launch {
                try {
                    val relatorio = withContext(Dispatchers.IO) {
                        container.relatoriosUseCase.relatorioPeriodo(mes, faixa, contaId, categoriaId)
                    }
                    if (!dialog.isShowing || vm.perfilDesbloqueado != container.proprietarioId) return@launch
                    val texto = buildString {
                        appendLine("Receitas · ${MoedaUtils.formatarMoeda(relatorio.receitas)}")
                        appendLine("Despesas por competência · ${MoedaUtils.formatarMoeda(relatorio.despesas)}")
                        appendLine("Saídas elegíveis de caixa · ${MoedaUtils.formatarMoeda(relatorio.saidasCaixa)}")
                        appendLine("Resultado por competência · ${MoedaUtils.formatarMoeda(relatorio.receitas - relatorio.despesas)}")
                        if (contaId != null) appendLine("Conta selecionada · compras em cartão entram na visão geral.")
                        if (categoriaId != null) appendLine("Categoria selecionada · faturas entram no caixa geral.")
                        for (linha in relatorio.meses) {
                            appendLine()
                            appendLine(DataUtils.formatarMesAno(linha.mes))
                            appendLine("Receitas ${MoedaUtils.formatarMoeda(linha.receitas)}")
                            appendLine("Despesas ${MoedaUtils.formatarMoeda(linha.despesas)}")
                            appendLine("Caixa ${MoedaUtils.formatarMoeda(linha.saidasCaixa)}")
                        }
                        if (relatorio.categorias.isNotEmpty()) appendLine("\nDespesas por categoria")
                        relatorio.categorias.forEach { (nome, valor) -> appendLine("$nome · ${MoedaUtils.formatarMoeda(valor)}") }
                    }
                    MaterialAlertDialogBuilder(activity).setTitle("Resultado do período").setMessage(texto.trimEnd())
                        .setPositiveButton(R.string.fechar, null).show()
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { Toast.makeText(activity, e.message, Toast.LENGTH_LONG).show() }
                finally { consultar.isEnabled = true }
            }
        }
    }
}
