package br.com.luminous.wallet.ui.fragment

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.AdapterView
import android.widget.Spinner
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
import br.com.luminous.wallet.dominio.casodeuso.despesaCompetencia
import br.com.luminous.wallet.dominio.casodeuso.receitaElegivel
import br.com.luminous.wallet.databinding.FragmentLancamentosBinding
import br.com.luminous.wallet.databinding.ItemCabecalhoDataBinding
import br.com.luminous.wallet.databinding.ItemLancamentoBinding
import br.com.luminous.wallet.dominio.modelo.StatusLancamento
import br.com.luminous.wallet.dominio.modelo.TipoLancamento
import br.com.luminous.wallet.ui.DialogosHelper
import br.com.luminous.wallet.ui.WalletViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class LancamentosFragment : Fragment() {

    private var _binding: FragmentLancamentosBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WalletViewModel get() = (requireActivity() as MainActivity).viewModel

    private var opcoesContas = emptyList<Pair<String?, String>>()
    private var opcoesCategorias = emptyList<Pair<String?, String>>()
    private var renderizado: Any? = null
    private var primeiraRenderizacao = true
    private var rolagemInicial = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLancamentosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnCompromissos.setOnClickListener {
            br.com.luminous.wallet.ui.OperacoesVinculadasDialogos.abrirCompromissos(requireActivity() as MainActivity, viewModel)
        }
        binding.btnRecorrencias.setOnClickListener { DialogosHelper.abrirRecorrencias(requireContext(), viewModel) }
        binding.btnLimparFiltros.setOnClickListener {
            binding.etBusca.setText("")
            binding.chipGroupFiltros.check(R.id.chip_todos)
            viewModel.atualizarFiltroBusca("", R.id.chip_todos)
            viewModel.atualizarFiltros(null, null)
            opcoesContas = emptyList()
            opcoesCategorias = emptyList()
            atualizarOpcoes(viewModel.estado.value)
        }
        binding.navCartoes.setOnClickListener { (requireActivity() as MainActivity).abrirCartoes() }
        rolagemInicial = viewModel.obterRolagem()
        primeiraRenderizacao = true
        renderizado = null
        binding.scrollLancamentos.setOnScrollChangeListener(androidx.core.widget.NestedScrollView.OnScrollChangeListener { _, _, y, _, _ -> viewModel.guardarRolagem(y) })

        // Restaura busca e filtro salvos no ViewModel (RF-10, T32)
        val estadoAtual = viewModel.estado.value
        if (estadoAtual.termoBusca.isNotEmpty()) {
            binding.etBusca.setText(estadoAtual.termoBusca)
        }
        if (estadoAtual.filtroChipId != 0) {
            binding.chipGroupFiltros.check(estadoAtual.filtroChipId)
        }

        binding.btnNovoLancamento.setOnClickListener {
            DialogosHelper.abrirNovoLancamento(requireContext(), viewModel)
        }

        binding.btnMesAnterior.setOnClickListener {
            val mes = viewModel.estado.value.mesSelecionado
            viewModel.mudarMes(mes.minusMonths(1))
        }

        binding.btnMesSeguinte.setOnClickListener {
            val mes = viewModel.estado.value.mesSelecionado
            viewModel.mudarMes(mes.plusMonths(1))
        }

        binding.btnLixeira.setOnClickListener {
            abrirLixeira()
        }

        binding.chipGroupFiltros.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull() ?: R.id.chip_todos
            viewModel.atualizarFiltroBusca(binding.etBusca.text.toString().trim(), checkedId)
            atualizarListaLancamentos(viewModel.estado.value)
        }

        binding.etBusca.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val termo = s?.toString()?.trim() ?: ""
                val chipId = binding.chipGroupFiltros.checkedChipId
                viewModel.atualizarFiltroBusca(termo, chipId)
                atualizarListaLancamentos(viewModel.estado.value)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collectLatest { estado ->
                    atualizarOpcoes(estado)
                    binding.tvMesAno.text = DataUtils.formatarMesAno(estado.mesSelecionado)
                    atualizarListaLancamentos(estado)
                }
            }
        }
    }

    private fun atualizarListaLancamentos(estado: br.com.luminous.wallet.ui.EstadoGeral) {
        val termo = estado.termoBusca
        val chipId = estado.filtroChipId.let { if (it == 0) R.id.chip_todos else it }
        val hoje = LocalDate.now()

        val compromissos = estado.compromissos.associateBy { it.compromisso.id }
        val filtrados = estado.lancamentosMes.filter { l ->
            val pendente = l.situacao == StatusLancamento.PREVISTO && compromissos[l.id]?.saldoAberto != 0L
            // Filtro por Chip
            val passaChip = when (chipId) {
                R.id.chip_receitas -> l.tipo == TipoLancamento.RECEITA
                R.id.chip_despesas -> l.tipo in setOf(TipoLancamento.DESPESA, TipoLancamento.PAGAMENTO_COMPROMISSO, TipoLancamento.AJUSTE_CARTAO, TipoLancamento.ESTORNO_CARTAO)
                R.id.chip_transferencias -> l.tipo == TipoLancamento.TRANSFERENCIA
                R.id.chip_previstos -> pendente
                R.id.chip_atrasados -> pendente && l.data.isBefore(hoje)
                else -> true
            }

            // Filtro por Texto de Busca
            val passaTexto = if (termo.isEmpty()) true else {
                val catNome = estado.todasCategorias.firstOrNull { it.id == l.categoriaId }?.nome ?: ""
                val desc = l.descricao ?: ""
                desc.contains(termo, ignoreCase = true) || catNome.contains(termo, ignoreCase = true)
            }

            val passaConta = estado.filtroContaId == null || l.contaId == estado.filtroContaId || l.contaDestinoId == estado.filtroContaId
            val passaCategoria = estado.filtroCategoriaId == null || l.categoriaId == estado.filtroCategoriaId
            passaChip && passaTexto && passaConta && passaCategoria
        }

        val assinatura = listOf(filtrados, estado.todasContas, estado.todasCategorias, estado.todosCartoes, estado.compromissos)
        if (renderizado == assinatura) return
        renderizado = assinatura
        val manterY = if (primeiraRenderizacao) rolagemInicial else binding.scrollLancamentos.scrollY
        primeiraRenderizacao = false
        binding.scrollLancamentos.post { _binding?.scrollLancamentos?.scrollTo(0, manterY) }
        binding.progressLoading.visibility = if (!estado.dadosCarregados) View.VISIBLE else View.GONE
        binding.containerLancamentos.removeAllViews()
        if (filtrados.isEmpty()) {
            binding.cardVazio.visibility = View.VISIBLE
        } else {
            binding.cardVazio.visibility = View.GONE

            // Agrupa por data decrescente (RF-10, Doc 5)
            val agrupadosPorData = filtrados.groupBy { it.data }.toSortedMap(compareByDescending { it })

            for ((data, listaDoDia) in agrupadosPorData) {
                // Cabeçalho da Data
                val cabecalhoBinding = ItemCabecalhoDataBinding.inflate(layoutInflater, binding.containerLancamentos, false)
                cabecalhoBinding.tvDataCabecalho.text = formatarTituloData(data)

                // Total do dia
                val totalDia = listaDoDia.filter { it.situacao == StatusLancamento.EFETIVADO }
                    .sumOf { it.receitaElegivel() - it.despesaCompetencia() }
                cabecalhoBinding.tvTotalDia.text = MoedaUtils.formatarMoeda(totalDia)
                if (totalDia >= 0) {
                    cabecalhoBinding.tvTotalDia.setTextColor(requireContext().getColor(R.color.color_receita))
                } else {
                    cabecalhoBinding.tvTotalDia.setTextColor(requireContext().getColor(R.color.color_despesa))
                }

                binding.containerLancamentos.addView(cabecalhoBinding.root)

                // Lançamentos do Dia
                for (l in listaDoDia) {
                    val itemBinding = ItemLancamentoBinding.inflate(layoutInflater, binding.containerLancamentos, false)
                    configurarItem(itemBinding, l, estado)
                    binding.containerLancamentos.addView(itemBinding.root)
                }
            }
        }
    }

    private fun atualizarOpcoes(e: br.com.luminous.wallet.ui.EstadoGeral) {
        val contas = listOf(null to getString(R.string.todas_contas)) + e.todasContas.map { it.id to it.nome }
        val categorias = listOf(null to getString(R.string.todas_categorias)) + e.todasCategorias.map { it.id to it.nome }
        if (contas != opcoesContas) {
            opcoesContas = contas
            configurarFiltro(binding.spFiltroConta, contas, e.filtroContaId) { viewModel.atualizarFiltros(it, viewModel.estado.value.filtroCategoriaId) }
        }
        if (categorias != opcoesCategorias) {
            opcoesCategorias = categorias
            configurarFiltro(binding.spFiltroCategoria, categorias, e.filtroCategoriaId) { viewModel.atualizarFiltros(viewModel.estado.value.filtroContaId, it) }
        }
    }

    private fun configurarFiltro(sp: Spinner, itens: List<Pair<String?, String>>, atual: String?, mudar: (String?) -> Unit) {
        sp.onItemSelectedListener = null
        sp.adapter = ArrayAdapter(requireContext(), R.layout.spinner_filtro_movimento, android.R.id.text1, itens.map { it.second })
        sp.setSelection(itens.indexOfFirst { it.first == atual }.coerceAtLeast(0))
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val escolhido = itens.getOrNull(sp.selectedItemPosition)?.first
                val anterior = if (sp.id == R.id.sp_filtro_conta) viewModel.estado.value.filtroContaId else viewModel.estado.value.filtroCategoriaId
                if (escolhido != anterior && viewModel.estado.value.dadosCarregados) mudar(escolhido)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    override fun onPause() {
        _binding?.let { viewModel.guardarRolagem(it.scrollLancamentos.scrollY) }
        super.onPause()
    }

    private fun formatarTituloData(data: LocalDate): String {
        val hoje = LocalDate.now()
        val ontem = hoje.minusDays(1)
        return when (data) {
            hoje -> "Hoje, ${data.dayOfMonth} de ${data.format(DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("pt-BR")))}"
            ontem -> "Ontem, ${data.dayOfMonth} de ${data.format(DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("pt-BR")))}"
            else -> "${DataUtils.formatarData(data)} · ${data.format(DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("pt-BR"))).replaceFirstChar { it.titlecase(Locale.forLanguageTag("pt-BR")) }}"
        }
    }

    private fun configurarItem(
        itemBinding: ItemLancamentoBinding,
        l: br.com.luminous.wallet.dominio.modelo.Lancamento,
        estado: br.com.luminous.wallet.ui.EstadoGeral
    ) {
        val catNome = estado.todasCategorias.firstOrNull { it.id == l.categoriaId }?.nome ?: l.tipo.name
        val contaNome = estado.todasContas.firstOrNull { it.id == l.contaId }?.nome ?: estado.todosCartoes.firstOrNull { it.id == l.cartaoId }?.nome.orEmpty()

        itemBinding.tvDescricao.text = l.descricao?.ifBlank { catNome } ?: catNome
        itemBinding.tvDetalhes.text = "$catNome · $contaNome"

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

    private fun abrirLixeira() {
        val lixeira = viewModel.estado.value.lixeira
        if (lixeira.isEmpty()) {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Lixeira Vazia")
                .setMessage("Não há lançamentos excluídos no momento.")
                .setPositiveButton("OK", null)
                .show()
            return
        }

        val nomes = lixeira.map { "${it.descricao ?: it.tipo.name} - ${MoedaUtils.formatarMoeda(it.valor)}" }.toTypedArray()
        com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
            .setTitle("Lixeira (Itens Excluídos)")
            .setItems(nomes) { _, which ->
                val escolhido = lixeira[which]
                com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Restaurar Lançamento?")
                    .setMessage("Deseja restaurar ${escolhido.descricao ?: escolhido.tipo.name} (${MoedaUtils.formatarMoeda(escolhido.valor)})?")
                    .setPositiveButton("Restaurar") { _, _ ->
                        viewModel.restaurar(escolhido.id)
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        opcoesContas = emptyList()
        opcoesCategorias = emptyList()
    }
}
