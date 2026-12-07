package br.com.luminous.wallet.ui.fragment

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R

class FamiliaFragment : Fragment(R.layout.fragment_familia) {
    companion object {
        const val EXTRA_PEDIR_ENTRADA = "pedir_entrada_familia"
        const val EXTRA_ENCONTRAR_FAMILIA = "encontrar_familia"
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val principal = requireActivity() as MainActivity
        val pacote = principal.packageName
        val entrada = Intent("$pacote.ABRIR_HOMOLOGACAO").setPackage(pacote).putExtra("modo_familia", true)
        val pedir = view.findViewById<View>(R.id.pedir_entrada_familia)
        val consultar = view.findViewById<View>(R.id.abrir_familia_remota)
        val encontrar = view.findViewById<View>(R.id.encontrar_familia)

        val disponivel = entrada.resolveActivity(principal.packageManager) != null
        view.findViewById<View>(R.id.familia_acesso_remoto).isVisible = disponivel
        view.findViewById<TextView>(R.id.familia_descricao).setText(
            if (disponivel) R.string.familia_descricao_homologacao else R.string.familia_apenas_homologacao
        )

        fun abrir(pedirEntrada: Boolean = false, buscar: Boolean = false) {
            val id = principal.viewModel.container.proprietarioId
            if (principal.viewModel.perfilDesbloqueado == id) {
                startActivity(Intent(entrada).putExtra("perfil_local", id)
                    .putExtra(EXTRA_PEDIR_ENTRADA, pedirEntrada).putExtra(EXTRA_ENCONTRAR_FAMILIA, buscar))
            }
        }

        pedir.setOnClickListener { abrir(pedirEntrada = true) }
        consultar.setOnClickListener { abrir() }
        encontrar.setOnClickListener { abrir(buscar = true) }

    }
}
