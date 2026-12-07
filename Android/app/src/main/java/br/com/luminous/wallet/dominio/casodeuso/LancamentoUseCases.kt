package br.com.luminous.wallet.dominio.casodeuso

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.dominio.repositorio.*
import java.time.LocalDate

class RegistrarLancamentoUseCase(
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val cartaoRepositorio: CartaoRepositorio,
    private val faturaRepositorio: FaturaRepositorio,
    private val categoriaRepositorio: CategoriaRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val contaRepositorio: ContaRepositorio
) {
    suspend fun executar(
        tipo: TipoLancamento,
        valor: Long,
        data: LocalDate,
        situacao: StatusLancamento,
        contaId: String? = null,
        cartaoId: String? = null,
        categoriaId: String? = null,
        descricao: String? = null,
        chaveIdempotencia: String? = null
    ): Result<Lancamento> = transacao.executar transacao@{
        if (valor <= 0) {
            return@transacao Result.failure(IllegalArgumentException("Informe um valor maior que zero."))
        }

        // RN-13: Um lançamento não pode ser efetivado com data futura
        if (situacao == StatusLancamento.EFETIVADO && data.isAfter(LocalDate.now())) {
            return@transacao Result.failure(IllegalStateException("Este lançamento tem data futura. Mantenha como Previsto até a data chegar."))
        }

        if (chaveIdempotencia != null) {
            val existente = lancamentoRepositorio.obterPorChaveIdempotencia(chaveIdempotencia)
            if (existente != null) {
                return@transacao Result.success(existente)
            }
        }

        if (tipo !in listOf(TipoLancamento.RECEITA, TipoLancamento.DESPESA)) {
            return@transacao Result.failure(IllegalArgumentException("Use a operação específica para transferência ou pagamento de fatura."))
        }
        if ((contaId == null) == (cartaoId == null) || (cartaoId != null && tipo != TipoLancamento.DESPESA)) {
            return@transacao Result.failure(IllegalArgumentException("Selecione uma conta ou um cartão para a despesa; receitas exigem uma conta."))
        }
        if (contaId != null && contaRepositorio.obterPorId(contaId)?.arquivada != false) {
            return@transacao Result.failure(IllegalArgumentException("Conta não encontrada ou arquivada."))
        }
        if (categoriaId != null) {
            val categoria = categoriaRepositorio.obterPorId(categoriaId)
            val tipoEsperado = if (tipo == TipoLancamento.RECEITA) TipoCategoria.RECEITA else TipoCategoria.DESPESA
            if (categoria == null || categoria.arquivada || categoria.tipo != tipoEsperado || categoria.nome.equals("Ajuste de saldo", true)) {
                return@transacao Result.failure(IllegalArgumentException("Categoria inválida para este lançamento."))
            }
        }

        var faturaIdFinal: String? = null

        // RN-07: Se for no cartão, vincula automaticamente à fatura correta
        if (cartaoId != null) {
            val cartao = cartaoRepositorio.obterPorId(cartaoId)
                ?: return@transacao Result.failure(IllegalArgumentException("Cartão não encontrado."))
            if (cartao.arquivado) return@transacao Result.failure(IllegalArgumentException("Cartão arquivado."))

            val (mesFatura, dataFechamento, dataVencimento) = DataUtils.calcularCicloFatura(
                dataCompra = data,
                diaFechamento = cartao.diaFechamento,
                diaVencimento = cartao.diaVencimento
            )

            var fatura = faturaRepositorio.obterPorCartaoEMes(cartaoId, mesFatura)
            if (fatura?.fechadaHoje() == true) {
                return@transacao Result.failure(IllegalArgumentException("A fatura fechou. Registre a retificação no histórico."))
            }
            if (fatura == null) {
                fatura = Fatura(
                    cartaoId = cartaoId,
                    mesReferencia = mesFatura,
                    dataFechamento = dataFechamento,
                    dataVencimento = dataVencimento,
                    status = if (LocalDate.now().isAfter(dataFechamento)) StatusFatura.FECHADA else StatusFatura.ABERTA
                )
                faturaRepositorio.salvar(fatura)
            }
            faturaIdFinal = fatura.id
        }

        val lancamento = Lancamento(
            tipo = tipo,
            valor = valor,
            data = data,
            situacao = situacao,
            contaId = contaId,
            cartaoId = cartaoId,
            faturaId = faturaIdFinal,
            categoriaId = categoriaId,
            descricao = descricao,
            chaveIdempotencia = chaveIdempotencia
        )

        lancamentoRepositorio.salvar(lancamento)
        atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, faturaIdFinal)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = lancamento.id,
                operacao = "CRIACAO",
                depois = "tipo=${lancamento.tipo}, valor=${lancamento.valor}, data=${lancamento.data}"
            )
        )

        return@transacao Result.success(lancamento)
    }
}

class TransferirUseCase(
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val contaRepositorio: ContaRepositorio
) {
    suspend fun executar(
        contaOrigemId: String,
        contaDestinoId: String,
        valor: Long,
        data: LocalDate,
        descricao: String? = null,
        chaveIdempotencia: String? = null,
        situacao: StatusLancamento? = null,
        taxa: Long = 0
    ): Result<Lancamento> = transacao.executar transacao@{
        chaveIdempotencia?.let { lancamentoRepositorio.obterPorChaveIdempotencia(it) }?.let {
            return@transacao Result.success(it)
        }
        if (taxa < 0 || (valor > 0 && taxa > Long.MAX_VALUE - valor)) {
            return@transacao Result.failure(IllegalArgumentException("Informe uma taxa válida."))
        }
        if (valor <= 0) {
            return@transacao Result.failure(IllegalArgumentException("Informe um valor maior que zero."))
        }
        if (contaOrigemId == contaDestinoId) {
            return@transacao Result.failure(IllegalArgumentException("A conta de destino precisa ser diferente da conta de origem."))
        }
        if (listOf(contaOrigemId, contaDestinoId).any { contaRepositorio.obterPorId(it)?.arquivada != false }) {
            return@transacao Result.failure(IllegalArgumentException("Selecione contas existentes e ativas."))
        }

        val situacaoFinal = situacao ?: if (data > LocalDate.now()) StatusLancamento.PREVISTO else StatusLancamento.EFETIVADO
        if (data > LocalDate.now() && situacaoFinal == StatusLancamento.EFETIVADO) {
            return@transacao Result.failure(IllegalArgumentException("Data futura deve permanecer como Previsto."))
        }
        val transfer = Lancamento(
            tipo = TipoLancamento.TRANSFERENCIA,
            valor = valor,
            data = data,
            situacao = situacaoFinal,
            contaId = contaOrigemId,
            contaDestinoId = contaDestinoId,
            descricao = descricao ?: "Transferência entre contas",
            chaveIdempotencia = chaveIdempotencia,
            encargos = taxa
        )

        lancamentoRepositorio.salvar(transfer)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = transfer.id,
                operacao = "TRANSFERENCIA",
                depois = "origem=$contaOrigemId, destino=$contaDestinoId, valor=$valor, taxa=$taxa"
            )
        )

        return@transacao Result.success(transfer)
    }
}

class AjustarSaldoUseCase(
    private val calcularSaldosUseCase: CalcularSaldosUseCase,
    private val categoriaRepositorio: CategoriaRepositorio,
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao
) {
    suspend fun executar(contaId: String, saldoRealInformado: Long, motivo: String): Result<Lancamento?> = transacao.executar transacao@{
        if (motivo.isBlank()) return@transacao Result.failure(IllegalArgumentException("Informe o motivo do ajuste."))
        if (!calcularSaldosUseCase.contaExiste(contaId)) {
            return@transacao Result.failure(IllegalArgumentException("Conta não encontrada."))
        }
        val saldoAtual = calcularSaldosUseCase.calcularSaldoAtual(contaId)
        val diferenca = try {
            Math.subtractExact(saldoRealInformado, saldoAtual).also { require(it != Long.MIN_VALUE) }
        } catch (e: Exception) {
            return@transacao Result.failure(IllegalArgumentException("A diferença de saldo excede o valor permitido."))
        }

        if (diferenca == 0L) {
            return@transacao Result.success(null) // Nenhuma alteração necessária
        }

        // Busca ou cria categoria padrão "Ajuste de saldo"
        val tipoCat = if (diferenca > 0) TipoCategoria.RECEITA else TipoCategoria.DESPESA
        var catAjuste = categoriaRepositorio.obterPorTipo(tipoCat, apenasAtivas = false)
            .firstOrNull { it.nome.equals("Ajuste de saldo", ignoreCase = true) }

        if (catAjuste == null) {
            catAjuste = Categoria(
                nome = "Ajuste de saldo",
                tipo = tipoCat
            )
            categoriaRepositorio.salvar(catAjuste)
        }

        val tipoLancamento = if (diferenca > 0) TipoLancamento.RECEITA else TipoLancamento.DESPESA
        val valorLancamento = kotlin.math.abs(diferenca)

        val lancamento = Lancamento(
            tipo = tipoLancamento,
            valor = valorLancamento,
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            contaId = contaId,
            categoriaId = catAjuste.id,
            descricao = motivo.trim(),
            ajusteSaldo = true
        )

        lancamentoRepositorio.salvar(lancamento)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Conta",
                entidadeId = contaId,
                operacao = "AJUSTE_SALDO",
                antes = "saldoAtual=$saldoAtual",
                depois = "saldoReal=$saldoRealInformado, diferenca=$diferenca, motivo=${motivo.trim()}"
            )
        )

        return@transacao Result.success(lancamento)
    }
}

class EfetivarLancamentoUseCase(
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val faturaRepositorio: FaturaRepositorio,
    private val metas: MetaRepositorio? = null
) {
    suspend fun efetivar(id: String): Result<Unit> = transacao.executar transacao@{
        val lancamento = lancamentoRepositorio.obterPorId(id)
            ?: return@transacao Result.failure(IllegalArgumentException("Lançamento não encontrado."))
        if (metas?.obterAportePorLancamento(id) != null) {
            return@transacao Result.failure(IllegalArgumentException("A transferência pertence a um aporte."))
        }
        if (lancamento.tipo.eventoVinculado) {
            return@transacao Result.failure(IllegalArgumentException("Este evento faz parte do histórico vinculado."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamentoRepositorio.obterVinculados(id).isNotEmpty()) {
            return@transacao Result.failure(IllegalArgumentException("Use o fluxo do compromisso ou da fatura para alterar o saldo em aberto."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamento.faturaId?.let {
                faturaRepositorio.obterPorId(it)?.fechadaHoje()
            } == true) {
            return@transacao Result.failure(IllegalArgumentException("A fatura fechou. Use uma retificação vinculada."))
        }

        if (lancamento.excluido) return@transacao Result.failure(IllegalStateException("Restaure o lançamento antes de efetivá-lo."))
        if (lancamento.situacao == StatusLancamento.EFETIVADO) return@transacao Result.success(Unit)

        if (lancamento.data.isAfter(LocalDate.now())) {
            return@transacao Result.failure(IllegalStateException("Este lançamento tem data futura. Mantenha como Previsto até a data chegar."))
        }
        validarAlteracaoFatura(lancamentoRepositorio, lancamento, excluido = false, situacao = StatusLancamento.EFETIVADO)?.let {
            return@transacao Result.failure(it)
        }

        lancamentoRepositorio.atualizarSituacao(id, StatusLancamento.EFETIVADO)
        atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, lancamento.faturaId)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = id,
                operacao = "EFETIVAR",
                antes = "situacao=${lancamento.situacao}",
                depois = "situacao=${StatusLancamento.EFETIVADO}"
            )
        )

        return@transacao Result.success(Unit)
    }

    suspend fun desfazerEfetivacao(id: String): Result<Unit> = transacao.executar transacao@{
        val lancamento = lancamentoRepositorio.obterPorId(id)
            ?: return@transacao Result.failure(IllegalArgumentException("Lançamento não encontrado."))
        if (metas?.obterAportePorLancamento(id) != null) {
            return@transacao Result.failure(IllegalArgumentException("A transferência pertence a um aporte."))
        }
        if (lancamento.tipo.eventoVinculado) {
            return@transacao Result.failure(IllegalArgumentException("Este evento faz parte do histórico vinculado."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamentoRepositorio.obterVinculados(id).isNotEmpty()) {
            return@transacao Result.failure(IllegalArgumentException("Use o fluxo do compromisso ou da fatura para alterar o saldo em aberto."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamento.faturaId?.let {
                faturaRepositorio.obterPorId(it)?.fechadaHoje()
            } == true) {
            return@transacao Result.failure(IllegalArgumentException("A fatura fechou. Use uma retificação vinculada."))
        }

        if (lancamento.excluido) return@transacao Result.failure(IllegalStateException("Restaure o lançamento antes de alterá-lo."))
        if (lancamento.situacao == StatusLancamento.PREVISTO) return@transacao Result.success(Unit)

        lancamentoRepositorio.atualizarSituacao(id, StatusLancamento.PREVISTO)
        atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, lancamento.faturaId)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = id,
                operacao = "DESFAZER_EFETIVACAO",
                antes = "situacao=${lancamento.situacao}",
                depois = "situacao=${StatusLancamento.PREVISTO}"
            )
        )

        return@transacao Result.success(Unit)
    }
}

class LixeiraLancamentoUseCase(
    private val lancamentoRepositorio: LancamentoRepositorio,
    private val auditoriaRepositorio: AuditoriaRepositorio,
    private val transacao: Transacao,
    private val faturaRepositorio: FaturaRepositorio,
    private val metas: MetaRepositorio? = null
) {
    suspend fun excluir(id: String, motivo: String? = null): Result<Unit> = transacao.executar transacao@{
        val lancamento = lancamentoRepositorio.obterPorId(id)
            ?: return@transacao Result.failure(IllegalArgumentException("Lançamento não encontrado."))
        if (metas?.obterAportePorLancamento(id) != null) {
            return@transacao Result.failure(IllegalArgumentException("A transferência pertence a um aporte."))
        }
        if (lancamento.tipo.eventoVinculado) {
            return@transacao Result.failure(IllegalArgumentException("Este evento faz parte do histórico vinculado."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamentoRepositorio.obterVinculados(id).isNotEmpty()) {
            return@transacao Result.failure(IllegalArgumentException("Use o fluxo do compromisso ou da fatura para alterar o saldo em aberto."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamento.faturaId?.let {
                faturaRepositorio.obterPorId(it)?.fechadaHoje()
            } == true) {
            return@transacao Result.failure(IllegalArgumentException("A fatura fechou. Use uma retificação vinculada."))
        }

        if (lancamento.excluido) return@transacao Result.success(Unit)
        if (lancamento.planoParcelasId != null) {
            if (motivo.isNullOrBlank()) {
                return@transacao Result.failure(IllegalArgumentException("Informe o motivo do cancelamento."))
            }
            if (!lancamento.futuraPendente()) {
                return@transacao Result.failure(IllegalArgumentException("Só é possível cancelar parcelas futuras previstas."))
            }
            val faturaId = lancamento.faturaId
            if (faturaId != null && lancamentoRepositorio.obterPorFatura(faturaId).any {
                    !it.excluido && it.tipo == TipoLancamento.PAGAMENTO_FATURA && it.situacao == StatusLancamento.EFETIVADO
                }) {
                return@transacao Result.failure(IllegalArgumentException("A fatura tem pagamento registrado."))
            }
        }
        validarAlteracaoFatura(lancamentoRepositorio, lancamento, excluido = true)?.let {
            return@transacao Result.failure(it)
        }

        lancamentoRepositorio.marcarExcluido(id, true)
        atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, lancamento.faturaId)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = id,
                operacao = "EXCLUSAO_LIXEIRA",
                depois = motivo?.let { "excluido=true, motivo=${it.trim()}" } ?: "excluido=true"
            )
        )

        return@transacao Result.success(Unit)
    }

    suspend fun restaurar(id: String): Result<Unit> = transacao.executar transacao@{
        val lancamento = lancamentoRepositorio.obterPorId(id)
            ?: return@transacao Result.failure(IllegalArgumentException("Lançamento não encontrado."))
        if (metas?.obterAportePorLancamento(id) != null) {
            return@transacao Result.failure(IllegalArgumentException("A transferência pertence a um aporte."))
        }
        if (lancamento.tipo.eventoVinculado) {
            return@transacao Result.failure(IllegalArgumentException("Este evento faz parte do histórico vinculado."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamentoRepositorio.obterVinculados(id).isNotEmpty()) {
            return@transacao Result.failure(IllegalArgumentException("Use o fluxo do compromisso ou da fatura para alterar o saldo em aberto."))
        }
        if (lancamento.tipo == TipoLancamento.DESPESA && lancamento.faturaId?.let {
                faturaRepositorio.obterPorId(it)?.fechadaHoje()
            } == true) {
            return@transacao Result.failure(IllegalArgumentException("A fatura fechou. Use uma retificação vinculada."))
        }

        if (!lancamento.excluido) return@transacao Result.success(Unit)
        validarAlteracaoFatura(lancamentoRepositorio, lancamento, excluido = false)?.let {
            return@transacao Result.failure(it)
        }

        lancamentoRepositorio.marcarExcluido(id, false)
        atualizarStatusFatura(faturaRepositorio, lancamentoRepositorio, lancamento.faturaId)

        auditoriaRepositorio.registrar(
            EventoAuditoria(
                entidade = "Lancamento",
                entidadeId = id,
                operacao = "RESTAURACAO_LIXEIRA",
                depois = "excluido=false"
            )
        )

        return@transacao Result.success(Unit)
    }
}

