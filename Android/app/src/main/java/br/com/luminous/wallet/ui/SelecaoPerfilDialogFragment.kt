package br.com.luminous.wallet.ui

import android.app.Dialog
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import br.com.luminous.wallet.comum.SegurancaUtils
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SelecaoPerfilDialogFragment : DialogFragment() {
    companion object {
        const val RESULTADO = "perfil_selecionado"
        const val ID = "proprietario_id"
        const val NOVO = "novo_perfil"

        fun novo(primeiroAcesso: Boolean) = SelecaoPerfilDialogFragment().apply {
            isCancelable = !primeiroAcesso
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val perfis = SegurancaUtils.perfis(requireContext())
        return MaterialAlertDialogBuilder(requireContext())
            .setTitle("Escolher perfil pessoal")
            .setItems(perfis.map { it.nomeExibicao }.toTypedArray()) { _, indice ->
                parentFragmentManager.setFragmentResult(RESULTADO, bundleOf(ID to perfis[indice].id))
            }
            .setPositiveButton("Criar outro perfil") { _, _ ->
                parentFragmentManager.setFragmentResult(RESULTADO, bundleOf(NOVO to true))
            }
            .create()
    }
}
