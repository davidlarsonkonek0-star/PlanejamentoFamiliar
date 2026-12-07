package br.com.luminous.wallet.ui

import android.content.Context
import androidx.room.withTransaction
import androidx.lifecycle.ViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.com.luminous.wallet.comum.LogUtils
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dominio.casodeuso.*
import br.com.luminous.wallet.dominio.modelo.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

data class EstadoGeral(
    val resumoGeral: ResumoGeral? = null,
    val lancamentosMes: List<Lancamento> = emptyList(),
    val ultimosLancamentos: List<Lancamento> = emptyList(),
    val contas: List<Conta> = emptyList(),
    val categorias: List<Categoria> = emptyList(),
    val cartoes: List<ResumoCartao> = emptyList(),
    val orcamentos: List<ItemOrcamento> = emptyList(),
    val metas: List<ItemMeta> = emptyList(),
    val recorrencias: List<Recorrencia> = emptyList(),
    val compromissos: List<ResumoCompromisso> = emptyList(),
    val relatorio: RelatorioCompleto? = null,
    val mesSelecionado: YearMonth = YearMonth.now(),
    val lixeira: List<Lancamento> = emptyList(),
    val termoBusca: String = "",
    val filtroChipId: Int = 0,
    val filtroContaId: String? = null,
    val filtroCategoriaId: String? = null,
    val todasContas: List<Conta> = emptyList(),
    val todasCategorias: List<Categoria> = emptyList(),
    val todosCartoes: List<Cartao> = emptyList(),
    val dadosCarregados: Boolean = false
)

data class ResultadoFormulario(val chave: String, val sucesso: Boolean, val mensagem: String? = null)

class WalletViewModel(containerInicial: AppContainer, private val salvo: SavedStateHandle) : ViewModel() {
    private val _perfilAutorizado = MutableStateFlow<String?>(null)
    val perfilAutorizado = _perfilAutorizado.asStateFlow()
    var perfilDesbloqueado: String?
        get() = _perfilAutorizado.value
        set(value) { _perfilAutorizado.value = value }
    var container = containerInicial
        private set

    private val _estado = MutableStateFlow(EstadoGeral(
        mesSelecionado = salvo.get<String>("mes")?.let(YearMonth::parse) ?: YearMonth.now(),
        termoBusca = salvo["busca"] ?: "", filtroChipId = salvo["chip"] ?: 0,
        filtroContaId = salvo["conta"], filtroCategoriaId = salvo["categoria"]
    ))
    val estado: StateFlow<EstadoGeral> = _estado.asStateFlow()

    private val _carregando = MutableStateFlow(false)
    val carregando: StateFlow<Boolean> = _carregando.asStateFlow()

    private val _mensagemAlerta = MutableStateFlow<String?>(null)
    val mensagemAlerta: StateFlow<String?> = _mensagemAlerta.asStateFlow()

    fun limparMensagem() {
        _mensagemAlerta.value = null
    }

    private var carregamentoJob: Job? = null
    private var acaoEmAndamento = false

    private fun executarAcao(bloco: suspend () -> Unit) {
        if (acaoEmAndamento) return
        acaoEmAndamento = true
        viewModelScope.launch {
            _carregando.value = true
            try {
                bloco()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtils.e("WalletViewModel", "Erro em executarAcao: ${e.message}", e)
                _mensagemAlerta.value = e.message ?: "Não foi possível concluir a operação. Tente novamente."
            } finally {
                acaoEmAndamento = false
                _carregando.value = false
            }
        }
    }

    fun selecionarPerfil(context: Context, id: String) = executarAcao {
        val novo = AppContainer(context, container.database, id)
        novo.database.withTransaction {
            if (novo.categoriaRepositorio.obterTodas(true).isEmpty()) {
                LuminousWalletDatabase.popularCategoriasPadrao(novo.database.categoriaDao(), id)
            }
        }
        carregamentoJob?.cancel()
        SegurancaUtils.salvarProprietarioAtivo(context, id)
        container = novo
        _resultadoFormulario.value = null
        for (chave in listOf("busca", "chip", "conta", "categoria", "rolagem")) salvo.remove<Any>(chave)
        _estado.value = EstadoGeral(mesSelecionado = _estado.value.mesSelecionado)
        carregarTudo()
    }

    fun carregarTudo() {
        carregamentoJob?.cancel()
        val container = this.container
        carregamentoJob = viewModelScope.launch {
            _carregando.value = true
            try {
                val mes = _estado.value.mesSelecionado
                val dados = withContext(Dispatchers.IO) {
                    // Gera previstos ao abrir o app (UC-05, Doc 3)
                    container.gerarPrevistosUseCase.executar()

                    val todasContas = container.contaRepositorio.obterTodas(true)
                    val contas = todasContas.filter { !it.arquivada }
                    val resumo = container.calcularSaldosUseCase.calcularResumoGeral(mes, container.proprietarioId)
                    val todosCartoes = container.cartaoRepositorio.obterTodos(true)
                    todosCartoes.forEach {
                        container.calcularFaturasECartaoUseCase.vincularComprasSemFatura(it, container.transacao)
                    }
                    val resumoCartoes = todosCartoes.mapNotNull {
                        container.calcularFaturasECartaoUseCase.calcularResumoCartao(it.id)
                    }.filter { !it.cartao.arquivado || it.faturas.any { fatura -> fatura.itens.isNotEmpty() } }

                    val lancamentosDoMes = container.lancamentoRepositorio.obterPorMes(mes, incluirExcluidos = false)
                    val todosLancamentos = container.lancamentoRepositorio.obterTodos(incluirExcluidos = true)
                    val ultimos = todosLancamentos.filterNot { it.excluido }.take(5)
                    val compromissos = container.compromissosUseCase.listar(todosLancamentos)
                    val todasCategorias = container.categoriaRepositorio.obterTodas(true)
                    val categorias = todasCategorias.filter { !it.arquivada }

                    val orcamentos = container.gerenciarOrcamentoUseCase.obterResumo(mes)
                    val metas = container.gerenciarMetasUseCase.obterResumoMetas()
                    val recorrencias = container.recorrenciaRepositorio.obterTodas(apenasAtivas = true)
                    val relatorio = container.relatoriosUseCase.obterRelatorioCompleto(mes, resumoCartoes.flatMap { it.faturas })
                    val lixeira = container.lancamentoRepositorio.obterLixeira()

                    EstadoGeral(
                        mesSelecionado = mes,
                        dadosCarregados = true,
                        todasContas = todasContas, todasCategorias = todasCategorias, todosCartoes = todosCartoes,
                        resumoGeral = resumo,
                        lancamentosMes = lancamentosDoMes,
                        ultimosLancamentos = ultimos,
                        contas = contas,
                        categorias = categorias,
                        cartoes = resumoCartoes,
                        orcamentos = orcamentos,
                        metas = metas,
                        recorrencias = recorrencias,
                        compromissos = compromissos,
                        relatorio = relatorio,
                        lixeira = lixeira
                    )
                }
                _estado.update {
                    dados.copy(termoBusca = it.termoBusca, filtroChipId = it.filtroChipId,
                        filtroContaId = it.filtroContaId, filtroCategoriaId = it.filtroCategoriaId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensagemAlerta.value = "Erro ao carregar dados: ${e.message}"
            } finally {
                _carregando.value = false
            }
        }
    }

    fun atualizarFiltroBusca(termo: String, chipId: Int) {
        salvo["busca"] = termo
        salvo["chip"] = chipId
        _estado.value = _estado.value.copy(termoBusca = termo, filtroChipId = chipId)
    }

    fun mudarMes(novoMes: YearMonth) {
        salvo["mes"] = novoMes.toString()
        salvo["rolagem"] = 0
        _estado.value = _estado.value.copy(mesSelecionado = novoMes)
        carregarTudo()
    }

    fun atualizarFiltros(contaId: String?, categoriaId: String?) {
        salvo["conta"] = contaId
        salvo["categoria"] = categoriaId
        salvo["rolagem"] = 0
        _estado.value = _estado.value.copy(filtroContaId = contaId, filtroCategoriaId = categoriaId)
    }

    fun guardarRolagem(y: Int) { salvo["rolagem"] = y }
    fun obterRolagem(): Int = salvo["rolagem"] ?: 0

    private val _resultadoFormulario = MutableStateFlow<ResultadoFormulario?>(null)
    val resultadoFormulario = _resultadoFormulario.asStateFlow()

    private fun formulario(chave: String, operacao: suspend () -> Result<*>) {
        if (acaoEmAndamento) return
        executarAcao {
            _resultadoFormulario.value = null
            val resultado = try { operacao() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure<Any>(IllegalStateException("Não foi possível salvar. Confira os campos e tente novamente.")) }
            resultado.fold(
                onSuccess = {
                    _resultadoFormulario.value = ResultadoFormulario(chave, true)
                    carregarTudo()
                },
                onFailure = { _resultadoFormulario.value = ResultadoFormulario(chave, false, it.message ?: "Não foi possível salvar.") }
            )
        }
    }

    fun salvarFormulario(r: RascunhoLancamento) = formulario(r.chave) {
        val valor = try { br.com.luminous.wallet.comum.MoedaUtils.converterTextoParaCentavos(r.valor) }
        catch (e: Exception) { return@formulario Result.failure<Lancamento>(IllegalArgumentException("Informe um valor válido em reais.")) }
        val conta = r.origem?.takeIf { it.startsWith("CONTA_") }?.removePrefix("CONTA_")
        val cartao = r.origem?.takeIf { it.startsWith("CARTAO_") }?.removePrefix("CARTAO_")
        if (r.tipo != TipoLancamento.TRANSFERENCIA && r.categoria == null) {
            return@formulario Result.failure<Lancamento>(IllegalArgumentException("Selecione uma categoria."))
        }
        val taxa = if (r.tipo == TipoLancamento.TRANSFERENCIA) {
            try { br.com.luminous.wallet.comum.MoedaUtils.converterTextoParaCentavos(r.taxa) }
            catch (e: Exception) { return@formulario Result.failure<Lancamento>(IllegalArgumentException("Informe uma taxa válida.")) }
        } else 0L
        if (r.id != null) container.editarLancamentoUseCase.executar(r.id, valor, r.data, r.situacao,
            conta, cartao, r.categoria, r.descricao, r.destino, taxa)
        else if (r.tipo == TipoLancamento.TRANSFERENCIA) container.transferirUseCase.executar(
            conta.orEmpty(), r.destino.orEmpty(), valor, r.data, r.descricao, r.chave, r.situacao, taxa)
        else container.registrarLancamentoUseCase.executar(r.tipo, valor, r.data, r.situacao,
            conta, cartao, r.categoria, r.descricao, r.chave)
    }

    fun salvarCadastro(chave: String, categoria: Boolean, id: String?, nome: String, tipo: Int, saldo: String) = formulario(chave) {
        if (categoria) container.gerenciarCadastrosUseCase.salvarCategoria(id, nome, TipoCategoria.entries[tipo], chave)
        else {
            val valor = if (id == null) try { br.com.luminous.wallet.comum.MoedaUtils.converterTextoParaCentavos(saldo) }
            catch (e: Exception) { return@formulario Result.failure<Conta>(IllegalArgumentException("Informe um saldo inicial válido.")) } else 0L
            container.gerenciarCadastrosUseCase.salvarConta(id, nome, TipoConta.entries[tipo], valor, chave)
        }
    }

    fun arquivarCadastro(categoria: Boolean, id: String, arquivado: Boolean) {
        arquivarCadastro(if (categoria) "categoria" else "conta", id, arquivado)
    }

    fun arquivarCadastro(tipo: String, id: String, arquivado: Boolean) = executarAcao {
        LogUtils.i("WalletViewModel", "arquivarCadastro: tipo=$tipo, id=$id, arquivado=$arquivado")
        val resultado = when (tipo) {
            "categoria" -> container.gerenciarCadastrosUseCase.arquivarCategoria(id, arquivado)
            "cartao" -> container.gerenciarCadastrosUseCase.arquivarCartao(id, arquivado)
            else -> container.gerenciarCadastrosUseCase.arquivarConta(id, arquivado)
        }
        resultado.fold(
            { 
                LogUtils.d("WalletViewModel", "arquivarCadastro sucesso: tipo=$tipo, id=$id")
                carregarTudo() 
            }, 
            { 
                LogUtils.e("WalletViewModel", "arquivarCadastro falha: tipo=$tipo, id=$id, erro=${it.message}")
                _mensagemAlerta.value = it.message 
            }
        )
    }

    fun efetivar(id: String) {
        executarAcao {
            val res = container.efetivarLancamentoUseCase.efetivar(id)
            res.fold(
                onSuccess = { carregarTudo() },
                onFailure = { _mensagemAlerta.value = it.message }
            )
        }
    }

    fun desfazerEfetivacao(id: String) {
        executarAcao {
            val res = container.efetivarLancamentoUseCase.desfazerEfetivacao(id)
            res.fold(
                onSuccess = { carregarTudo() },
                onFailure = { _mensagemAlerta.value = it.message }
            )
        }
    }

    fun excluir(id: String, motivo: String? = null) {
        executarAcao {
            val res = container.lixeiraLancamentoUseCase.excluir(id, motivo)
            res.fold(
                onSuccess = { carregarTudo() },
                onFailure = { _mensagemAlerta.value = it.message }
            )
        }
    }

    fun restaurar(id: String) {
        executarAcao {
            val res = container.lixeiraLancamentoUseCase.restaurar(id)
            res.fold(
                onSuccess = { carregarTudo() },
                onFailure = { _mensagemAlerta.value = it.message }
            )
        }
    }

    fun salvarRecorrencia(recorrencia: Recorrencia, onSucesso: () -> Unit) = executarAcao {
        val c = container
        c.transacao.executar {
            require(recorrencia.descricao.isNotBlank() && recorrencia.valor > 0) { "Informe descrição e valor." }
            require(recorrencia.contaId?.let { c.contaRepositorio.obterPorId(it)?.arquivada == false } == true) {
                "Selecione uma conta ativa."
            }
            c.recorrenciaRepositorio.salvar(recorrencia)
            c.gerarPrevistosUseCase.executar()
        }
        carregarTudo()
        onSucesso()
    }

    fun encerrarRecorrencia(id: String, motivo: String) = executarAcao {
        val c = container
        c.transacao.executar {
            require(motivo.isNotBlank()) { "Informe o motivo do encerramento." }
            val recorrencia = requireNotNull(c.recorrenciaRepositorio.obterPorId(id)) { "Recorrência indisponível." }
            c.recorrenciaRepositorio.desativar(recorrencia.id)
            c.lancamentoRepositorio.obterPorRecorrencia(id)
                .filter { !it.excluido && it.situacao == StatusLancamento.PREVISTO && it.data >= LocalDate.now() }
                .forEach { item ->
                    if (item.ehCompromisso()) {
                        if (item.valorAindaPrevisto(c.lancamentoRepositorio) > 0) c.compromissosUseCase.cancelar(item.id, motivo)
                    } else if (item.faturaId?.let { c.faturaRepositorio.obterPorId(it)?.fechadaHoje() } != true &&
                        c.lancamentoRepositorio.obterVinculados(item.id).isEmpty()) {
                        c.lixeiraLancamentoUseCase.excluir(item.id).getOrThrow()
                    }
                }
            c.auditoriaRepositorio.registrar(EventoAuditoria(entidade = "Recorrencia", entidadeId = id,
                operacao = "ENCERRAMENTO", depois = motivo.trim()))
        }
        carregarTudo()
    }

    suspend fun comentarios(id: String): List<EventoAuditoria> =
        container.auditoriaRepositorio.obterTodos()
            .filter { it.entidadeId == id && it.entidade == "Lancamento" && it.operacao == "COMENTARIO" }

    fun adicionarComentario(id: String, texto: String, onSucesso: () -> Unit) = executarAcao {
        val c = container
        c.transacao.executar {
            require(c.lancamentoRepositorio.obterPorId(id)?.excluido == false) { "Lançamento indisponível." }
            require(texto.isNotBlank() && texto.length <= 2_000) { "Escreva até 2.000 caracteres." }
            c.auditoriaRepositorio.registrar(EventoAuditoria(entidade = "Lancamento", entidadeId = id,
                operacao = "COMENTARIO", depois = texto.trim()))
        }
        onSucesso()
    }

    fun ajustarSaldo(id: String, novoSaldo: Long, motivo: String, onSucesso: () -> Unit) = executarAcao {
        require(container.contaRepositorio.obterPorId(id)?.arquivada == false) { "Selecione uma conta ativa." }
        container.ajustarSaldoUseCase.executar(id, novoSaldo, motivo).getOrThrow()
        carregarTudo()
        onSucesso()
    }

    fun pagarCompromisso(id: String, conta: String, principal: Long, encargos: Long, data: LocalDate,
        chave: String, onSucesso: () -> Unit) = executarAcao {
        container.compromissosUseCase.pagar(id, conta, principal, encargos, data, chave)
        carregarTudo()
        onSucesso()
    }

    fun cancelarCompromisso(id: String, motivo: String, onSucesso: () -> Unit) = executarAcao {
        container.compromissosUseCase.cancelar(id, motivo)
        carregarTudo()
        onSucesso()
    }

    fun retificarFatura(id: String, valor: Long, estorno: Boolean, motivo: String, data: LocalDate,
        chave: String, onSucesso: () -> Unit) = executarAcao {
        container.retificarFaturaUseCase.executar(id, valor, estorno, motivo, data, chave)
        carregarTudo()
        onSucesso()
    }

    fun aplicarParcelas(previa: PreviaParcelas, motivo: String, chave: String, onSucesso: () -> Unit) = executarAcao {
        container.gerenciarParcelasUseCase.aplicar(previa, motivo, chave)
        carregarTudo()
        onSucesso()
    }

    fun pagarFatura(faturaId: String, contaOrigemId: String, valorPago: Long, chaveIdempotencia: String? = null,
        data: LocalDate = LocalDate.now(), encargos: Long = 0, onSucesso: () -> Unit) {
        executarAcao {
            val res = container.pagarFaturaUseCase.executar(faturaId, contaOrigemId, valorPago, data, chaveIdempotencia, encargos)
            res.fold(
                onSuccess = {
                    carregarTudo()
                    onSucesso()
                },
                onFailure = {
                    _mensagemAlerta.value = it.message ?: "Erro no pagamento da fatura."
                }
            )
        }
    }

    fun registrarParcelamento(
        valorTotal: Long,
        parcelas: Int,
        dataPrimeira: LocalDate,
        contaId: String?,
        cartaoId: String?,
        categoriaId: String?,
        descricao: String?,
        chaveIdempotencia: String? = null,
        onSucesso: () -> Unit
    ) {
        executarAcao {
            val res = container.registrarParcelamentoUseCase.executar(
                valorTotal, parcelas, dataPrimeira, contaId, cartaoId, categoriaId, descricao,
                chaveIdempotencia, primeiraDataEhVencimento = true
            )
            res.fold(
                onSuccess = {
                    carregarTudo()
                    onSucesso()
                },
                onFailure = {
                    _mensagemAlerta.value = it.message ?: "Erro ao registrar parcelamento."
                }
            )
        }
    }

    fun salvarConta(nome: String, tipo: TipoConta, saldoInicial: Long, onSucesso: () -> Unit) {
        executarAcao {
            require(nome.isNotBlank()) { "Informe o nome da conta." }
            container.contaRepositorio.salvar(
                Conta(nome = nome, tipo = tipo, saldoInicial = saldoInicial)
            )
            carregarTudo()
            onSucesso()
        }
    }

    fun salvarCartao(
        nome: String,
        limite: Long,
        fechamento: Int,
        vencimento: Int,
        id: String? = null,
        arquivado: Boolean = false,
        onSucesso: () -> Unit = {}
    ) {
        executarAcao {
            require(nome.isNotBlank() && limite > 0 && fechamento in 1..31 && vencimento in 1..31) { "Confira nome, limite e dias do cartão." }
            val existente = id?.let { requireNotNull(container.cartaoRepositorio.obterPorId(it)) { "Cartão não encontrado." } }
            val cartao = existente ?: Cartao(nome = nome, limite = limite, diaFechamento = fechamento, diaVencimento = vencimento)
            container.cartaoRepositorio.salvar(cartao.copy(
                nome = nome, limite = limite, diaFechamento = fechamento, diaVencimento = vencimento, arquivado = arquivado
            ))
            carregarTudo()
            onSucesso()
        }
    }

    fun arquivarCartao(cartaoId: String, arquivado: Boolean) {
        executarAcao {
            container.cartaoRepositorio.arquivar(cartaoId, arquivado)
            carregarTudo()
        }
    }

    fun definirOrcamento(categoriaId: String, limite: Long, aoSalvar: () -> Unit) {
        executarAcao {
            container.gerenciarOrcamentoUseCase.definirLimite(_estado.value.mesSelecionado, categoriaId, limite)
            carregarTudo()
            aoSalvar()
        }
    }

    fun copiarOrcamentoAnterior() {
        executarAcao {
            val count = container.gerenciarOrcamentoUseCase.copiarMesAnterior(_estado.value.mesSelecionado)
            if (count > 0) {
                carregarTudo()
                _mensagemAlerta.value = "Orçamentos do mês anterior salvos neste aparelho."
            } else {
                _mensagemAlerta.value = "Nenhum orçamento encontrado no mês anterior."
            }
        }
    }

    fun salvarMeta(nome: String, valorAlvo: Long, prazo: LocalDate?, onSucesso: () -> Unit) {
        executarAcao {
            container.gerenciarMetasUseCase.salvarMeta(nome, valorAlvo, prazo)
            carregarTudo()
            onSucesso()
        }
    }

    fun editarMeta(id: String, nome: String, valorAlvo: Long, prazo: LocalDate?, onSucesso: () -> Unit) = executarAcao {
        container.gerenciarMetasUseCase.editarMeta(id, nome, valorAlvo, prazo)
        carregarTudo()
        onSucesso()
    }

    fun registrarAporte(metaId: String, valor: Long, contaReserva: String, contaOrigem: String?,
        chave: String, onSucesso: () -> Unit) = executarAcao {
        container.gerenciarMetasUseCase.registrarAporte(metaId, valor, contaReservaId = contaReserva,
            contaOrigemId = contaOrigem, chave = chave)
        carregarTudo()
        onSucesso()
    }
}
