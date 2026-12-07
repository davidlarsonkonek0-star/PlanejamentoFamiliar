package br.com.luminous.wallet.ui

import android.content.Context
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.casodeuso.MapeamentoCsv
import br.com.luminous.wallet.dominio.casodeuso.PreviaCsv
import br.com.luminous.wallet.dominio.casodeuso.TabelaCsv
import br.com.luminous.wallet.dominio.modelo.Conta
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ImportacaoCsvDialogos {
    fun abrir(context: Context, scope: CoroutineScope, vm: WalletViewModel, tabela: TabelaCsv, contas: List<Conta>) {
        val container = vm.container
        val useCase = container.importarCsvUseCase
        val corpo = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad / 2, pad, pad / 2)
        }
        fun seletor(rotulo: String, opcoes: List<String>, inicial: Int = 0): Spinner {
            val campo = Spinner(context).apply {
                contentDescription = rotulo
                minimumHeight = (48 * resources.displayMetrics.density).toInt()
                adapter = ArrayAdapter(context, R.layout.spinner_texto, android.R.id.text1, opcoes)
                setSelection(inicial)
            }
            corpo.addView(TextView(context).apply { text = rotulo })
            corpo.addView(campo)
            return campo
        }
        fun coluna(rotulo: String, sugerir: (String) -> Boolean) = seletor(
            rotulo, listOf("Sem coluna") + tabela.cabecalhos,
            tabela.cabecalhos.indexOfFirst { sugerir(it.lowercase()) } + 1
        )
        val conta = seletor("Conta de destino", contas.map { it.nome })
        val data = coluna("Data obrigatória") { it == "data" || it == "date" }
        val valor = coluna("Valor obrigatório") { it.startsWith("valor") || it == "amount" }
        val tipo = coluna("Tipo opcional. Sem coluna, o sinal do valor define o tipo.") { it == "tipo" }
        val descricao = coluna("Descrição opcional") { it.startsWith("descri") || it == "memo" }
        val categoria = coluna("Categoria opcional") { it == "categoria" }
        val situacao = coluna("Situação opcional") { it == "situacao" || it == "situação" }
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("Mapear colunas do CSV")
            .setView(ScrollView(context).apply { addView(corpo) })
            .setPositiveButton("Revisar", null)
            .setNegativeButton(R.string.cancelar, null)
            .create()
        dialog.show()
        val revisar = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        revisar.setOnClickListener {
            fun indice(campo: Spinner) = (campo.selectedItemPosition - 1).takeIf { it >= 0 }
            val id = contas[conta.selectedItemPosition].id
            val mapa = MapeamentoCsv(indice(data) ?: -1, indice(valor) ?: -1, indice(tipo), indice(descricao),
                indice(categoria), indice(situacao))
            revisar.isEnabled = false
            scope.launch {
                try {
                    val previa = withContext(Dispatchers.IO) { useCase.previa(tabela, mapa, id) }
                    if (!dialog.isShowing || vm.perfilDesbloqueado != container.proprietarioId) return@launch
                    val chave = java.util.UUID.randomUUID().toString()
                    mostrarPrevia(context, previa) { duplicatas ->
                        if (vm.perfilDesbloqueado != container.proprietarioId || !dialog.isShowing) return@mostrarPrevia
                        revisar.isEnabled = false
                        scope.launch {
                            try {
                                val count = withContext(Dispatchers.IO) {
                                    useCase.importar(tabela, mapa, id, previa, duplicatas, chave)
                                }
                                dialog.dismiss()
                                vm.carregarTudo()
                                Toast.makeText(context, "$count lançamentos importados.", Toast.LENGTH_LONG).show()
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (e: Exception) {
                                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                            } finally { revisar.isEnabled = true }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { Toast.makeText(context, e.message, Toast.LENGTH_LONG).show() }
                finally { revisar.isEnabled = true }
            }
        }
    }

    private fun mostrarPrevia(context: Context, previa: PreviaCsv, importar: (Set<Int>) -> Unit) {
        val duplicatas = previa.linhas.filter { it.duplicada }
        val novas = previa.linhas.size - duplicatas.size
        val texto = buildString {
            appendLine("$novas novos · ${duplicatas.size} possíveis duplicatas · ${previa.erros.size} inválidos")
            if (previa.erros.isNotEmpty()) {
                appendLine("Corrija as linhas inválidas ou volte ao mapeamento.")
                previa.erros.take(30).forEach { appendLine(it) }
            }
            previa.linhas.take(30).forEach { linha ->
                appendLine(rotuloLinha(linha))
                linha.categoriaNome?.let { appendLine("Categoria · $it") }
            }
            if (previa.linhas.size > 30) appendLine("Exibindo os primeiros 30 registros.")
        }
        MaterialAlertDialogBuilder(context)
            .setTitle("Prévia da importação")
            .setMessage(texto)
            .setNegativeButton("Voltar", null)
            .apply {
                if (previa.erros.isEmpty() && duplicatas.isNotEmpty()) {
                    setPositiveButton("Revisar duplicatas") { _, _ ->
                        escolherDuplicatas(context, novas, duplicatas, importar)
                    }
                    setNeutralButton("Ignorar duplicatas") { _, _ -> importar(emptySet()) }
                } else if (previa.erros.isEmpty() && novas > 0) {
                    setPositiveButton("Importar $novas") { _, _ -> importar(emptySet()) }
                }
            }.show()
    }

    private fun escolherDuplicatas(
        context: Context, novas: Int, linhas: List<br.com.luminous.wallet.dominio.casodeuso.LinhaCsv>,
        importar: (Set<Int>) -> Unit
    ) {
        val selecionadas = mutableSetOf<Int>()
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("Marque as duplicatas que deseja importar")
            .setMultiChoiceItems(linhas.map(::rotuloLinha).toTypedArray(), null) { caixa, indice, marcado ->
                if (marcado) selecionadas.add(linhas[indice].numero) else selecionadas.remove(linhas[indice].numero)
                (caixa as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).apply {
                    isEnabled = novas + selecionadas.size > 0
                    text = "Confirmar importação (${novas + selecionadas.size})"
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton("Confirmar importação ($novas)") { _, _ -> importar(selecionadas.toSet()) }
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = novas > 0
    }

    private fun rotuloLinha(linha: br.com.luminous.wallet.dominio.casodeuso.LinhaCsv): String = buildString {
        append("${linha.numero} · ${DataUtils.formatarData(linha.data)} · ${linha.tipo.name} · ${MoedaUtils.formatarMoeda(linha.valor)}")
        if (linha.duplicada) append(" · possível duplicata")
        linha.descricao?.let { append("\n").append(it.take(120)) }
    }
}
