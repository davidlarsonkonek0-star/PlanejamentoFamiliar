package br.com.luminous.wallet.ui.fragment

import kotlin.math.roundToInt

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.databinding.FragmentPlanejarBinding
import br.com.luminous.wallet.databinding.ItemMetaBinding
import br.com.luminous.wallet.databinding.ItemOrcamentoBinding
import br.com.luminous.wallet.dominio.casodeuso.ItemMeta
import br.com.luminous.wallet.dominio.casodeuso.ItemOrcamento
import br.com.luminous.wallet.ui.DialogosHelper
import br.com.luminous.wallet.ui.WalletViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class PlanejarFragment : Fragment() {

    private var _binding: FragmentPlanejarBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WalletViewModel get() = (requireActivity() as MainActivity).viewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPlanejarBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnCopiarAnterior.setOnClickListener {
            viewModel.copiarOrcamentoAnterior()
        }

        binding.btnDefinirOrcamento.setOnClickListener {
            DialogosHelper.abrirDefinirOrcamento(requireContext(), viewModel)
        }

        binding.btnNovaMeta.setOnClickListener {
            DialogosHelper.abrirNovaMeta(requireContext(), viewModel)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collectLatest { estado ->
                    binding.progressLoading.visibility = if (!estado.dadosCarregados) View.VISIBLE else View.GONE

                    // Orçamentos
                    binding.containerOrcamentos.removeAllViews()
                    if (estado.orcamentos.isEmpty()) {
                        binding.cardSemOrcamentos.visibility = View.VISIBLE
                    } else {
                        binding.cardSemOrcamentos.visibility = View.GONE
                        for (orc in estado.orcamentos) {
                            val itemBinding = ItemOrcamentoBinding.inflate(layoutInflater, binding.containerOrcamentos, false)
                            configurarOrcamento(itemBinding, orc)
                            binding.containerOrcamentos.addView(itemBinding.root)
                        }
                    }

                    // Metas
                    binding.containerMetas.removeAllViews()
                    if (estado.metas.isEmpty()) {
                        binding.cardSemMetas.visibility = View.VISIBLE
                    } else {
                        binding.cardSemMetas.visibility = View.GONE
                        for (meta in estado.metas) {
                            val itemBinding = ItemMetaBinding.inflate(layoutInflater, binding.containerMetas, false)
                            configurarMeta(itemBinding, meta)
                            binding.containerMetas.addView(itemBinding.root)
                        }
                    }
                }
            }
        }
    }

    private fun configurarOrcamento(itemBinding: ItemOrcamentoBinding, o: ItemOrcamento) {
        itemBinding.tvCategoriaNome.text = o.categoria.nome
        val pct = o.percentualUso.roundToInt()
        itemBinding.tvPercentualUso.text = "$pct%"
        itemBinding.progressOrcamento.progress = pct.coerceIn(0, 100)

        itemBinding.tvGastoDetalhado.text = "Gasto: ${MoedaUtils.formatarMoeda(o.gastoTotal)} · Limite: ${MoedaUtils.formatarMoeda(o.limite)}"

        // RN-16: Alerta visual a partir de 80% e ultrapassado acima de 100%
        if (o.ultrapassado) {
            val ultrapassou = o.gastoTotal - o.limite
            itemBinding.tvAlertaTexto.visibility = View.VISIBLE
            itemBinding.tvAlertaTexto.text = "Ultrapassado em ${MoedaUtils.formatarMoeda(ultrapassou)}"
            itemBinding.tvAlertaTexto.setTextColor(requireContext().getColor(R.color.budget_exceeded))
            itemBinding.progressOrcamento.setIndicatorColor(requireContext().getColor(R.color.budget_exceeded))
        } else if (o.alerta80) {
            itemBinding.tvAlertaTexto.visibility = View.VISIBLE
            itemBinding.tvAlertaTexto.text = "Alerta: $pct% do limite"
            itemBinding.tvAlertaTexto.setTextColor(requireContext().getColor(R.color.budget_warning))
            itemBinding.progressOrcamento.setIndicatorColor(requireContext().getColor(R.color.budget_warning))
        } else {
            itemBinding.tvAlertaTexto.visibility = View.GONE
            itemBinding.progressOrcamento.setIndicatorColor(requireContext().getColor(R.color.luminous_teal))
        }
    }

    private fun configurarMeta(itemBinding: ItemMetaBinding, m: ItemMeta) {
        itemBinding.tvMetaNome.text = m.meta.nome
        val pct = m.progressoPercentual.roundToInt()
        itemBinding.tvMetaProgresso.text = "$pct%"
        itemBinding.progressMeta.progress = pct

        itemBinding.tvMetaValores.text = "Guardado: ${MoedaUtils.formatarMoeda(m.valorAportado)} de ${MoedaUtils.formatarMoeda(m.valorAlvo)}"

        if (m.valorMensalSugerido != null && m.valorMensalSugerido > 0) {
            itemBinding.tvMetaSugerido.visibility = View.VISIBLE
            itemBinding.tvMetaSugerido.text = "Sugerido: ${MoedaUtils.formatarMoeda(m.valorMensalSugerido)}/mês"
        } else {
            itemBinding.tvMetaSugerido.visibility = View.GONE
        }

        itemBinding.btnEditarMeta.setOnClickListener { DialogosHelper.abrirEditarMeta(requireContext(), viewModel, m.meta) }
        itemBinding.btnRegistrarAporte.setOnClickListener {
            DialogosHelper.abrirRegistrarAporte(requireContext(), viewModel, m.meta.id)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
