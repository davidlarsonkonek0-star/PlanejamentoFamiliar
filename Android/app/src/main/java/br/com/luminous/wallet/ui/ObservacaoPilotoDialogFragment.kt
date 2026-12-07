package br.com.luminous.wallet.ui

import android.app.Dialog
import android.os.Bundle
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import br.com.luminous.wallet.R
import br.com.luminous.wallet.databinding.DialogObservacaoPilotoBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

class ObservacaoPilotoDialogFragment : DialogFragment() {
    private lateinit var chave: String
    private var campos: DialogObservacaoPilotoBinding? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chave = savedInstanceState?.getString("chave") ?: java.util.UUID.randomUUID().toString()
    }
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogObservacaoPilotoBinding.inflate(layoutInflater)
        campos = b
        b.spTelaPiloto.adapter = ArrayAdapter(requireContext(), R.layout.spinner_texto, android.R.id.text1, resources.getStringArray(R.array.telas_piloto))
        b.spImpactoPiloto.adapter = ArrayAdapter(requireContext(), R.layout.spinner_texto, android.R.id.text1, resources.getStringArray(R.array.impactos_piloto))
        b.etRelatoPiloto.setText(savedInstanceState?.getString("relato").orEmpty())
        b.spTelaPiloto.setSelection(savedInstanceState?.getInt("tela") ?: 0)
        b.spImpactoPiloto.setSelection(savedInstanceState?.getInt("impacto") ?: 0)
        val dialog = com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.anotar_observacao).setView(b.root)
            .setPositiveButton(R.string.salvar, null).setNegativeButton(R.string.cancelar, null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val relato = b.etRelatoPiloto.text.toString()
                if (relato.isBlank()) { b.etRelatoPiloto.error = getString(R.string.observacao_vazia); return@setOnClickListener }
                val diario = DiarioPiloto(requireContext())
                val tela = b.spTelaPiloto.selectedItem.toString()
                val impacto = b.spImpactoPiloto.selectedItem.toString()
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = false
                lifecycleScope.launch {
                    try {
                        withContext(Dispatchers.IO) { diario.registrar(tela, impacto, relato, chave) }
                        parentFragmentManager.setFragmentResult("observacao_salva", Bundle())
                        dismiss()
                    } catch (e: CancellationException) { throw e
                    } catch (e: Exception) {
                        b.etRelatoPiloto.error = getString(R.string.falha_observacao)
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                    }
                }
            }
        }
        return dialog
    }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("chave", chave)
        campos?.let { outState.putString("relato", it.etRelatoPiloto.text.toString()); outState.putInt("tela", it.spTelaPiloto.selectedItemPosition); outState.putInt("impacto", it.spImpactoPiloto.selectedItemPosition) }
        super.onSaveInstanceState(outState)
    }
    override fun onDestroyView() { campos = null; super.onDestroyView() }
}
