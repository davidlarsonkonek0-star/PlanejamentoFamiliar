package br.com.luminous.wallet.ui

import android.app.Dialog
import android.content.DialogInterface
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import br.com.luminous.wallet.MainActivity
import br.com.luminous.wallet.R
import br.com.luminous.wallet.WalletApplication
import br.com.luminous.wallet.comum.FotosPerfil
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.databinding.DialogPerfilPessoalBinding
import br.com.luminous.wallet.homologacao.ContaLuminous
import br.com.luminous.wallet.homologacao.CadastroConfirmado
import br.com.luminous.wallet.homologacao.FalhaApi
import br.com.luminous.wallet.homologacao.PerfilCompartilhado
import br.com.luminous.wallet.homologacao.SessaoApi
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PerfilPessoalDialogFragment : DialogFragment() {
    private var tela: DialogPerfilPessoalBinding? = null
    private lateinit var rascunho: File
    private var fotoRemovida = false
    private var ocupado = false
    private var cancelavelInicial = true
    private var vinculado = false
    private var perfilRemoto: PerfilCompartilhado? = null
    private var sessaoPerfil: SessaoApi? = null
    private val id get() = arguments?.getString(ID)

    private val selecionarFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null || tela == null || ocupado) return@registerForActivityResult
        val contexto = requireContext().applicationContext
        lifecycleScope.launch {
            ocupar(true)
            try {
                withContext(Dispatchers.IO) { FotosPerfil.preparar(contexto, uri, rascunho) }
                fotoRemovida = false
                exibirFoto()
                tela?.erroPerfil?.text = ""
            } catch (erro: CancellationException) { throw erro }
            catch (_: Exception) { tela?.erroPerfil?.text = "Não foi possível abrir a foto selecionada." }
            finally { ocupar(false) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cancelavelInicial = isCancelable
        val token = savedInstanceState?.getString("rascunho") ?: UUID.randomUUID().toString()
        rascunho = FotosPerfil.rascunho(requireContext(), token)
        fotoRemovida = savedInstanceState?.getBoolean("foto_removida") ?: false
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val campos = DialogPerfilPessoalBinding.inflate(layoutInflater)
        tela = campos
        val contexto = requireContext()
        val perfil = id?.let { SegurancaUtils.perfil(contexto, it) }
        vinculado = perfil != null && ContaLuminous.disponivel &&
            runCatching { (contexto.applicationContext as WalletApplication).contaLuminous.vinculo(perfil.id) != null }.getOrDefault(false)
        campos.estadoPerfilCompartilhado.isVisible = vinculado
        campos.atualizarPerfilCompartilhado.isVisible = vinculado
        campos.atualizarPerfilCompartilhado.setOnClickListener { consultarPerfilCompartilhado() }
        val comSenha = perfil?.let { SegurancaUtils.temSenha(contexto, it.id) } == true
        if (id == null && ContaLuminous.disponivel) {
            val conta = campos.contaLuminous
            conta.root.isVisible = true
            conta.usarApenasAparelho.isVisible = true
            conta.modosConta.setOnCheckedChangeListener { _, modo ->
                conta.credenciaisContaLuminous.isVisible = modo != R.id.usar_apenas_aparelho
                conta.rotuloSenhaContaLuminous.helperText = if (modo == R.id.criar_conta_luminous)
                    getString(R.string.conta_luminous_senha_regra) else null
                campos.erroPerfil.text = ""
            }
            conta.modosConta.check(R.id.criar_conta_luminous)
            campos.rotuloNovaSenha.helperText = getString(R.string.conta_luminous_atalho_pin)
        }
        if (perfil != null) {
            val numerica = SegurancaUtils.credencialNumerica(contexto, perfil.id)
            campos.nomePerfil.setText(perfil.nome.takeIf { comSenha }.orEmpty())
            campos.apelidoPerfil.setText(perfil.apelido)
            campos.rotuloCredencialAtual.isVisible = true
            campos.rotuloCredencialAtual.hint = if (numerica) "PIN atual" else "Senha local atual"
            campos.credencialAtual.inputType = if (!numerica) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                else InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            campos.credencialAtual.filters = arrayOf(InputFilter.LengthFilter(if (comSenha) 128 else 4))
            if (comSenha) campos.rotuloNovaSenha.hint = "Novo PIN local (opcional)"
        }
        campos.escolherFoto.setOnClickListener { selecionarFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        campos.removerFoto.setOnClickListener { fotoRemovida = true; exibirFoto() }
        exibirFoto()
        return MaterialAlertDialogBuilder(contexto).setTitle(if (id == null) "Criar perfil pessoal" else "Editar perfil pessoal")
            .setView(campos.root)
            .setPositiveButton(if (id == null) "Criar perfil" else "Salvar perfil", null)
            .apply { if (isCancelable) setNegativeButton(R.string.cancelar, null) }
            .create()
    }

    override fun onStart() {
        super.onStart()
        val caixa = requireDialog() as AlertDialog
        caixa.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        caixa.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        caixa.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { salvar() }
        if (vinculado && perfilRemoto == null && !ocupado) consultarPerfilCompartilhado()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("rascunho", rascunho.name.removePrefix("avatar-").removeSuffix(".jpg"))
        outState.putBoolean("foto_removida", fotoRemovida)
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        tela?.credencialAtual?.text?.clear()
        tela?.novaSenha?.text?.clear()
        tela?.confirmarSenha?.text?.clear()
        tela?.contaLuminous?.senhaContaLuminous?.text?.clear()
        super.onStop()
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        val telaPrincipal = activity as? MainActivity ?: return
        if (!telaPrincipal.isChangingConfigurations) {
            telaPrincipal.window.decorView.post {
                if (telaPrincipal.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) telaPrincipal.retomarAcesso()
            }
        }
    }

    override fun onDestroyView() {
        if (activity?.isChangingConfigurations != true && !ocupado) rascunho.delete()
        tela = null
        super.onDestroyView()
    }

    private fun exibirFoto() {
        val campos = tela ?: return
        val contexto = requireContext()
        val anterior = id?.let { SegurancaUtils.perfil(contexto, it).foto }
        val foto = if (fotoRemovida) null else rascunho.takeIf(File::isFile) ?: FotosPerfil.foto(contexto, anterior)?.takeIf(File::isFile)
        campos.fotoPerfil.scaleType = if (foto == null) ImageView.ScaleType.CENTER_INSIDE else ImageView.ScaleType.CENTER_CROP
        if (foto == null) campos.fotoPerfil.setImageResource(R.drawable.ic_people)
        else campos.fotoPerfil.apply { setImageURI(null); setImageURI(Uri.fromFile(foto)) }
        campos.removerFoto.isVisible = foto != null
    }

    private fun salvar() {
        val campos = tela ?: return
        if (ocupado) return
        val contexto = requireContext().applicationContext
        val idEdicao = id
        val senha = campos.novaSenha.text.toString()
        val repetir = campos.confirmarSenha.text.toString()
        val precisaSenha = idEdicao == null || !SegurancaUtils.temSenha(contexto, idEdicao)
        val nome = campos.nomePerfil.text.toString()
        val apelido = campos.apelidoPerfil.text.toString()
        val atual = campos.credencialAtual.text.toString().takeIf { idEdicao != null }
        val modo = campos.contaLuminous.modosConta.checkedRadioButtonId
        val cadastro = modo == R.id.criar_conta_luminous
        if (nome.isBlank()) { campos.nomePerfil.error = "Informe o nome."; return }
        if ((precisaSenha || senha.isNotEmpty() || repetir.isNotEmpty()) && (!SegurancaUtils.pinNovoValido(senha) || senha != repetir)) {
            campos.confirmarSenha.error = "Informe o mesmo PIN numérico, de 4 a 128 dígitos, nos dois campos."
            return
        }
        if (idEdicao != null && atual.isNullOrEmpty()) { campos.credencialAtual.error = "Informe a credencial atual."; return }
        val credenciais = if (campos.contaLuminous.root.isVisible && modo != R.id.usar_apenas_aparelho)
            campos.contaLuminous.credenciais(cadastro) ?: return else null
        val remover = fotoRemovida
        val revisao = perfilRemoto
        val sessao = sessaoPerfil
        lifecycleScope.launch {
            ocupar(true)
            campos.erroPerfil.text = ""
            try {
                var aviso = if (vinculado && sessao != null) "Perfil atualizado no app e no painel."
                    else getString(R.string.estado_salvo_local)
                val perfilId = withContext(Dispatchers.IO) {
                    fun salvarLocal() = salvarPerfilLocal(contexto, idEdicao, nome, apelido, atual, senha, remover)
                    if (credenciais == null) {
                        if (idEdicao != null && revisao != null && sessao != null) {
                            val conta = (contexto as WalletApplication).contaLuminous
                            val repo = conta.perfilCompartilhado(idEdicao)
                            val local = SegurancaUtils.perfil(contexto, idEdicao)
                            val alterado = revisao.copy(nome = nome.trim(), apelido = apelido.trim().ifBlank { null },
                                foto = when {
                                    remover -> null
                                    rascunho.isFile -> repo.fotoLocal(rascunho)
                                    revisao.vazio -> repo.fotoLocal(FotosPerfil.foto(contexto, local.foto))
                                    else -> revisao.foto
                                })
                            if (alterado != revisao) {
                                if (!SegurancaUtils.verificarCredencial(contexto, idEdicao, atual.orEmpty())) {
                                    error("A credencial atual está incorreta.")
                                }
                                repo.publicar(sessao, alterado)
                            }
                        }
                        return@withContext salvarLocal()
                    }
                    val (email, senhaConta) = credenciais
                    val conta = (contexto as WalletApplication).contaLuminous
                    val (criado, conectado) = conta.entrar(email, senhaConta, perfil = null, cadastro) { salvarLocal() }
                    try {
                        val repo = conta.perfilCompartilhado(criado)
                        val remoto = repo.consultar(conectado)
                        if (remoto.vazio) repo.publicar(conectado, repo.copiarDoAparelho(SegurancaUtils.perfil(contexto, criado), remoto.revisao))
                        else repo.aplicarNoAparelho(criado, remoto)
                        aviso = "Perfil disponível no app e no painel."
                    } catch (_: FalhaApi) {
                        aviso = "Perfil salvo neste aparelho. Abra Editar perfil para atualizar os dados no painel."
                    }
                    criado
                }
                rascunho.delete()
                (activity as? MainActivity)?.perfilSalvo(perfilId, idEdicao == null)
                context?.let { Toast.makeText(it, aviso, Toast.LENGTH_LONG).show() }
                dismissAllowingStateLoss()
            } catch (erro: CancellationException) { throw erro }
            catch (_: CadastroConfirmado) {
                campos.contaLuminous.modosConta.check(R.id.entrar_conta_luminous)
                campos.erroPerfil.setText(R.string.conta_luminous_cadastro_confirmado)
            } catch (erro: FalhaApi) {
                if (erro.codigo == "EMAIL_INDISPONIVEL") campos.erroPerfil.setText(R.string.conta_luminous_entrar_existente)
                else if (erro.status == 409 && idEdicao != null) {
                    campos.erroPerfil.text = "O perfil mudou no painel. Consulte a versão atual antes de salvar novamente."
                    perfilRemoto = null
                    sessaoPerfil = null
                    bloquearCamposCompartilhados(true)
                } else {
                    if (erro.status == 401 && idEdicao != null) {
                        sessao?.let { withContext(Dispatchers.IO) {
                            (contexto as WalletApplication).contaLuminous.repositorio(idEdicao).limpar(it)
                        } }
                        sessaoPerfil = null
                        perfilRemoto = null
                        bloquearCamposCompartilhados(true)
                        campos.estadoPerfilCompartilhado.text = "Reconecte a conta em Perfil antes de editar os dados compartilhados."
                    }
                    campos.erroPerfil.text = erro.message
                }
            }
            catch (erro: Exception) { tela?.erroPerfil?.text = erro.message ?: "Não foi possível salvar o perfil." }
            finally { ocupar(false) }
        }
    }

    private fun consultarPerfilCompartilhado() {
        val campos = tela ?: return
        val perfilId = id ?: return
        if (ocupado) return
        val contexto = requireContext().applicationContext as WalletApplication
        lifecycleScope.launch {
            ocupar(true)
            bloquearCamposCompartilhados(true)
            campos.erroPerfil.text = ""
            campos.estadoPerfilCompartilhado.text = "Consultando perfil do painel…"
            try {
                val (sessao, remoto, local) = withContext(Dispatchers.IO) {
                    val conta = contexto.contaLuminous
                    val sessao = conta.recuperar(perfilId)
                        ?: throw FalhaApi("Reconecte a conta em Perfil para editar os dados compartilhados.")
                    val repo = conta.perfilCompartilhado(perfilId)
                    val remoto = try { repo.consultar(sessao) } catch (erro: FalhaApi) {
                        if (erro.status == 401) conta.repositorio(perfilId).limpar(sessao)
                        throw erro
                    }
                    repo.aplicarNoAparelho(perfilId, remoto)
                    Triple(sessao, remoto, SegurancaUtils.perfil(contexto, perfilId))
                }
                sessaoPerfil = sessao
                perfilRemoto = remoto
                rascunho.delete()
                fotoRemovida = false
                campos.nomePerfil.setText(local.nome)
                campos.apelidoPerfil.setText(local.apelido)
                exibirFoto()
                (activity as? MainActivity)?.contaLuminousAutenticada(perfilId, desbloqueio = false)
                campos.estadoPerfilCompartilhado.text = "Nome, apelido e foto serão compartilhados com o painel ao salvar."
            } catch (erro: CancellationException) { throw erro }
            catch (erro: Exception) {
                sessaoPerfil = null
                perfilRemoto = null
                campos.estadoPerfilCompartilhado.text = "Você ainda pode alterar o PIN neste aparelho. " + erro.message.orEmpty()
            } finally {
                ocupar(false)
                bloquearCamposCompartilhados(sessaoPerfil == null)
            }
        }
    }

    private fun bloquearCamposCompartilhados(bloquear: Boolean) {
        tela?.nomePerfil?.isEnabled = !bloquear
        tela?.apelidoPerfil?.isEnabled = !bloquear
        tela?.escolherFoto?.isEnabled = !bloquear
        tela?.removerFoto?.isEnabled = !bloquear
    }
    private fun salvarPerfilLocal(contexto: android.content.Context, idEdicao: String?, nome: String, apelido: String,
        atual: String?, senha: String, remover: Boolean): String {
        val antiga = idEdicao?.let { SegurancaUtils.perfil(contexto, it).foto }
        val nova = if (!remover && rascunho.isFile) FotosPerfil.persistir(contexto, rascunho) else null
        val escolhida = if (remover) null else nova ?: antiga
        val salvo = try {
            SegurancaUtils.salvarPerfil(contexto, idEdicao, nome, apelido, escolhida, atual, senha.ifEmpty { null })
        } catch (erro: Exception) {
            FotosPerfil.foto(contexto, nova)?.delete()
            throw erro
        }
        if (antiga != escolhida) FotosPerfil.foto(contexto, antiga)?.delete()
        return salvo.id
    }

    private fun ocupar(valor: Boolean) {
        ocupado = valor
        isCancelable = !valor && cancelavelInicial
        tela?.escolherFoto?.isEnabled = !valor
        tela?.removerFoto?.isEnabled = !valor
        tela?.atualizarPerfilCompartilhado?.isEnabled = !valor
        if (vinculado && sessaoPerfil == null) bloquearCamposCompartilhados(true)
        (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = !valor
        (dialog as? AlertDialog)?.getButton(AlertDialog.BUTTON_NEGATIVE)?.isEnabled = !valor
    }

    companion object {
        const val TAG = "perfil_pessoal"
        private const val ID = "id_perfil"

        fun novo(id: String?, obrigatorio: Boolean) = PerfilPessoalDialogFragment().apply {
            arguments = bundleOf(ID to id)
            isCancelable = !obrigatorio
        }
    }
}
