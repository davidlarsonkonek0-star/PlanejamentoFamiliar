package br.com.luminous.wallet.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import br.com.luminous.wallet.dominio.modelo.StatusFatura
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.databinding.FragmentCartoesBinding
import br.com.luminous.wallet.databinding.ItemCartaoBinding
import br.com.luminous.wallet.dominio.casodeuso.ResumoCartao
import br.com.luminous.wallet.dominio.casodeuso.ResumoFatura
import br.com.luminous.wallet.ui.DialogosHelper
import br.com.luminous.wallet.ui.WalletViewModel
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class CartoesFragment : Fragment() {

    private var _binding: FragmentCartoesBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WalletViewModel get() = (requireActivity() as MainActivity).viewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCartoesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnVoltarMovimento.setOnClickListener { (requireActivity() as MainActivity).voltarMovimento() }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner,
            object : androidx.activity.OnBackPressedCallback(false) {
                init {
                    viewLifecycleOwner.lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
                        override fun onResume(owner: androidx.lifecycle.LifecycleOwner) { isEnabled = true }
                        override fun onPause(owner: androidx.lifecycle.LifecycleOwner) { isEnabled = false }
                    })
                }
                override fun handleOnBackPressed() { (requireActivity() as MainActivity).voltarMovimento() }
            })

        binding.btnNovoCartao.setOnClickListener {
            DialogosHelper.abrirNovoCartao(requireContext(), viewModel)
        }

        binding.btnCompraParcelada.setOnClickListener {
            DialogosHelper.abrirCompraParcelada(requireContext(), viewModel)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collectLatest { estado ->
                    binding.progressLoading.visibility = if (!estado.dadosCarregados) View.VISIBLE else View.GONE
                    binding.containerCartoes.removeAllViews()
                    if (estado.cartoes.isEmpty()) {
                        binding.cardSemCartoes.visibility = View.VISIBLE
                    } else {
                        binding.cardSemCartoes.visibility = View.GONE
                        for (cartaoResumo in estado.cartoes) {
                            val itemBinding = ItemCartaoBinding.inflate(layoutInflater, binding.containerCartoes, false)
                            configurarCartao(itemBinding, cartaoResumo)
                            binding.containerCartoes.addView(itemBinding.root)
                        }
                    }
                }
            }
        }
    }

    private fun configurarCartao(itemBinding: ItemCartaoBinding, r: ResumoCartao) {
        itemBinding.tvNomeCartao.text = if (r.cartao.arquivado) "${r.cartao.nome} (Arquivado)" else r.cartao.nome
        itemBinding.tvDiasCartao.text = "Fecha dia ${r.cartao.diaFechamento} · Vence dia ${r.cartao.diaVencimento}"

        itemBinding.btnEditarCartao.setOnClickListener {
            DialogosHelper.abrirNovoCartao(requireContext(), viewModel, r.cartao)
        }

        itemBinding.tvLimiteDisponivel.text = MoedaUtils.formatarMoeda(r.limiteDisponivel)
        itemBinding.tvLimiteComprometido.text = "Comprometido: ${MoedaUtils.formatarMoeda(r.limiteComprometido)}"
        itemBinding.tvLimiteTotal.text = "Total: ${MoedaUtils.formatarMoeda(r.limiteTotal)}"

        val progresso = if (r.limiteTotal > 0) {
            ((r.limiteComprometido.toDouble() / r.limiteTotal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else 0
        itemBinding.progressLimite.progress = progresso

        val credito = r.faturas.sumOf { it.credito }
        itemBinding.tvCreditoCartao.visibility = if (credito > 0) View.VISIBLE else View.GONE
        itemBinding.tvCreditoCartao.text = "Crédito registrado · ${MoedaUtils.formatarMoeda(credito)}"
        val historico = r.faturas.filter { it.itens.isNotEmpty() }
        val abertas = historico.filter { it.restante > 0 }
        val container = itemBinding.containerFaturasCartao
        if (abertas.isEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = "Nenhuma fatura com valor em aberto."
                setTextColor(requireContext().getColor(R.color.luminous_muted))
            })
        }
        abertas.forEach { container.addView(criarViewFatura(it, r.cartao)) }
        if (historico.isNotEmpty()) {
            container.addView(MaterialButton(requireContext(), null, android.R.attr.borderlessButtonStyle).apply {
                text = "Ver faturas por mês"
                isAllCaps = false
                setTextColor(requireContext().getColor(R.color.luminous_teal))
                setOnClickListener {
                    val rotulos = historico.map {
                        "${DataUtils.formatarMesAno(it.fatura.mesReferencia)} · ${statusLegivel(it.fatura.status)}"
                    }.toTypedArray()
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(r.cartao.nome)
                        .setItems(rotulos) { _, indice ->
                            DialogosHelper.abrirDetalhesFatura(requireContext(), viewModel, r.cartao, historico[indice])
                        }
                        .setNegativeButton(R.string.fechar, null)
                        .show()
                }
            })
        }
    }

    private fun statusLegivel(status: StatusFatura): String = when (status) {
        StatusFatura.ABERTA -> "Aberta"
        StatusFatura.FECHADA -> "Fechada"
        StatusFatura.PARCIALMENTE_PAGA -> "Parcialmente paga"
        StatusFatura.PAGA -> "Paga"
    }

    private fun criarViewFatura(f: ResumoFatura, cartao: br.com.luminous.wallet.dominio.modelo.Cartao): View {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 8, 0, 8)
        }

        val linhaHeader = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val tvMes = TextView(requireContext()).apply {
            text = "Fatura ${DataUtils.formatarMesAnoCurto(f.fatura.mesReferencia)} (${statusLegivel(f.fatura.status)})"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvRestante = TextView(requireContext()).apply {
            text = "Restante: ${MoedaUtils.formatarMoeda(f.restante)}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(requireContext().getColor(R.color.color_fatura))
        }

        linhaHeader.addView(tvMes)
        linhaHeader.addView(tvRestante)
        layout.addView(linhaHeader)

        val tvDetalhe = TextView(requireContext()).apply {
            text = "Vence em ${DataUtils.formatarData(f.fatura.dataVencimento)} · Total: ${MoedaUtils.formatarMoeda(f.totalFatura)} · Pago: ${MoedaUtils.formatarMoeda(f.totalPago)}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.luminous_muted))
            textSize = 12f
        }
        layout.addView(tvDetalhe)

        layout.addView(MaterialButton(requireContext(), null, android.R.attr.borderlessButtonStyle).apply {
            text = "Detalhes e pagamento"
            isAllCaps = false
            setTextColor(requireContext().getColor(R.color.luminous_teal))
            setOnClickListener { DialogosHelper.abrirDetalhesFatura(requireContext(), viewModel, cartao, f) }
        })

        return layout
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
