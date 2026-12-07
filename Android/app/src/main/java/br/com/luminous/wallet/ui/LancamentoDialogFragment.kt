package br.com.luminous.wallet.ui

import android.app.DatePickerDialog
import android.app.Dialog
import android.content.Context
import android.os.Bundle
import androidx.core.widget.doAfterTextChanged
import br.com.luminous.wallet.comum.MoedaUtils
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoneyTextWatcher
import br.com.luminous.wallet.databinding.DialogNovoLancamentoBinding
import br.com.luminous.wallet.dominio.modelo.*
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import kotlinx.coroutines.launch
import java.time.LocalDate
import androidx.core.content.edit

class LancamentoDialogFragment : BottomSheetDialogFragment() {
    private val vm get() = (requireActivity() as MainActivity).viewModel
    private var campos: DialogNovoLancamentoBinding? = null
    lateinit var rascunho: RascunhoLancamento
        private set
    private var origens = emptyList<Pair<String, String>>()
    private var categorias = emptyList<Pair<String, String>>()
    private var destinos = emptyList<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rascunho = (savedInstanceState?.getBundle("rascunho") ?: arguments?.getBundle("rascunho"))
            ?.let(RascunhoLancamento::deBundle) ?: RascunhoLancamento().apply {
            val prefs = requireContext().applicationContext.getSharedPreferences("luminous_wallet_ultimo_uso", Context.MODE_PRIVATE)
            origem = prefs.getString("ultima_conta_id", null)?.let { "CONTA_$it" }
            categoria = prefs.getString("ultima_categoria_id", null)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val b = DialogNovoLancamentoBinding.inflate(layoutInflater)
        campos = b
        if (resources.configuration.fontScale >= 1.3f) {
            b.acoesFormulario.orientation = android.widget.LinearLayout.VERTICAL
            for (i in 0 until b.acoesFormulario.childCount) {
                b.acoesFormulario.getChildAt(i).layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
        }
        b.tvTituloFormulario.setText(if (rascunho.id == null) R.string.novo_lancamento else R.string.editar_lancamento)
        b.etValor.setText(rascunho.valor)
        b.etValor.addTextChangedListener(MoneyTextWatcher(b.etValor))
        b.etTaxa.setText(rascunho.taxa)
        b.etTaxa.addTextChangedListener(MoneyTextWatcher(b.etTaxa))
        b.etTaxa.doAfterTextChanged { atualizarTotalTransferencia() }
        b.etValor.doAfterTextChanged { atualizarTotalTransferencia() }
        b.etDescricao.setText(rascunho.descricao)
        b.rgTipo.check(when (rascunho.tipo) {
            TipoLancamento.RECEITA -> R.id.rb_receita
            TipoLancamento.TRANSFERENCIA -> R.id.rb_transferencia
            else -> R.id.rb_despesa
        })
        // A edição mantém o tipo; é possível corrigir valor, origem, categoria, data e situação.
        if (rascunho.id != null) for (i in 0 until b.rgTipo.childCount) b.rgTipo.getChildAt(i).isEnabled = false
        b.rgSituacao.check(if (rascunho.situacao == StatusLancamento.EFETIVADO) R.id.rb_efetivado else R.id.rb_previsto)
        atualizarData()
        b.etData.setOnClickListener {
            DatePickerDialog(requireContext(), { _, ano, mes, dia ->
                rascunho.data = LocalDate.of(ano, mes + 1, dia)
                if (rascunho.data > LocalDate.now()) rascunho.situacao = StatusLancamento.PREVISTO
                atualizarData()
            }, rascunho.data.year, rascunho.data.monthValue - 1, rascunho.data.dayOfMonth).show()
        }
        b.rgTipo.setOnCheckedChangeListener { _, id ->
            capturar()
            rascunho.tipo = when (id) {
                R.id.rb_receita -> TipoLancamento.RECEITA
                R.id.rb_transferencia -> TipoLancamento.TRANSFERENCIA
                else -> TipoLancamento.DESPESA
            }
            preencherListas(vm.estado.value)
        }
        b.rgSituacao.setOnCheckedChangeListener { _, id ->
            rascunho.situacao = if (id == R.id.rb_efetivado) StatusLancamento.EFETIVADO else StatusLancamento.PREVISTO
        }
        b.btnCancelar.setOnClickListener { dismiss() }
        b.btnSalvar.setOnClickListener {
            capturar()
            b.tvErroFormulario.visibility = View.GONE
            val r = rascunho.copy()
            if (r.tipo == TipoLancamento.TRANSFERENCIA) {
                val valor = runCatching { MoedaUtils.converterTextoParaCentavos(r.valor) }.getOrNull()
                val taxa = runCatching { MoedaUtils.converterTextoParaCentavos(r.taxa) }.getOrNull()
                if (valor == null || taxa == null || valor <= 0 || taxa > Long.MAX_VALUE - valor) {
                    b.etValor.error = "Informe valor e taxa válidos."
                    return@setOnClickListener
                }
                val contas = vm.estado.value.todasContas.associateBy { it.id }
                val origem = contas[r.origem?.removePrefix("CONTA_")]
                val destino = contas[r.destino]
                if (origem == null || destino == null || origem.id == destino.id) {
                    b.tvErroFormulario.text = "Selecione duas contas diferentes."
                    b.tvErroFormulario.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Confirmar transferência")
                    .setMessage("${origem.nome} · débito de ${MoedaUtils.formatarMoeda(valor + taxa)}\n" +
                        "${destino.nome} · crédito de ${MoedaUtils.formatarMoeda(valor)}\n" +
                        "Taxa · ${MoedaUtils.formatarMoeda(taxa)}")
                    .setPositiveButton(R.string.confirmar) { _, _ -> vm.salvarFormulario(r) }
                    .setNegativeButton(R.string.cancelar, null)
                    .show()
            } else vm.salvarFormulario(r)
        }
        preencherListas(vm.estado.value)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { vm.estado.collect { preencherListas(it) } }
                launch { vm.carregando.collect { ocupado ->
                    campos?.btnSalvar?.apply { isEnabled = !ocupado; setText(if (ocupado) R.string.salvando else R.string.salvar) }
                } }
                launch { vm.resultadoFormulario.collect { resultado ->
                    if (resultado?.chave == rascunho.chave) {
                        if (resultado.sucesso) {
                            requireContext().applicationContext.getSharedPreferences("luminous_wallet_ultimo_uso", Context.MODE_PRIVATE).edit {
                                putString(
                                    "ultima_conta_id",
                                    rascunho.origem?.removePrefix("CONTA_")
                                        ?.takeIf { rascunho.origem?.startsWith("CONTA_") == true })
                                    .putString("ultima_categoria_id", rascunho.categoria)
                            }
                            if (!parentFragmentManager.isStateSaved) {
                                android.widget.Toast.makeText(requireContext(), R.string.estado_salvo_local,
                                    android.widget.Toast.LENGTH_SHORT).show()
                                dismiss()
                            }
                        } else campos?.tvErroFormulario?.apply { text = resultado.mensagem; visibility = View.VISIBLE }
                    }
                } }
            }
        }
        return BottomSheetDialog(requireContext(), theme).apply { setContentView(b.root) }
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.let { sheet ->
            sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.layoutParams?.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            sheet.behavior.state = com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
            sheet.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
    }

    private fun atualizarData() {
        campos?.apply {
            etData.setText(DataUtils.formatarData(rascunho.data))
            rbEfetivado.isEnabled = rascunho.data <= LocalDate.now()
            rgSituacao.check(if (rascunho.situacao == StatusLancamento.EFETIVADO) R.id.rb_efetivado else R.id.rb_previsto)
        }
    }

    private fun preencherListas(e: EstadoGeral) {
        val b = campos ?: return
        val transfer = rascunho.tipo == TipoLancamento.TRANSFERENCIA
        val novasOrigens = e.todasContas.filter { !it.arquivada || (rascunho.id != null && "CONTA_${it.id}" == rascunho.origem) }
            .map { "CONTA_${it.id}" to (it.nome + if (it.arquivada) " (arquivada)" else "") } +
                if (rascunho.tipo == TipoLancamento.DESPESA) e.todosCartoes.filter { !it.arquivado || (rascunho.id != null && "CARTAO_${it.id}" == rascunho.origem) }.map { "CARTAO_${it.id}" to "Cartão: ${it.nome}" } else emptyList()
        val tipoCat = if (rascunho.tipo == TipoLancamento.RECEITA) TipoCategoria.RECEITA else TipoCategoria.DESPESA
        val novasCategorias = e.todasCategorias.filter { it.tipo == tipoCat && ((!it.arquivada && !it.nome.equals("Ajuste de saldo", true)) || (rascunho.id != null && it.id == rascunho.categoria)) }.map { it.id to it.nome }
        val novosDestinos = e.todasContas.filter { !it.arquivada || (rascunho.id != null && it.id == rascunho.destino) }.map { it.id to it.nome }
        if (novasOrigens != origens) { origens = novasOrigens; selecionar(b.spOrigem, origens, rascunho.origem) { rascunho.origem = it } }
        if (novasCategorias != categorias) {
            categorias = novasCategorias
            val sugestao = rascunho.categoria?.takeIf { id -> novasCategorias.any { it.first == id } }
                ?: e.todasCategorias.firstOrNull { !it.arquivada && it.tipo == tipoCat && it.nome.equals(if (tipoCat == TipoCategoria.RECEITA) "Salário" else "Alimentação", true) }?.id
                ?: novasCategorias.firstOrNull { !it.second.equals("Ajuste de saldo", true) }?.first
            selecionar(b.spCategoria, categorias, sugestao) { rascunho.categoria = it }
        }
        if (novosDestinos != destinos) { destinos = novosDestinos; selecionar(b.spDestino, destinos, rascunho.destino) { rascunho.destino = it } }
        b.etTaxa.visibility = if (transfer) View.VISIBLE else View.GONE
        b.tvTotalTransferencia.visibility = b.etTaxa.visibility
        atualizarTotalTransferencia()
        b.spDestino.visibility = if (transfer) View.VISIBLE else View.GONE
        b.tvLabelDestino.visibility = b.spDestino.visibility
        b.spCategoria.visibility = if (transfer) View.GONE else View.VISIBLE
        b.tvLabelCategoria.visibility = b.spCategoria.visibility
    }

    private fun selecionar(spinner: Spinner, itens: List<Pair<String, String>>, selecionado: String?, atualizar: (String?) -> Unit) {
        spinner.onItemSelectedListener = null
        spinner.adapter = ArrayAdapter(requireContext(), R.layout.spinner_texto, android.R.id.text1, itens.map { it.second })
        val pos = itens.indexOfFirst { it.first == selecionado }.coerceAtLeast(0)
        spinner.setSelection(pos)
        // Enquanto o banco recarrega após recriação, conserva os IDs do rascunho.
        if (itens.isNotEmpty()) atualizar(itens[pos].first)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (itens.isNotEmpty()) atualizar(itens.getOrNull(spinner.selectedItemPosition)?.first)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun atualizarTotalTransferencia() {
        val b = campos ?: return
        if (rascunho.tipo != TipoLancamento.TRANSFERENCIA) return
        val total = runCatching {
            Math.addExact(MoedaUtils.converterTextoParaCentavos(b.etValor.text.toString()),
                MoedaUtils.converterTextoParaCentavos(b.etTaxa.text.toString()))
        }.getOrNull()
        b.tvTotalTransferencia.text = total?.let { "Débito total · ${MoedaUtils.formatarMoeda(it)}" }.orEmpty()
    }

    private fun capturar() {
        campos?.let {
            rascunho.valor = it.etValor.text.toString()
            rascunho.descricao = it.etDescricao.text.toString()
            rascunho.taxa = it.etTaxa.text.toString()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        capturar()
        outState.putBundle("rascunho", rascunho.paraBundle())
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() { capturar(); campos = null; super.onDestroyView() }

    companion object {
        fun novo(l: Lancamento? = null) = LancamentoDialogFragment().apply {
            l?.let { arguments = Bundle().apply { putBundle("rascunho", RascunhoLancamento.deLancamento(it).paraBundle()) } }
        }
    }
}
