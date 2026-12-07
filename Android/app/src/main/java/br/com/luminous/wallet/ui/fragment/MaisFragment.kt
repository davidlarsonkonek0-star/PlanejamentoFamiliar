package br.com.luminous.wallet.ui.fragment

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.AtomicFile
import java.io.File
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.room.Room
import androidx.room.withTransaction
import br.com.luminous.wallet.BuildConfig
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.dominio.modelo.PROPRIETARIO_PADRAO
import br.com.luminous.wallet.comum.FotosPerfil
import br.com.luminous.wallet.ui.ImportacaoCsvDialogos
import br.com.luminous.wallet.R
import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.WalletApplication
import br.com.luminous.wallet.homologacao.ContaLuminous
import br.com.luminous.wallet.dados.backup.BackupCriptografado
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dados.backup.BackupManager
import br.com.luminous.wallet.dados.backup.DadosTabelas
import br.com.luminous.wallet.databinding.FragmentMaisBinding
import br.com.luminous.wallet.databinding.ItemContaBinding
import br.com.luminous.wallet.dominio.casodeuso.ResumoConta
import br.com.luminous.wallet.ui.DiarioPiloto
import br.com.luminous.wallet.ui.DialogosHelper
import br.com.luminous.wallet.ui.ObservacaoPilotoDialogFragment
import br.com.luminous.wallet.ui.WalletViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate

class MaisFragment : Fragment() {

    private var _binding: FragmentMaisBinding? = null
    private val binding get() = _binding!!
    private val viewModel: WalletViewModel get() = (requireActivity() as MainActivity).viewModel

    private var csvInicio = LocalDate.now().withDayOfMonth(1)
    private var csvFim = csvInicio.plusMonths(1).minusDays(1)

    private val abrirCsv = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) comPerfilAutorizado { lerCsv(uri) }
    }
    private val salvarCsv = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) comPerfilAutorizado { gravarDocumento(uri) }
    }
    private val salvarBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) comPerfilAutorizado {
            solicitarSenha("Proteger backup", "Senha de backup", confirmar = true) { senha ->
                gravarDocumento(uri, senha)
            }
        }
    }
    private val abrirBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) comPerfilAutorizado { lerBackup(uri) }
    }

    private val salvarObservacoes = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val contexto = requireContext().applicationContext
            lifecycleScope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val texto = DiarioPiloto(contexto).exportar(BuildConfig.VERSION_NAME)
                        val saida = contexto.contentResolver.openOutputStream(uri, "wt") ?: error("Destino indisponível.")
                        saida.bufferedWriter(Charsets.UTF_8).use { it.write(texto) }
                    }
                    Toast.makeText(contexto, "Observações salvas no arquivo escolhido.", Toast.LENGTH_SHORT).show()
                } catch (e: CancellationException) { throw e
                } catch (_: Exception) { Toast.makeText(contexto, "Não foi possível salvar as observações.", Toast.LENGTH_LONG).show() }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getString("csvInicio")?.let { csvInicio = LocalDate.parse(it) }
        savedInstanceState?.getString("csvFim")?.let { csvFim = LocalDate.parse(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("csvInicio", csvInicio.toString())
        outState.putString("csvFim", csvFim.toString())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMaisBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        atualizarInformacoesPiloto()
        configurarModoEscuro()
        configurarIdiomaApp()

        parentFragmentManager.setFragmentResultListener("observacao_salva", viewLifecycleOwner) { _, _ -> atualizarInformacoesPiloto() }

        // Seção: PREFERÊNCIAS
        binding.itemGuiaPiloto.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.guia_piloto)
                .setMessage(R.string.guia_piloto_texto)
                .setPositiveButton(R.string.fechar, null)
                .show()
        }

        // Seção: CONTA E SEGURANÇA
        binding.itemPerfilFamiliar.setOnClickListener {
            (requireActivity() as MainActivity).abrirSelecaoPerfil()
        }
        binding.itemConfiguracoesPerfil.setOnClickListener {
            (requireActivity() as MainActivity).editarPerfilPessoal()
        }
        binding.btnDigitalPerfil.setOnClickListener { (requireActivity() as MainActivity).configurarDigital() }
        if (ContaLuminous.disponivel) {
            binding.itemContaLuminous.visibility = View.VISIBLE
            binding.itemContaLuminous.setOnClickListener { (requireActivity() as MainActivity).abrirContaLuminous() }
        }
        parentFragmentManager.setFragmentResultListener("perfil_pessoal_alterado", viewLifecycleOwner) { _, _ -> atualizarPerfilPessoal() }

        binding.btnGerenciarContas.setOnClickListener {
            DialogosHelper.abrirCadastros(requireContext(), false)
        }

        binding.btnGerenciarCategorias.setOnClickListener {
            DialogosHelper.abrirCadastros(requireContext(), true)
        }

        // Seção: CONTAS E SALDOS
        binding.btnNovaConta.setOnClickListener {
            DialogosHelper.abrirNovaConta(requireContext())
        }

        // Seção: RELATÓRIOS E EXPORTAÇÃO
        binding.btnRelatorioPeriodo.setOnClickListener {
            br.com.luminous.wallet.ui.RelatoriosPeriodoDialogos.abrir(requireActivity() as MainActivity, viewModel)
        }
        binding.btnVerRelatorioCompleto.setOnClickListener {
            DialogosHelper.abrirRelatorioDetalhado(requireContext(), viewModel.estado.value.relatorio)
        }

        binding.itemImportarCsv.setOnClickListener {
            if (viewModel.estado.value.contas.isEmpty()) {
                Toast.makeText(requireContext(), "Cadastre uma conta para importar.", Toast.LENGTH_SHORT).show()
            } else abrirCsv.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/octet-stream"))
        }
        binding.itemExportarCsv.setOnClickListener {
            exportarCsv()
        }

        // Seção: BACKUP E RESTAURAÇÃO
        binding.itemExportarBackup.setOnClickListener {
            exportarBackup()
        }

        binding.itemRestaurarBackup.setOnClickListener {
            restaurarBackup()
        }

        binding.btnRecuperarRestauracao.setOnClickListener {
            val arquivo = arquivoRecuperacao(requireContext(), viewModel.container.proprietarioId)
            if (arquivo.baseFile.isFile) lerBackup(Uri.fromFile(arquivo.baseFile))
            else Toast.makeText(requireContext(), "Ainda não há uma cópia anterior.", Toast.LENGTH_SHORT).show()
        }

        val pacote = requireContext().packageName
        val homologacao = Intent("$pacote.ABRIR_HOMOLOGACAO").setPackage(pacote)
        if (homologacao.resolveActivity(requireContext().packageManager) != null) {
            binding.itemHomologacaoApi.visibility = View.VISIBLE
            binding.itemHomologacaoApi.setOnClickListener {
                val perfil = viewModel.container.proprietarioId
                if (viewModel.perfilDesbloqueado == perfil) {
                    startActivity(Intent(homologacao).putExtra("perfil_local", perfil))
                }
            }
        }

        // Seção: DIÁRIO DO PILOTO
        binding.btnObservacaoPiloto.setOnClickListener {
            if (parentFragmentManager.findFragmentByTag("observacao_piloto") == null) {
                ObservacaoPilotoDialogFragment().show(parentFragmentManager, "observacao_piloto")
            }
        }

        binding.btnExportarObservacoes.setOnClickListener {
            salvarObservacoes.launch("observacoes_luminous_${LocalDate.now()}.txt")
        }

        // Seção: ZONA DE PERIGO
        binding.itemPopularDados.setOnClickListener {
            confirmarPopularDados()
        }

        binding.itemLimparDados.setOnClickListener {
            confirmarLimpezaDados()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collectLatest { estado ->
                    binding.progressLoading.visibility = if (!estado.dadosCarregados) View.VISIBLE else View.GONE
                    val perfil = viewModel.container.proprietarioId
                    atualizarPerfilPessoal()
                    val admin = if (perfil == PROPRIETARIO_PADRAO) View.VISIBLE else View.GONE
                    binding.tituloDadosPiloto.visibility = if (BuildConfig.DEBUG) View.VISIBLE else View.GONE
                    binding.cardDadosPiloto.visibility = binding.tituloDadosPiloto.visibility
                    binding.itemPopularDados.visibility = if (estado.todasContas.isEmpty()) admin else View.GONE

                    binding.containerContas.removeAllViews()
                    val resumo = estado.resumoGeral
                    if (resumo == null) {
                        binding.tvTaxaPoupancaInfo.text = ""
                        binding.tvGastosCategoriaResumo.text = ""
                        return@collectLatest
                    }
                    for (contaResumo in resumo.contas) {
                        val itemBinding = ItemContaBinding.inflate(layoutInflater, binding.containerContas, false)
                        configurarConta(itemBinding, contaResumo)
                        binding.containerContas.addView(itemBinding.root)
                    }

                    binding.tvTaxaPoupancaInfo.text = DialogosHelper.textoTaxaPoupanca(
                        resumo.receitasMes, resumo.saidasCaixaMes, resumo.taxaPoupanca
                    )

                    val topGastos = estado.relatorio?.gastosPorCategoria?.take(3)
                        ?.joinToString(" · ") { "${it.categoriaNome}: ${MoedaUtils.formatarMoeda(it.valorMesAtual)}" }
                    binding.tvGastosCategoriaResumo.text = topGastos?.ifEmpty { "Sem despesas registradas este mês." }
                        ?: "Sem despesas registradas este mês."
                }
            }
        }
    }

    private fun atualizarPerfilPessoal() {
        val activity = requireActivity() as MainActivity
        val id = viewModel.container.proprietarioId
        val perfil = SegurancaUtils.perfil(activity, id)
        binding.itemPerfilFamiliar.text = "Trocar perfil pessoal · ${perfil.nomeExibicao}"
        binding.nomeContaPerfil.text = if (SegurancaUtils.temSenha(activity, id)) perfil.nome
            else "Complete o perfil e defina um novo PIN"
        binding.btnDigitalPerfil.text = activity.rotuloDigital(id)
        if (ContaLuminous.disponivel) {
            val conta = runCatching { (activity.application as WalletApplication).contaLuminous.vinculo(id) }.getOrNull()
            binding.itemContaLuminous.text = conta?.let { getString(R.string.conta_luminous_vinculada, it.email) }
                ?: getString(R.string.conta_luminous_vincular)
        }
        val foto = FotosPerfil.foto(activity, perfil.foto)?.takeIf { it.isFile }
        binding.fotoContaPerfil.scaleType = if (foto == null) ImageView.ScaleType.CENTER_INSIDE else ImageView.ScaleType.CENTER_CROP
        if (foto == null) binding.fotoContaPerfil.setImageResource(R.drawable.ic_people)
        else binding.fotoContaPerfil.setImageURI(Uri.fromFile(foto))
    }

    private fun configurarModoEscuro() {
        val prefs = requireContext().getSharedPreferences("luminous_prefs", Context.MODE_PRIVATE)
        val modoDarkSalvo = prefs.getInt("dark_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        val isNight = when (modoDarkSalvo) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }

        binding.switchModoEscuro.isChecked = isNight

        binding.switchModoEscuro.setOnCheckedChangeListener { _, isChecked ->
            val novoModo = if (isChecked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            prefs.edit { putInt("dark_mode", novoModo) }
            AppCompatDelegate.setDefaultNightMode(novoModo)
        }

        binding.itemModoEscuro.setOnClickListener {
            binding.switchModoEscuro.toggle()
        }
    }

    private fun configurarIdiomaApp() {
        val locales = AppCompatDelegate.getApplicationLocales()
        val tagAtual = if (!locales.isEmpty) locales.toLanguageTags() else ""

        val nomeAtual = when {
            tagAtual.contains("en") -> getString(R.string.idioma_ingles)
            tagAtual.contains("pt") -> getString(R.string.idioma_portugues)
            else -> getString(R.string.idioma_padrao_sistema)
        }
        binding.tvIdiomaAtual.text = nomeAtual

        binding.itemIdiomaApp.setOnClickListener {
            val opcoes = arrayOf(
                getString(R.string.idioma_portugues),
                getString(R.string.idioma_ingles),
                getString(R.string.idioma_padrao_sistema)
            )
            val tags = arrayOf("pt-BR", "en", "")

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.idioma_app_titulo)
                .setItems(opcoes) { _, indice ->
                    val tagEscolhida = tags[indice]
                    val novosLocales = if (tagEscolhida.isEmpty()) {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(tagEscolhida)
                    }
                    AppCompatDelegate.setApplicationLocales(novosLocales)
                }
                .setNegativeButton(R.string.fechar, null)
                .show()
        }
    }

    private fun atualizarInformacoesPiloto() {
        val qtdAnotacoes = DiarioPiloto(requireContext()).quantidade()
        _binding?.tvVersaoPiloto?.text = "Versão ${BuildConfig.VERSION_NAME} · $qtdAnotacoes anotações"
    }

    private fun configurarConta(itemBinding: ItemContaBinding, r: ResumoConta) {
        itemBinding.tvNomeConta.text = if (r.conta.arquivada) getString(R.string.nome_arquivado, r.conta.nome) else r.conta.nome
        itemBinding.tvSaldoAtual.text = MoedaUtils.formatarMoeda(r.saldoAtual)
        itemBinding.tvTipoConta.text = "${resources.getStringArray(R.array.tipos_conta)[r.conta.tipo.ordinal]} · Previsto fim do mês: ${MoedaUtils.formatarMoeda(r.saldoPrevistoFimMes)}"

        itemBinding.btnAjustarSaldo.visibility = if (r.conta.arquivada) View.GONE else View.VISIBLE
        itemBinding.btnAjustarSaldo.setOnClickListener { DialogosHelper.abrirAjustarSaldo(requireContext(), viewModel, r) }
        if (r.reservado > 0) {
            itemBinding.tvTipoConta.append("\nReservado ${MoedaUtils.formatarMoeda(r.reservado)} · Disponível ${MoedaUtils.formatarMoeda(r.saldoDisponivel)}")
        }
        if (r.saldoAtual < 0) {
            itemBinding.tvSaldoAtual.setTextColor(requireContext().getColor(R.color.luminous_error))
            itemBinding.tvTipoConta.append(" · Saldo negativo")
        }
    }

    private fun exportarCsv() {
        val mes = viewModel.estado.value.mesSelecionado
        val inicio = EditText(requireContext()).apply { hint = "Data inicial (DD/MM/AAAA)"; setText(DataUtils.formatarData(mes.atDay(1))) }
        val fim = EditText(requireContext()).apply { hint = "Data final (DD/MM/AAAA)"; setText(DataUtils.formatarData(mes.atEndOfMonth())) }
        val campos = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 16)
            addView(inicio); addView(fim)
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Exportar período em CSV")
            .setView(campos)
            .setPositiveButton("Salvar arquivo", null)
            .setNegativeButton("Cancelar", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                try {
                    csvInicio = DataUtils.parseData(inicio.text.toString())
                    csvFim = DataUtils.parseData(fim.text.toString())
                    require(csvFim >= csvInicio)
                    salvarCsv.launch("luminous_${csvInicio}_${csvFim}.csv")
                    dialog.dismiss()
                } catch (e: Exception) {
                    fim.error = "Informe datas válidas e um período em ordem."
                }
            }
        }
        dialog.show()
    }

    private fun comPerfilAutorizado(acao: () -> Unit) {
        val perfil = viewModel.container.proprietarioId
        lifecycleScope.launch {
            viewModel.perfilAutorizado.first { it == perfil }
            if (isAdded && viewModel.container.proprietarioId == perfil) acao()
        }
    }

    private fun exportarBackup() {
        salvarBackup.launch("luminous_${LocalDate.now()}.lwb")
    }

    private fun solicitarSenha(titulo: String, rotulo: String, confirmar: Boolean, receber: (String) -> Unit) {
        val context = requireContext()
        fun campo(texto: String) = EditText(context).apply {
            hint = texto
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(256))
        }
        val senha = campo(rotulo)
        val repeticao = if (confirmar) campo("Confirme a senha") else null
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (24 * resources.displayMetrics.density).toInt()
            setPadding(pad, 0, pad, 0)
            addView(senha)
            repeticao?.let { addView(it) }
        }
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titulo)
            .setView(layout)
            .setPositiveButton("Continuar", null)
            .setNegativeButton(R.string.cancelar, null)
            .create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val valor = senha.text.toString()
            if (valor.isEmpty() || (confirmar && (valor.length < 12 || valor != repeticao?.text.toString()))) {
                senha.error = if (confirmar) "Use 12 caracteres ou mais e confirme a mesma senha." else "Informe a senha."
            } else {
                dialog.dismiss()
                receber(valor)
            }
        }
    }

    private fun gravarDocumento(uri: Uri, senhaBackup: String? = null) {
        val contexto = requireContext().applicationContext
        val container = viewModel.container
        val inicio = csvInicio
        val fim = csvFim
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val texto = if (senhaBackup != null) {
                        BackupManager(container.database, container.proprietarioId).exportarParaLwb(senhaBackup)
                    } else container.relatoriosUseCase.exportarCsv(inicio, fim)
                    val saida = contexto.contentResolver.openOutputStream(uri, "wt") ?: error("Destino indisponível.")
                    saida.bufferedWriter(Charsets.UTF_8).use { it.write(texto) }
                }
                Toast.makeText(contexto, "Arquivo salvo.", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Toast.makeText(contexto, "Falha ao salvar o arquivo. ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun restaurarBackup() {
        abrirBackup.launch(arrayOf("*/*"))
    }

    private fun lerBackup(uri: Uri) {
        val contexto = requireContext().applicationContext
        lifecycleScope.launch {
            try {
                val arquivo = withContext(Dispatchers.IO) { lerArquivo(contexto, uri, 32 * 1024 * 1024) }
                if (!isAdded) return@launch
                if (BackupCriptografado.protegido(arquivo)) {
                    solicitarSenha("Abrir backup", "Senha do backup", confirmar = false) { senha ->
                        validarRestauracao(arquivo, senha)
                    }
                } else validarRestauracao(arquivo, null)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Toast.makeText(contexto, e.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun validarRestauracao(arquivo: String, senha: String?) {
        val contexto = requireContext().applicationContext
        val container = viewModel.container
        val perfil = container.proprietarioId
        val manager = BackupManager(container.database, perfil)
        lifecycleScope.launch {
            try {
                val restauracao = withContext(Dispatchers.IO) {
                    val preparada = manager.prepararRestauracao(arquivo, senha)
                    val destino = requireNotNull(preparada.proprietarioId)
                    if (destino != perfil) {
                        require(SegurancaUtils.podeRecuperarPerfil(contexto, destino)) {
                            "Abra o perfil original para restaurar este arquivo."
                        }
                    }
                    val temporario = Room.inMemoryDatabaseBuilder(contexto, LuminousWalletDatabase::class.java).build()
                    try {
                        BackupManager(temporario, destino).substituir(preparada.dados)
                    } finally {
                        temporario.close()
                    }
                    preparada
                }
                if (!isAdded || viewModel.perfilDesbloqueado != perfil || viewModel.container.proprietarioId != perfil) return@launch
                val dados = restauracao.dados
                val destino = requireNotNull(restauracao.proprietarioId)
                if (destino != perfil) {
                    recuperarPerfil(destino, dados, perfil)
                    return@launch
                }
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Conferir backup pessoal")
                    .setMessage("${dados.contas.size} contas, ${dados.lancamentos.size} lançamentos, ${dados.cartoes.size} cartões e ${dados.metas.size} metas.\n\nA restauração substituirá os dados pessoais deste perfil e guardará uma cópia protegida do estado anterior.")
                    .setPositiveButton("Restaurar") { _, _ ->
                        if (senha != null) aplicarRestauracao(manager, dados, perfil, senha)
                        else solicitarSenha("Proteger a cópia anterior", "Senha da cópia", confirmar = true) {
                            aplicarRestauracao(manager, dados, perfil, it)
                        }
                    }
                    .setNegativeButton(R.string.cancelar, null)
                    .show()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Toast.makeText(contexto, "Backup inválido. ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun recuperarPerfil(destino: String, dados: DadosTabelas, perfilAtivo: String) {
        val context = requireContext()
        val nome = EditText(context).apply {
            hint = "Nome do perfil recuperado"
            filters = arrayOf(android.text.InputFilter.LengthFilter(120))
            setSingleLine()
        }
        val pin = EditText(context).apply {
            hint = "Novo PIN do perfil"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(android.text.InputFilter.LengthFilter(128))
        }
        val confirmacao = EditText(context).apply {
            hint = "Confirme o novo PIN"
            inputType = pin.inputType
            filters = pin.filters
        }
        val campos = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val margem = (24 * resources.displayMetrics.density).toInt()
            setPadding(margem, 0, margem, 0)
            addView(nome)
            addView(pin)
            addView(confirmacao)
        }
        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle("Recuperar perfil adicional")
            .setMessage("${dados.contas.size} contas e ${dados.lancamentos.size} lançamentos serão restaurados no perfil original do backup. Depois, use o seletor para abrir esse perfil.")
            .setView(campos)
            .setPositiveButton("Recuperar", null)
            .setNegativeButton(R.string.cancelar, null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val rotulo = nome.text.toString().trim()
            val credencial = pin.text.toString()
            when {
                rotulo.isEmpty() -> nome.error = "Informe o nome do perfil."
                !SegurancaUtils.pinNovoValido(credencial) -> pin.error = "Use um PIN com pelo menos 4 dígitos."
                credencial != confirmacao.text.toString() -> confirmacao.error = "Confirme o mesmo PIN."
                viewModel.perfilDesbloqueado != perfilAtivo || viewModel.container.proprietarioId != perfilAtivo -> dialog.dismiss()
                else -> {
                    val application = context.applicationContext
                    val database = viewModel.container.database
                    dialog.dismiss()
                    val progresso = MaterialAlertDialogBuilder(context).setTitle("Recuperando perfil")
                        .setMessage("Restaurando os dados protegidos…").setCancelable(false).show()
                    lifecycleScope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                BackupManager(database, destino).recuperarPerfil(application, dados, rotulo, credencial)
                            }
                            Toast.makeText(application, "Perfil recuperado. Abra-o pelo seletor de perfis.", Toast.LENGTH_LONG).show()
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) {
                            Toast.makeText(application, "Falha na recuperação do perfil. ${e.message}", Toast.LENGTH_LONG).show()
                        } finally {
                            progresso.dismiss()
                        }
                    }
                }
            }
        }
    }

    private fun aplicarRestauracao(
        manager: BackupManager,
        dados: br.com.luminous.wallet.dados.backup.DadosTabelas,
        perfil: String,
        senha: String
    ) {
        if (viewModel.perfilDesbloqueado != perfil || viewModel.container.proprietarioId != perfil) return
        val contexto = requireContext().applicationContext
        val progresso = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Restaurando backup")
            .setMessage("Criando a cópia protegida e aplicando a restauração…")
            .setCancelable(false)
            .show()
        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val copia = manager.exportarParaLwb(senha)
                    val arquivo = arquivoRecuperacao(contexto, perfil)
                    val saida = arquivo.startWrite()
                    try {
                        saida.write(copia.toByteArray(Charsets.UTF_8))
                        arquivo.finishWrite(saida)
                    } catch (e: Exception) {
                        arquivo.failWrite(saida)
                        throw e
                    }
                    manager.substituir(dados)
                }
                viewModel.carregarTudo()
                Toast.makeText(contexto, "Backup restaurado.", Toast.LENGTH_SHORT).show()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Toast.makeText(contexto, "Falha na restauração. A base anterior foi preservada.", Toast.LENGTH_LONG).show()
            } finally {
                progresso.dismiss()
            }
        }
    }

    private fun arquivoRecuperacao(contexto: Context, perfil: String) =
        AtomicFile(File(contexto.noBackupFilesDir, "restauracao-anterior-$perfil.lwb"))

    private fun lerCsv(uri: Uri) {
        val contexto = requireContext()
        val container = viewModel.container
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val tabela = withContext(Dispatchers.IO) {
                    container.importarCsvUseCase.ler(lerArquivo(contexto, uri, 2 * 1024 * 1024))
                }
                if (viewModel.perfilDesbloqueado == container.proprietarioId) {
                    ImportacaoCsvDialogos.abrir(contexto, viewLifecycleOwner.lifecycleScope, viewModel,
                        tabela, viewModel.estado.value.contas)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Toast.makeText(contexto, e.message, Toast.LENGTH_LONG).show() }
        }
    }

    private fun lerArquivo(contexto: Context, uri: Uri, limite: Int): String {
        val entrada = contexto.contentResolver.openInputStream(uri) ?: error("Arquivo indisponível.")
        return entrada.use { origem ->
            val saida = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var lidos = origem.read(buffer)
            while (lidos != -1) {
                require(saida.size() + lidos <= limite) { "O arquivo excede o tamanho suportado." }
                saida.write(buffer, 0, lidos)
                lidos = origem.read(buffer)
            }
            Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(saida.toByteArray())).toString()
                .removePrefix("\uFEFF")
        }
    }

    private fun confirmarPopularDados() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Popular Dados de Teste (14 Dias)?")
            .setMessage("Esta ação irá cadastrar contas, lançamentos, orçamentos, metas e anotações fictícias cobrindo os últimos 14 dias.")
            .setPositiveButton("Sim, popular") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        br.com.luminous.wallet.dados.banco.DatabaseSeeder.popularDados14Dias(
                            viewModel.container.database,
                            requireContext()
                        )
                    }
                    viewModel.carregarTudo()
                    atualizarInformacoesPiloto()
                    Toast.makeText(requireContext(), "Dados de teste (14 dias) inseridos com sucesso!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun confirmarLimpezaDados() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Limpar dados do perfil?")
            .setMessage("Esta ação apaga os dados financeiros deste perfil. Exporte um backup protegido antes de confirmar.")
            .setPositiveButton("Sim, limpar tudo") { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        viewModel.container.database.withTransaction {
                            viewModel.container.database.limpezaDao().limpar(viewModel.container.proprietarioId)
                            LuminousWalletDatabase.popularCategoriasPadrao(
                                viewModel.container.database.categoriaDao(), viewModel.container.proprietarioId
                            )
                        }
                    }
                    viewModel.carregarTudo()
                    Toast.makeText(requireContext(), "Dados limpos com sucesso.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
