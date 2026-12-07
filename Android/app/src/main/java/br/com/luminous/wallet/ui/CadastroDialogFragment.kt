package br.com.luminous.wallet.ui

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.databinding.DialogCadastroBinding
import br.com.luminous.wallet.dominio.modelo.Categoria
import br.com.luminous.wallet.dominio.modelo.Conta
import kotlinx.coroutines.launch
import java.util.UUID

class CadastroDialogFragment : DialogFragment() {
    private val vm get() = (requireActivity() as MainActivity).viewModel
    private var campos: DialogCadastroBinding? = null
    private lateinit var chave: String
    private var nome = ""
    private var saldo = ""
    private var tipo = 0
    private val categoria get() = requireArguments().getBoolean("categoria")
    private val id get() = requireArguments().getString("id")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chave = savedInstanceState?.getString("chave") ?: UUID.randomUUID().toString()
        nome = savedInstanceState?.getString("nome") ?: arguments?.getString("nome").orEmpty()
        saldo = savedInstanceState?.getString("saldo") ?: if (id != null) "0,00" else ""
        tipo = savedInstanceState?.getInt("tipo") ?: requireArguments().getInt("tipo")
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogCadastroBinding.inflate(layoutInflater)
        campos = b
        b.etSaldoCadastro.addTextChangedListener(br.com.luminous.wallet.comum.MoneyTextWatcher(b.etSaldoCadastro))
        if (nome.isNotEmpty()) b.etNomeCadastro.setText(nome)
        if (saldo.isNotEmpty()) b.etSaldoCadastro.setText(saldo)
        b.labelSaldoCadastro.visibility = if (!categoria && id == null) View.VISIBLE else View.GONE
        b.etSaldoCadastro.visibility = b.labelSaldoCadastro.visibility
        b.tvAjudaCadastro.setText(when {
            categoria -> R.string.ajuda_categoria
            id != null -> R.string.ajuda_editar_conta
            else -> R.string.ajuda_primeira_conta
        })
        b.spTipoCadastro.adapter = ArrayAdapter(requireContext(), R.layout.spinner_texto, android.R.id.text1,
            resources.getStringArray(if (categoria) R.array.tipos_categoria else R.array.tipos_conta))
        b.spTipoCadastro.setSelection(tipo)
        b.spTipoCadastro.isEnabled = !categoria || id == null
        val titulo = when {
            categoria && id == null -> R.string.nova_categoria
            categoria -> R.string.editar_categoria
            id == null -> R.string.nova_conta
            else -> R.string.editar_conta
        }
        val dialog = com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(titulo).setView(b.root)
            .setPositiveButton(R.string.salvar, null).setNegativeButton(R.string.cancelar, null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                capturar()
                b.tvErroCadastro.visibility = View.GONE
                vm.salvarCadastro(chave, categoria, id, nome, tipo, saldo)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.carregando.collect { ocupado -> (getDialog() as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = !ocupado } }
                launch { vm.resultadoFormulario.collect { resultado ->
                    if (resultado?.chave == chave) {
                        if (resultado.sucesso && !parentFragmentManager.isStateSaved) dismiss()
                        else if (!resultado.sucesso) campos?.tvErroCadastro?.apply { text = resultado.mensagem; visibility = View.VISIBLE }
                    }
                } }
            }
        }
        return dialog
    }

    private fun capturar() { campos?.let { nome = it.etNomeCadastro.text.toString(); saldo = it.etSaldoCadastro.text.toString(); tipo = it.spTipoCadastro.selectedItemPosition } }
    override fun onSaveInstanceState(outState: Bundle) {
        capturar(); outState.putString("chave", chave); outState.putString("nome", nome)
        outState.putString("saldo", saldo); outState.putInt("tipo", tipo)
        super.onSaveInstanceState(outState)
    }
    override fun onDestroyView() { capturar(); campos = null; super.onDestroyView() }

    companion object {
        fun conta(conta: Conta? = null) = CadastroDialogFragment().apply { arguments = Bundle().apply {
            putBoolean("categoria", false); putString("id", conta?.id); putString("nome", conta?.nome); putInt("tipo", conta?.tipo?.ordinal ?: 0)
        } }
        fun categoria(cat: Categoria? = null) = CadastroDialogFragment().apply { arguments = Bundle().apply {
            putBoolean("categoria", true); putString("id", cat?.id); putString("nome", cat?.nome); putInt("tipo", cat?.tipo?.ordinal ?: 1)
        } }
    }
}
