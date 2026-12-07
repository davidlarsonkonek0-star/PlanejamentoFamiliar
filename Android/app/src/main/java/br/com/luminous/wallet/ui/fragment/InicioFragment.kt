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
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.databinding.FragmentInicioBinding
import br.com.luminous.wallet.databinding.ItemLancamentoBinding
import br.com.luminous.wallet.dominio.modelo.StatusLancamento
import br.com.luminous.wallet.dominio.modelo.TipoLancamento
import br.com.luminous.wallet.ui.DialogosHelper
import br.com.luminous.wallet.ui.WalletViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.core.view.isVisible

class InicioFragment : Fragment() {

    private var _binding: FragmentInicioBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WalletViewModel get() = (requireActivity() as MainActivity).viewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentInicioBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (resources.configuration.fontScale >= 1.3f) {
            binding.rowResumoMes.orientation = android.widget.LinearLayout.VERTICAL
            for (i in 0 until binding.rowResumoMes.childCount) {
                binding.rowResumoMes.getChildAt(i).layoutParams = android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (8 * resources.displayMetrics.density).toInt() }
            }
        }
        binding.btnNovoLancamento.setOnClickListener {
            DialogosHelper.abrirNovoLancamento(requireContext(), viewModel)
        }

        binding.btnPrimeiraConta.setOnClickListener { DialogosHelper.abrirNovaConta(requireContext()) }

        binding.btnVerTodos.setOnClickListener {
            // Navega para aba Lançamentos via Activity
            (activity as? MainActivity)?.navegarParaAba(R.id.nav_lancamentos)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collectLatest { estado ->
                    val precisaConta = estado.dadosCarregados && estado.todasContas.isEmpty()
                    if (binding.cardPrimeiraConta.isVisible && !precisaConta) binding.root.post { _binding?.root?.scrollTo(0, 0) }
                    binding.cardPrimeiraConta.visibility = if (precisaConta) View.VISIBLE else View.GONE
                    binding.tvMesInicio.text = DataUtils.formatarMesAno(estado.mesSelecionado)
                    val resumo = estado.resumoGeral
                    if (resumo == null) {
                        binding.tvAvisoSaldo.visibility = View.GONE
                        binding.tvSaldoTotal.text = "—"
                        binding.tvReceitasMes.text = "—"
                        binding.tvDespesasMes.text = "—"
                        binding.tvResultadoMes.text = "—"
                        binding.cardAlertaOrcamento.visibility = View.GONE
                        binding.containerUltimosLancamentos.removeAllViews()
                        return@collectLatest
                    }

                    binding.tvSaldoTotal.text = MoedaUtils.formatarMoeda(resumo.saldoTotalContas)
                    val contaNegativa = resumo.contas.any { it.saldoAtual < 0 && !it.conta.arquivada }
                    binding.tvAvisoSaldo.visibility = if (contaNegativa) View.VISIBLE else View.GONE
                    binding.tvReceitasMes.text = MoedaUtils.formatarMoeda(resumo.receitasMes)
                    binding.tvDespesasMes.text = MoedaUtils.formatarMoeda(resumo.despesasMes)
                    binding.tvResultadoMes.text = MoedaUtils.formatarMoeda(resumo.resultadoMes)

                    // Alerta de Orçamento (Documento 5, Seção 3 e 6)
                    val orcamentoAlerta = estado.orcamentos.firstOrNull { it.ultrapassado || it.alerta80 }
                    if (orcamentoAlerta != null) {
                        binding.cardAlertaOrcamento.visibility = View.VISIBLE
                        if (orcamentoAlerta.ultrapassado) {
                            val ultrapassouValor = orcamentoAlerta.gastoTotal - orcamentoAlerta.limite
                            binding.tvTextoAlerta.text = "Você ultrapassou o limite de ${orcamentoAlerta.categoria.nome} em ${MoedaUtils.formatarMoeda(ultrapassouValor)}."
                        } else {
                            val pct = orcamentoAlerta.percentualUso.roundToInt()
                            binding.tvTextoAlerta.text = "${orcamentoAlerta.categoria.nome} está em $pct% do orçamento deste mês."
                        }
                    } else {
                        binding.cardAlertaOrcamento.visibility = View.GONE
                    }

                    binding.progressLoading.visibility = if (!estado.dadosCarregados) View.VISIBLE else View.GONE

                    // Renderiza últimos lançamentos
                    binding.containerUltimosLancamentos.removeAllViews()
                    if (estado.ultimosLancamentos.isEmpty()) {
                        binding.cardSemLancamentos.visibility = View.VISIBLE
                    } else {
                        binding.cardSemLancamentos.visibility = View.GONE
                        for (lancamento in estado.ultimosLancamentos) {
                            val itemBinding = ItemLancamentoBinding.inflate(layoutInflater, binding.containerUltimosLancamentos, false)
                            configurarItemLancamento(itemBinding, lancamento, estado)
                            binding.containerUltimosLancamentos.addView(itemBinding.root)
                        }
                    }
                }
            }
        }
    }

    private fun configurarItemLancamento(
        itemBinding: ItemLancamentoBinding,
        l: br.com.luminous.wallet.dominio.modelo.Lancamento,
        estado: br.com.luminous.wallet.ui.EstadoGeral
    ) {
        val catNome = estado.todasCategorias.firstOrNull { it.id == l.categoriaId }?.nome ?: l.tipo.name
        val contaNome = estado.todasContas.firstOrNull { it.id == l.contaId }?.nome ?: estado.todosCartoes.firstOrNull { it.id == l.cartaoId }?.nome.orEmpty()

        itemBinding.tvDescricao.text = l.descricao?.ifBlank { catNome } ?: catNome
        itemBinding.tvDetalhes.text = "$catNome · $contaNome · ${DataUtils.formatarData(l.data)}"

        val sinal = when (l.tipo) {
            TipoLancamento.RECEITA -> "+"
            TipoLancamento.DESPESA -> "-"
            TipoLancamento.TRANSFERENCIA -> "⇄"
            TipoLancamento.PAGAMENTO_FATURA, TipoLancamento.PAGAMENTO_COMPROMISSO -> "✓"
            TipoLancamento.AJUSTE_CARTAO -> "-"
            TipoLancamento.ESTORNO_CARTAO -> "+"
        }
        val compromisso = estado.compromissos.firstOrNull { it.compromisso.id == l.id }
        itemBinding.tvValor.text = "$sinal ${MoedaUtils.formatarMoeda(compromisso?.saldoAberto ?: l.valor)}"
        if (l.encargos > 0) itemBinding.tvDetalhes.append(" · Encargos ${MoedaUtils.formatarMoeda(l.encargos)}")

        val corValor = when (l.tipo) {
            TipoLancamento.RECEITA -> requireContext().getColor(R.color.color_receita)
            TipoLancamento.DESPESA -> requireContext().getColor(R.color.color_despesa)
            TipoLancamento.TRANSFERENCIA -> requireContext().getColor(R.color.color_transferencia)
            TipoLancamento.PAGAMENTO_FATURA, TipoLancamento.PAGAMENTO_COMPROMISSO -> requireContext().getColor(R.color.color_fatura)
            TipoLancamento.AJUSTE_CARTAO -> requireContext().getColor(R.color.color_despesa)
            TipoLancamento.ESTORNO_CARTAO -> requireContext().getColor(R.color.color_receita)
        }
        itemBinding.tvValor.setTextColor(corValor)

        // RN-12 e RNF-10: Badges com texto explícito
        val hoje = LocalDate.now()
        val atrasado = l.situacao == StatusLancamento.PREVISTO && l.data.isBefore(hoje)

        if (compromisso?.saldoAberto == 0L) {
            itemBinding.tvStatusBadge.text = "Quitado"
            itemBinding.tvStatusBadge.setTextColor(requireContext().getColor(R.color.status_efetivado))
        } else if (atrasado) {
            itemBinding.tvStatusBadge.text = "Atrasado"
            itemBinding.tvStatusBadge.setTextColor(requireContext().getColor(R.color.status_atrasado))
        } else if (l.situacao == StatusLancamento.PREVISTO) {
            itemBinding.tvStatusBadge.text = "Previsto"
            itemBinding.tvStatusBadge.setTextColor(requireContext().getColor(R.color.status_previsto))
        } else {
            itemBinding.tvStatusBadge.text = "Efetivado"
            itemBinding.tvStatusBadge.setTextColor(requireContext().getColor(R.color.status_efetivado))
        }

        DialogosHelper.configurarOpcoesLancamento(requireContext(), itemBinding.btnOpcoesLancamento, l, viewModel, estado)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
