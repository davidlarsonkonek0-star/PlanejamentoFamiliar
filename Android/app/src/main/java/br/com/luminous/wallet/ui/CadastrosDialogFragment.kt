package br.com.luminous.wallet.ui

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.databinding.DialogListaCadastrosBinding
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import androidx.core.view.isEmpty

class CadastrosDialogFragment : DialogFragment() {
    private val vm get() = (requireActivity() as MainActivity).viewModel
    private var campos: DialogListaCadastrosBinding? = null
    private val tipoCadastro get() = requireArguments().getString("tipo") ?: "conta"
    private var arquivadas = false

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); arquivadas = savedInstanceState?.getBoolean("arquivadas") ?: false }
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogListaCadastrosBinding.inflate(layoutInflater)
        campos = b
        val isCat = tipoCadastro == "categoria"
        val isCartao = tipoCadastro == "cartao"
        b.btnNovoCadastro.text = when {
            isCat -> getString(R.string.nova_categoria)
            isCartao -> "Novo Cartão"
            else -> getString(R.string.nova_conta)
        }
        b.btnNovoCadastro.setOnClickListener {
            if (isCartao) {
                dismiss()
                DialogosHelper.abrirNovoCartao(requireContext(), vm)
            } else {
                abrir(null)
            }
        }
        b.cbArquivadas.isChecked = arquivadas
        b.cbArquivadas.setOnCheckedChangeListener { _, marcado -> arquivadas = marcado; renderizar(vm.estado.value) }
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { vm.estado.collect { renderizar(it) } } }
        val titulo = when {
            isCat -> getString(R.string.categorias)
            isCartao -> "Cartões de Crédito"
            else -> getString(R.string.contas)
        }
        return com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(titulo)
            .setView(b.root).setPositiveButton(R.string.fechar, null).create()
    }

    private fun abrir(id: String?) {
        val e = vm.estado.value
        val dialog = if (tipoCadastro == "categoria") CadastroDialogFragment.categoria(e.todasCategorias.firstOrNull { it.id == id })
        else CadastroDialogFragment.conta(e.todasContas.firstOrNull { it.id == id })
        if (parentFragmentManager.findFragmentByTag("cadastro") == null) dialog.show(parentFragmentManager, "cadastro")
    }

    private fun renderizar(e: EstadoGeral) {
        val b = campos ?: return
        b.listaCadastros.removeAllViews()
        val isCat = tipoCadastro == "categoria"
        val isCartao = tipoCadastro == "cartao"

        val linhas = when {
            isCat -> e.todasCategorias.map { Triple(it.id, it.nome, it.arquivada) }
            isCartao -> e.todosCartoes.map { Triple(it.id, it.nome, it.arquivado) }
            else -> e.todasContas.map { Triple(it.id, it.nome, it.arquivada) }
        }

        linhas.filter { arquivadas || !it.third }.forEach { (id, nome, arquivada) ->
            val linha = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 12, 0, 12) }
            linha.addView(TextView(requireContext()).apply {
                text = if (arquivada) getString(R.string.nome_arquivado, nome) else nome
                textSize = 16f
                setTextColor(requireContext().getColor(R.color.luminous_ink))
            })
            linha.addView(TextView(requireContext()).apply {
                text = when {
                    isCat -> resources.getStringArray(R.array.tipos_categoria)[e.todasCategorias.first { it.id == id }.tipo.ordinal]
                    isCartao -> {
                        val cartao = e.todosCartoes.first { it.id == id }
                        "Limite: ${br.com.luminous.wallet.comum.MoedaUtils.formatarMoeda(cartao.limite)} · Fecha dia ${cartao.diaFechamento}"
                    }
                    else -> resources.getStringArray(R.array.tipos_conta)[e.todasContas.first { it.id == id }.tipo.ordinal]
                }
                setTextColor(requireContext().getColor(R.color.luminous_muted))
            })
            val ampliado = resources.configuration.fontScale >= 1.3f
            val botoes = LinearLayout(requireContext()).apply { orientation = if (ampliado) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL }
            fun botao(texto: Int, acao: () -> Unit) = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                setText(texto); minHeight = (48 * resources.displayMetrics.density).toInt()
                layoutParams = if (ampliado) LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                else LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener { acao() }
            }
            if (!isCartao) {
                botoes.addView(botao(R.string.editar) { abrir(id) })
            }
            botoes.addView(botao(if (arquivada) R.string.reativar else R.string.arquivar) {
                com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(if (arquivada) R.string.reativar else R.string.arquivar)
                    .setMessage(if (arquivada) getString(R.string.confirmar_reativacao, nome) else getString(R.string.confirmar_arquivo, nome))
                    .setPositiveButton(R.string.confirmar) { _, _ -> vm.arquivarCadastro(tipoCadastro, id, !arquivada) }
                    .setNegativeButton(R.string.cancelar, null).show()
            })
            linha.addView(botoes); b.listaCadastros.addView(linha)
        }
        b.tvCadastroVazio.visibility = if (b.listaCadastros.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onSaveInstanceState(outState: Bundle) { outState.putBoolean("arquivadas", arquivadas); super.onSaveInstanceState(outState) }
    override fun onDestroyView() { campos = null; super.onDestroyView() }
    companion object { 
        fun novo(tipo: String) = CadastrosDialogFragment().apply { arguments = Bundle().apply { putString("tipo", tipo) } }
        fun novo(categoria: Boolean) = novo(if (categoria) "categoria" else "conta")
    }
}
