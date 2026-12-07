package br.com.luminous.wallet.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.createSavedStateHandle
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dados.repositorio.*
import br.com.luminous.wallet.dominio.casodeuso.*

class AppContainer(
    context: Context,
    val database: LuminousWalletDatabase = LuminousWalletDatabase.obterInstancia(context),
    val proprietarioId: String = SegurancaUtils.obterProprietarioAtivo(context)
) {

    val contaRepositorio = ContaRepositorioImpl(database.contaDao(), proprietarioId)
    val categoriaRepositorio = CategoriaRepositorioImpl(database.categoriaDao(), proprietarioId)
    val lancamentoRepositorio = LancamentoRepositorioImpl(database.lancamentoDao(), proprietarioId)
    val cartaoRepositorio = CartaoRepositorioImpl(database.cartaoDao(), proprietarioId)
    val faturaRepositorio = FaturaRepositorioImpl(database.faturaDao(), proprietarioId)
    val planoParcelasRepositorio = PlanoParcelasRepositorioImpl(database.planoParcelasDao(), proprietarioId)
    val recorrenciaRepositorio = RecorrenciaRepositorioImpl(database.recorrenciaDao(), proprietarioId)
    val orcamentoRepositorio = OrcamentoRepositorioImpl(database.orcamentoDao(), proprietarioId)
    val metaRepositorio = MetaRepositorioImpl(database.metaDao(), database.aporteMetaDao(), proprietarioId)
    val auditoriaRepositorio = AuditoriaRepositorioImpl(database.auditoriaDao(), proprietarioId)

    val transacao = RoomTransacao(database)

    val calcularSaldosUseCase = CalcularSaldosUseCase(contaRepositorio, lancamentoRepositorio, metaRepositorio)
    val registrarLancamentoUseCase = RegistrarLancamentoUseCase(
        lancamentoRepositorio, cartaoRepositorio, faturaRepositorio, categoriaRepositorio, auditoriaRepositorio, transacao, contaRepositorio
    )
    val importarCsvUseCase = ImportarCsvUseCase(contaRepositorio, categoriaRepositorio, lancamentoRepositorio,
        registrarLancamentoUseCase, transacao)
    val editarLancamentoUseCase = EditarLancamentoUseCase(lancamentoRepositorio, contaRepositorio,
        categoriaRepositorio, cartaoRepositorio, faturaRepositorio, auditoriaRepositorio, transacao, metaRepositorio)
    val gerenciarCadastrosUseCase = GerenciarCadastrosUseCase(contaRepositorio, categoriaRepositorio, cartaoRepositorio, auditoriaRepositorio, transacao)
    val transferirUseCase = TransferirUseCase(lancamentoRepositorio, auditoriaRepositorio, transacao, contaRepositorio)
    val ajustarSaldoUseCase = AjustarSaldoUseCase(calcularSaldosUseCase, categoriaRepositorio, lancamentoRepositorio, auditoriaRepositorio, transacao)
    val efetivarLancamentoUseCase = EfetivarLancamentoUseCase(lancamentoRepositorio, auditoriaRepositorio, transacao, faturaRepositorio, metaRepositorio)
    val lixeiraLancamentoUseCase = LixeiraLancamentoUseCase(lancamentoRepositorio, auditoriaRepositorio, transacao, faturaRepositorio, metaRepositorio)
    val calcularFaturasECartaoUseCase = CalcularFaturasECartaoUseCase(cartaoRepositorio, faturaRepositorio, lancamentoRepositorio)
    val compromissosUseCase = CompromissosUseCase(lancamentoRepositorio, contaRepositorio, auditoriaRepositorio, transacao)
    val retificarFaturaUseCase = RetificarFaturaUseCase(lancamentoRepositorio, faturaRepositorio, auditoriaRepositorio, transacao)
    val gerenciarParcelasUseCase = GerenciarParcelasUseCase(lancamentoRepositorio, cartaoRepositorio, faturaRepositorio,
        editarLancamentoUseCase, lixeiraLancamentoUseCase, compromissosUseCase, retificarFaturaUseCase, transacao)
    val pagarFaturaUseCase = PagarFaturaUseCase(faturaRepositorio, lancamentoRepositorio, calcularFaturasECartaoUseCase, auditoriaRepositorio, transacao, contaRepositorio)
    val registrarParcelamentoUseCase = RegistrarParcelamentoUseCase(planoParcelasRepositorio, lancamentoRepositorio, cartaoRepositorio, faturaRepositorio, auditoriaRepositorio, transacao, contaRepositorio, categoriaRepositorio)
    val gerarPrevistosUseCase = GerarPrevistosUseCase(recorrenciaRepositorio, lancamentoRepositorio, cartaoRepositorio, faturaRepositorio, transacao)
    val gerenciarOrcamentoUseCase = GerenciarOrcamentoUseCase(orcamentoRepositorio, categoriaRepositorio, lancamentoRepositorio)
    val gerenciarMetasUseCase = GerenciarMetasUseCase(metaRepositorio, contaRepositorio, transferirUseCase, transacao)
    val relatoriosUseCase = RelatoriosUseCase(lancamentoRepositorio, categoriaRepositorio, contaRepositorio,
        calcularSaldosUseCase)
}

class WalletViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        require(modelClass.isAssignableFrom(WalletViewModel::class.java))
        return WalletViewModel(container, extras.createSavedStateHandle()) as T
    }
}

