package br.com.luminous.wallet

import br.com.luminous.wallet.comum.DataUtils
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.casodeuso.*
import br.com.luminous.wallet.dominio.modelo.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class RegrasFinanceirasTest {

    private lateinit var contaRepo: FakeContaRepositorio
    private lateinit var catRepo: FakeCategoriaRepositorio
    private lateinit var lancRepo: FakeLancamentoRepositorio
    private lateinit var cartaoRepo: FakeCartaoRepositorio
    private lateinit var faturaRepo: FakeFaturaRepositorio
    private lateinit var planoRepo: FakePlanoParcelasRepositorio
    private lateinit var recRepo: FakeRecorrenciaRepositorio
    private lateinit var orcRepo: FakeOrcamentoRepositorio
    private lateinit var metaRepo: FakeMetaRepositorio
    private lateinit var auditRepo: FakeAuditoriaRepositorio

    private lateinit var calcularSaldos: CalcularSaldosUseCase
    private lateinit var registrarLancamento: RegistrarLancamentoUseCase
    private lateinit var transferir: TransferirUseCase
    private lateinit var ajustarSaldo: AjustarSaldoUseCase
    private lateinit var efetivarLancamento: EfetivarLancamentoUseCase
    private lateinit var lixeira: LixeiraLancamentoUseCase
    private lateinit var calcularFatura: CalcularFaturasECartaoUseCase
    private lateinit var pagarFatura: PagarFaturaUseCase
    private lateinit var registrarParcelamento: RegistrarParcelamentoUseCase
    private lateinit var gerarPrevistos: GerarPrevistosUseCase
    private lateinit var gerenciarOrcamento: GerenciarOrcamentoUseCase
    private lateinit var gerenciarMetas: GerenciarMetasUseCase

    @Before
    fun setup() {
        contaRepo = FakeContaRepositorio()
        catRepo = FakeCategoriaRepositorio()
        lancRepo = FakeLancamentoRepositorio()
        cartaoRepo = FakeCartaoRepositorio()
        faturaRepo = FakeFaturaRepositorio()
        planoRepo = FakePlanoParcelasRepositorio()
        recRepo = FakeRecorrenciaRepositorio()
        orcRepo = FakeOrcamentoRepositorio()
        metaRepo = FakeMetaRepositorio()
        auditRepo = FakeAuditoriaRepositorio()

        calcularSaldos = CalcularSaldosUseCase(contaRepo, lancRepo)
        registrarLancamento = RegistrarLancamentoUseCase(lancRepo, cartaoRepo, faturaRepo, catRepo, auditRepo, TransacaoTeste, contaRepo)
        transferir = TransferirUseCase(lancRepo, auditRepo, TransacaoTeste, contaRepo)
        ajustarSaldo = AjustarSaldoUseCase(calcularSaldos, catRepo, lancRepo, auditRepo, TransacaoTeste)
        efetivarLancamento = EfetivarLancamentoUseCase(lancRepo, auditRepo, TransacaoTeste, faturaRepo)
        lixeira = LixeiraLancamentoUseCase(lancRepo, auditRepo, TransacaoTeste, faturaRepo)
        calcularFatura = CalcularFaturasECartaoUseCase(cartaoRepo, faturaRepo, lancRepo)
        pagarFatura = PagarFaturaUseCase(faturaRepo, lancRepo, calcularFatura, auditRepo, TransacaoTeste, contaRepo)
        registrarParcelamento = RegistrarParcelamentoUseCase(planoRepo, lancRepo, cartaoRepo, faturaRepo, auditRepo, TransacaoTeste, contaRepo, catRepo)
        gerarPrevistos = GerarPrevistosUseCase(recRepo, lancRepo, cartaoRepo, faturaRepo, TransacaoTeste)
        gerenciarOrcamento = GerenciarOrcamentoUseCase(orcRepo, catRepo, lancRepo)
        gerenciarMetas = GerenciarMetasUseCase(metaRepo)
    }

    @Test
    fun t01_despesaEfetivadaReduzSaldoEDespesaDoMes() = runBlocking {
        // Conta corrente de R$ 2.349,50
        val cc = Conta(id = "cc1", nome = "Conta Corrente", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 234950L)
        contaRepo.salvar(cc)

        val res = registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 45050L, // R$ 450,50
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            contaId = cc.id
        )
        assertTrue(res.isSuccess)

        val saldo = calcularSaldos.calcularSaldoAtual(cc.id)
        assertEquals(189900L, saldo) // R$ 1.899,00
    }

    @Test
    fun t02_receitaEfetivadaAumentaSaldo() = runBlocking {
        val cc = Conta(id = "cc1", nome = "Conta Corrente", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 0L)
        contaRepo.salvar(cc)

        registrarLancamento.executar(
            tipo = TipoLancamento.RECEITA,
            valor = 300000L, // R$ 3.000,00
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            contaId = cc.id
        )

        val saldo = calcularSaldos.calcularSaldoAtual(cc.id)
        assertEquals(300000L, saldo)
    }

    @Test
    fun t03_despesaPrevistaNaoAlteraSaldoAtualMasAlteraPrevisto() = runBlocking {
        val cc = Conta(id = "cc1", nome = "Conta Corrente", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L)
        contaRepo.salvar(cc)

        registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 9990L, // R$ 99,90
            data = LocalDate.now().plusDays(2),
            situacao = StatusLancamento.PREVISTO,
            contaId = cc.id
        )

        val saldoAtual = calcularSaldos.calcularSaldoAtual(cc.id)
        assertEquals(100000L, saldoAtual) // Inalterado

        val saldoPrevisto = calcularSaldos.calcularSaldoPrevisto(cc.id, LocalDate.now().plusDays(5))
        assertEquals(90010L, saldoPrevisto) // 1000,00 - 99,90 = 900,10
    }

    @Test
    fun t04_efetivarEDesfazerEfetivacao() = runBlocking {
        val cc = Conta(id = "cc1", nome = "Conta Corrente", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L)
        contaRepo.salvar(cc)

        val lanc = registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 10000L,
            data = LocalDate.now(),
            situacao = StatusLancamento.PREVISTO,
            contaId = cc.id
        ).getOrThrow()

        assertEquals(100000L, calcularSaldos.calcularSaldoAtual(cc.id))

        efetivarLancamento.efetivar(lanc.id)
        assertEquals(90000L, calcularSaldos.calcularSaldoAtual(cc.id))

        efetivarLancamento.desfazerEfetivacao(lanc.id)
        assertEquals(100000L, calcularSaldos.calcularSaldoAtual(cc.id))
    }

    @Test
    fun t05_e_t06_transferenciaEntreContas() = runBlocking {
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L)
        val poup = Conta(id = "poup", nome = "Poupança", tipo = TipoConta.POUPANCA, saldoInicial = 0L)
        contaRepo.salvar(cc)
        contaRepo.salvar(poup)

        // T06: Origem igual ao destino
        val resFalha = transferir.executar(cc.id, cc.id, 50000L, LocalDate.now())
        assertTrue(resFalha.isFailure)

        // T05: Transferência de R$ 500,00
        val resSucesso = transferir.executar(cc.id, poup.id, 50000L, LocalDate.now())
        assertTrue(resSucesso.isSuccess)

        assertEquals(50000L, calcularSaldos.calcularSaldoAtual(cc.id))
        assertEquals(50000L, calcularSaldos.calcularSaldoAtual(poup.id))

        // Não entra em receitas e despesas
        val resumo = calcularSaldos.calcularResumoGeral(YearMonth.now())
        assertEquals(0L, resumo.receitasMes)
        assertEquals(0L, resumo.despesasMes)
    }

    @Test
    fun t07_compraNoCartaoNaoAlteraContaMasConsomeLimite() = runBlocking {
        val cartao = Cartao(id = "c1", nome = "Nubank", limite = 100000L, diaFechamento = 10, diaVencimento = 17)
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 50000L)
        cartaoRepo.salvar(cartao)
        contaRepo.salvar(cc)

        registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 20000L, // R$ 200,00
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            cartaoId = cartao.id
        )

        // Saldo da conta inalterado (RN-05)
        assertEquals(50000L, calcularSaldos.calcularSaldoAtual(cc.id))

        // Limite disponível reduzido em 200,00
        val resumoCartao = calcularFatura.calcularResumoCartao(cartao.id)!!
        assertEquals(20000L, resumoCartao.limiteComprometido)
        assertEquals(80000L, resumoCartao.limiteDisponivel)
    }

    @Test
    fun t08_e_t09_regraCicloFaturaFechamentoVencimento() {
        // Fechamento no dia 10 e vencimento no dia 17
        val diaFechamento = 10
        val diaVencimento = 17

        // T08: Compra no dia 10 (fechamento) entra na fatura que fecha no mesmo mês
        val compraDia10 = LocalDate.of(2026, 11, 10)
        val (mesFatura10, dataFech10, dataVenc10) = DataUtils.calcularCicloFatura(compraDia10, diaFechamento, diaVencimento)
        assertEquals(YearMonth.of(2026, 11), mesFatura10)
        assertEquals(LocalDate.of(2026, 11, 10), dataFech10)
        assertEquals(LocalDate.of(2026, 11, 17), dataVenc10)

        // T09: Compra no dia 11 (após fechamento) entra na fatura do mês seguinte
        val compraDia11 = LocalDate.of(2026, 11, 11)
        val (mesFatura11, dataFech11, dataVenc11) = DataUtils.calcularCicloFatura(compraDia11, diaFechamento, diaVencimento)
        assertEquals(YearMonth.of(2026, 12), mesFatura11)
        assertEquals(LocalDate.of(2026, 12, 10), dataFech11)
        assertEquals(LocalDate.of(2026, 12, 17), dataVenc11)
    }

    @Test
    fun t10_e_t11_e_t12_pagamentoFatura() = runBlocking {
        val cartao = Cartao(id = "c1", nome = "Nubank", limite = 100000L, diaFechamento = 10, diaVencimento = 17)
        val fatura = Fatura(id = "f1", cartaoId = cartao.id, mesReferencia = YearMonth.of(2026, 11), dataFechamento = LocalDate.of(2026, 11, 10), dataVencimento = LocalDate.of(2026, 11, 17))
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L)
        cartaoRepo.salvar(cartao)
        faturaRepo.salvar(fatura)
        contaRepo.salvar(cc)

        // Compra de R$ 480,00 na fatura
        lancRepo.salvar(
            Lancamento(tipo = TipoLancamento.DESPESA, valor = 48000L, data = LocalDate.of(2026, 11, 5), situacao = StatusLancamento.EFETIVADO, cartaoId = cartao.id, faturaId = fatura.id)
        )

        assertEquals(48000L, calcularFatura.calcularRestanteFatura(fatura.id))

        // T11: Pagamento parcial de R$ 200,00
        val resParcial = pagarFatura.executar(fatura.id, cc.id, 20000L, LocalDate.now())
        assertTrue(resParcial.isSuccess)
        assertEquals(28000L, calcularFatura.calcularRestanteFatura(fatura.id))
        assertEquals(StatusFatura.PARCIALMENTE_PAGA, faturaRepo.obterPorId(fatura.id)!!.status)

        // T12: Tentar pagar R$ 300,00 quando restam apenas R$ 280,00 -> Bloqueado
        val resExcesso = pagarFatura.executar(fatura.id, cc.id, 30000L, LocalDate.now())
        assertTrue(resExcesso.isFailure)

        // T10: Pagamento do restante de R$ 280,00 -> Fatura Paga
        val resFinal = pagarFatura.executar(fatura.id, cc.id, 28000L, LocalDate.now())
        assertTrue(resFinal.isSuccess)
        assertEquals(0L, calcularFatura.calcularRestanteFatura(fatura.id))
        assertEquals(StatusFatura.PAGA, faturaRepo.obterPorId(fatura.id)!!.status)

        // Saldo da conta reduziu os 480,00
        assertEquals(52000L, calcularSaldos.calcularSaldoAtual(cc.id))
    }

    @Test
    fun t13_parcelamentoComRestoNaUltimaParcela() {
        // RN-08: R$ 100,00 em 3 vezes -> 33,33, 33,33 e 33,34
        val parcelas = MoedaUtils.calcularParcelas(10000L, 3)
        assertEquals(3, parcelas.size)
        assertEquals(3333L, parcelas[0])
        assertEquals(3333L, parcelas[1])
        assertEquals(3334L, parcelas[2]) // resto de 1 centavo na última parcela
        assertEquals(10000L, parcelas.sum())
    }

    @Test
    fun t20_ajusteDeSaldoCriaLancamentoCorreto() = runBlocking {
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 10000L) // 100,00
        contaRepo.salvar(cc)

        // Usuário informa que o saldo real é R$ 120,00 (+20,00 maior)
        val res = ajustarSaldo.executar(cc.id, 12000L, "Conciliação")
        assertTrue(res.isSuccess)
        val lancAjuste = res.getOrThrow()!!

        assertEquals(TipoLancamento.RECEITA, lancAjuste.tipo)
        assertEquals(2000L, lancAjuste.valor)
        assertEquals(12000L, calcularSaldos.calcularSaldoAtual(cc.id))
    }

    @Test
    fun t21_orcamentoAlertaEExcedido() = runBlocking {
        val cat = Categoria(id = "cat_moradia", nome = "Moradia", tipo = TipoCategoria.DESPESA)
        catRepo.salvar(cat)

        val mes = YearMonth.of(2026, 11)
        orcRepo.salvar(Orcamento(mesReferencia = mes, categoriaId = cat.id, limite = 130000L)) // 1.300,00

        // Gasto de R$ 1.200,00 (92% de uso)
        lancRepo.salvar(
            Lancamento(tipo = TipoLancamento.DESPESA, valor = 120000L, data = LocalDate.of(2026, 11, 4), situacao = StatusLancamento.EFETIVADO, categoriaId = cat.id)
        )

        val res = gerenciarOrcamento.obterResumo(mes)
        val item = res.first { it.categoria.id == cat.id }

        assertTrue(item.alerta80) // 92% >= 80%
        assertFalse(item.ultrapassado) // ainda não passou de 100%
        assertEquals(92, item.percentualUso.toInt())
    }

    @Test
    fun t22_metaComValorMensalSugerido() = runBlocking {
        // Meta de R$ 6.000,00, R$ 2.500,00 aportados, prazo daqui a 8 meses
        val prazo = LocalDate.now().plusMonths(7) // total 8 meses contando o atual
        val meta = Meta(id = "m1", nome = "Reserva", valorAlvo = 600000L, prazo = prazo)
        metaRepo.salvar(meta)
        metaRepo.salvarAporte(AporteMeta(metaId = meta.id, valor = 250000L, data = LocalDate.now()))

        val res = gerenciarMetas.obterResumoMetas()
        val item = res.first { it.meta.id == meta.id }

        assertEquals(42, item.progressoPercentual.toInt()) // 41,67% arredondado
        assertNotNull(item.valorMensalSugerido)
        assertTrue(item.valorMensalSugerido!! > 0)
    }

    @Test
    fun t23_resumoMensalEPercentualPoupanca() = runBlocking {
        val mes = YearMonth.of(2026, 11)
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L)
        contaRepo.salvar(cc)

        // Salário de R$ 3.000,00
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.RECEITA, valor = 300000L, data = LocalDate.of(2026, 11, 5), situacao = StatusLancamento.EFETIVADO, contaId = cc.id))

        // Aluguel R$ 1.200,00 e Mercado R$ 450,50 -> Total Despesas R$ 1.650,50
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.DESPESA, valor = 120000L, data = LocalDate.of(2026, 11, 5), situacao = StatusLancamento.EFETIVADO, contaId = cc.id))
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.DESPESA, valor = 45050L, data = LocalDate.of(2026, 11, 6), situacao = StatusLancamento.EFETIVADO, contaId = cc.id))

        val resumo = calcularSaldos.calcularResumoGeral(mes)
        assertEquals(300000L, resumo.receitasMes)
        assertEquals(165050L, resumo.despesasMes)
        assertEquals(134950L, resumo.resultadoMes) // R$ 1.349,50
        assertEquals(45.0, resumo.taxaPoupanca!!, 0.5) // ~45,0%
    }

    @Test
    fun t16_recorrenciaGeraPrevistosSemDuplicar() = runBlocking {
        val rec = Recorrencia(
            id = "rec1",
            descricao = "Netflix",
            tipo = TipoLancamento.DESPESA,
            valor = 5590L,
            frequencia = Frequencia.MENSAL,
            dataInicio = LocalDate.of(2026, 11, 10),
            ativa = true
        )
        recRepo.salvar(rec)

        // Primeira execução
        val gerados1 = gerarPrevistos.executar(LocalDate.of(2026, 11, 1))
        assertTrue(gerados1 > 0)

        val totalPrevistos1 = lancRepo.obterPorRecorrencia(rec.id).size

        // Segunda execução imediata não deve duplicar nenhum lançamento (RN-10)
        val gerados2 = gerarPrevistos.executar(LocalDate.of(2026, 11, 1))
        assertEquals(0, gerados2)
        assertEquals(totalPrevistos1, lancRepo.obterPorRecorrencia(rec.id).size)
    }

    @Test
    fun t24_idempotenciaDeLancamentoComChave() = runBlocking {
        val chave = "CHAVE_UNICA_123"
        val cc = Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 10000L)
        contaRepo.salvar(cc)

        val res1 = registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 5000L,
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            contaId = cc.id,
            chaveIdempotencia = chave
        )
        assertTrue(res1.isSuccess)

        // Repetição com mesma chave devolve o mesmo lançamento sem duplicar
        val res2 = registrarLancamento.executar(
            tipo = TipoLancamento.DESPESA,
            valor = 5000L,
            data = LocalDate.now(),
            situacao = StatusLancamento.EFETIVADO,
            contaId = cc.id,
            chaveIdempotencia = chave
        )
        assertTrue(res2.isSuccess)
        assertEquals(res1.getOrThrow().id, res2.getOrThrow().id)
        assertEquals(1, lancRepo.obterTodos(incluirExcluidos = true).size)
    }

    private suspend fun criarFaturaComCompra(valor: Long = 10000L): Fatura {
        contaRepo.salvar(Conta(id = "cc", nome = "CC", tipo = TipoConta.CONTA_BANCARIA, saldoInicial = 100000L))
        cartaoRepo.salvar(Cartao(id = "c", nome = "Cartão", limite = 100000L, diaFechamento = 10, diaVencimento = 17))
        val compra = registrarLancamento.executar(TipoLancamento.DESPESA, valor, LocalDate.now(),
            StatusLancamento.EFETIVADO, cartaoId = "c").getOrThrow()
        return faturaRepo.obterPorId(compra.faturaId!!)!!
    }

    @Test
    fun pagamentoFuturoNaoGravaNada() = runBlocking {
        val fatura = criarFaturaComCompra()
        assertTrue(pagarFatura.executar(fatura.id, "cc", 5000L, LocalDate.now().plusDays(1)).isFailure)
        assertEquals(0L, calcularFatura.calcularTotalPagoFatura(fatura.id))
        assertEquals(100000L, calcularSaldos.calcularSaldoAtual("cc"))
    }

    @Test
    fun pagamentoPrevistoNaoQuitaFaturaNemLiberaLimite() = runBlocking {
        val fatura = criarFaturaComCompra()
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.PAGAMENTO_FATURA, valor = 10000L,
            data = LocalDate.now(), situacao = StatusLancamento.PREVISTO, contaId = "cc", cartaoId = "c", faturaId = fatura.id))
        assertEquals(10000L, calcularFatura.calcularRestanteFatura(fatura.id))
        assertEquals(10000L, calcularFatura.calcularResumoCartao("c")!!.limiteComprometido)
    }

    @Test
    fun desfazerEExcluirPagamentoRecalculamSituacaoDaFatura() = runBlocking {
        val fatura = criarFaturaComCompra()
        val pagamento = pagarFatura.executar(fatura.id, "cc", 10000L, LocalDate.now()).getOrThrow()
        efetivarLancamento.desfazerEfetivacao(pagamento.id).getOrThrow()
        assertNotEquals(StatusFatura.PAGA, faturaRepo.obterPorId(fatura.id)!!.status)
        assertEquals(10000L, calcularFatura.calcularRestanteFatura(fatura.id))
        efetivarLancamento.efetivar(pagamento.id).getOrThrow()
        lixeira.excluir(pagamento.id).getOrThrow()
        assertEquals(100000L, calcularSaldos.calcularSaldoAtual("cc"))
        assertNotEquals(StatusFatura.PAGA, faturaRepo.obterPorId(fatura.id)!!.status)
    }

    @Test
    fun excluirCompraPagaEReativarPagamentoExcedenteSaoBloqueados() = runBlocking {
        val fatura = criarFaturaComCompra()
        val compra = lancRepo.obterPorFatura(fatura.id).first()
        val pagamento = pagarFatura.executar(fatura.id, "cc", 10000L, LocalDate.now()).getOrThrow()
        assertTrue(lixeira.excluir(compra.id).isFailure)
        lixeira.excluir(pagamento.id).getOrThrow()
        pagarFatura.executar(fatura.id, "cc", 10000L, LocalDate.now()).getOrThrow()
        assertTrue(lixeira.restaurar(pagamento.id).isFailure)
        assertEquals(10000L, calcularFatura.calcularTotalPagoFatura(fatura.id))
    }

    @Test
    fun parcelamentoMenorQueQuantidadeNaoDeixaPlanoOrfao() = runBlocking {
        contaRepo.salvar(Conta(id = "cc", nome = "CC", tipo = TipoConta.CARTEIRA, saldoInicial = 0L))
        assertTrue(registrarParcelamento.executar(2L, 3, LocalDate.now(), contaId = "cc").isFailure)
        assertTrue(planoRepo.planos.isEmpty())
        assertTrue(lancRepo.lancamentos.isEmpty())
    }

    @Test
    fun parcelasNascemPrevistasEPreservamDiaOriginalNosMeses() = runBlocking {
        contaRepo.salvar(Conta(id = "cc", nome = "CC", tipo = TipoConta.CARTEIRA, saldoInicial = 100000L))
        val plano = registrarParcelamento.executar(10000L, 3, LocalDate.of(2024, 1, 31), contaId = "cc").getOrThrow()
        val parcelas = lancRepo.obterPorParcelamento(plano.id)
        assertEquals(listOf(3333L, 3333L, 3334L), parcelas.map { it.valor })
        assertEquals(listOf(LocalDate.of(2024,1,31), LocalDate.of(2024,2,29), LocalDate.of(2024,3,31)), parcelas.map { it.data })
        assertTrue(parcelas.all { it.situacao == StatusLancamento.PREVISTO })
        assertEquals(100000L, calcularSaldos.calcularSaldoAtual("cc"))
    }

    @Test
    fun lancamentoExigeOrigemUnicaEContaAtiva() = runBlocking {
        assertTrue(registrarLancamento.executar(TipoLancamento.DESPESA, 100L, LocalDate.now(), StatusLancamento.PREVISTO).isFailure)
        contaRepo.salvar(Conta(id="cc", nome="Arquivada", tipo=TipoConta.CARTEIRA, saldoInicial=0L, arquivada=true))
        assertTrue(registrarLancamento.executar(TipoLancamento.DESPESA, 100L, LocalDate.now(), StatusLancamento.PREVISTO, contaId="cc").isFailure)
        assertTrue(registrarLancamento.executar(TipoLancamento.DESPESA, 100L, LocalDate.now(), StatusLancamento.PREVISTO, contaId="cc", cartaoId="c").isFailure)
        assertTrue(lancRepo.lancamentos.isEmpty())
    }

    @Test
    fun categoriaDeReceitaNaoPodeClassificarDespesa() = runBlocking {
        contaRepo.salvar(Conta(id="cc", nome="CC", tipo=TipoConta.CARTEIRA, saldoInicial=0L))
        catRepo.salvar(Categoria(id="cat", nome="Salário", tipo=TipoCategoria.RECEITA))
        assertTrue(registrarLancamento.executar(TipoLancamento.DESPESA,100L,LocalDate.now(),StatusLancamento.PREVISTO,contaId="cc",categoriaId="cat").isFailure)
    }

    @Test
    fun registroComumNaoCriaTransferenciaIncompleta() = runBlocking {
        assertTrue(registrarLancamento.executar(TipoLancamento.TRANSFERENCIA,100L,LocalDate.now(),StatusLancamento.PREVISTO,contaId="cc").isFailure)
        assertTrue(lancRepo.lancamentos.isEmpty())
    }

    @Test
    fun efetivarExcluidoBloqueiaERepeticaoNaoDuplicaAuditoria() = runBlocking {
        val lanc = Lancamento(tipo=TipoLancamento.RECEITA,valor=100L,data=LocalDate.now(),situacao=StatusLancamento.PREVISTO,contaId="cc")
        lancRepo.salvar(lanc)
        efetivarLancamento.efetivar(lanc.id).getOrThrow()
        efetivarLancamento.efetivar(lanc.id).getOrThrow()
        assertEquals(1, auditRepo.eventos.size)
        lixeira.excluir(lanc.id).getOrThrow()
        assertTrue(efetivarLancamento.efetivar(lanc.id).isFailure)
    }

    @Test
    fun recorrenciaDia31AjustaFevereiroESuportaLixeiraSemRecriar() = runBlocking {
        val rec=Recorrencia(descricao="Mensal",tipo=TipoLancamento.DESPESA,valor=100L,frequencia=Frequencia.MENSAL,
            contaId="cc",dataInicio=LocalDate.of(2024,1,31),dataFim=LocalDate.of(2024,3,31))
        recRepo.salvar(rec)
        assertEquals(3,gerarPrevistos.executar(LocalDate.of(2024,1,1)))
        val itens=lancRepo.obterPorRecorrencia(rec.id)
        assertEquals(listOf(31,29,31),itens.map { it.data.dayOfMonth })
        lancRepo.marcarExcluido(itens[0].id,true)
        assertEquals(0,gerarPrevistos.executar(LocalDate.of(2024,1,1)))
    }

    @Test
    fun recorrenciaNoCartaoVinculaFaturaEConsomeLimite() = runBlocking {
        cartaoRepo.salvar(Cartao(id="c",nome="C",limite=100000L,diaFechamento=10,diaVencimento=17))
        val rec=Recorrencia(descricao="Assinatura",tipo=TipoLancamento.DESPESA,valor=5000L,frequencia=Frequencia.MENSAL,
            cartaoId="c",dataInicio=LocalDate.of(2026,11,11),dataFim=LocalDate.of(2026,11,11))
        recRepo.salvar(rec)
        assertEquals(1,gerarPrevistos.executar(LocalDate.of(2026,11,1)))
        val l=lancRepo.obterPorRecorrencia(rec.id).single()
        assertEquals(YearMonth.of(2026,12), faturaRepo.obterPorId(l.faturaId!!)!!.mesReferencia)
        assertEquals(5000L,calcularFatura.calcularResumoCartao("c")!!.limiteComprometido)
    }

    @Test
    fun copiarOrcamentoPreservaLimiteJaDefinido() = runBlocking {
        val mes=YearMonth.of(2026,11)
        orcRepo.salvar(Orcamento(mesReferencia=mes.minusMonths(1),categoriaId="cat",limite=100L))
        val atual=Orcamento(mesReferencia=mes,categoriaId="cat",limite=500L)
        orcRepo.salvar(atual)
        assertEquals(0,gerenciarOrcamento.copiarMesAnterior(mes))
        assertEquals(atual,orcRepo.obterPorMesECategoria(mes,"cat"))
    }

    @Test
    fun aporteNegativoOuMetaInexistenteSaoRejeitados() = runBlocking {
        assertTrue(runCatching { gerenciarMetas.registrarAporte("inexistente",100L) }.isFailure)
        val meta=gerenciarMetas.salvarMeta("Reserva",10000L,null)
        assertTrue(runCatching { gerenciarMetas.registrarAporte(meta.id,-100L) }.isFailure)
        assertTrue(metaRepo.aportes.isEmpty())
    }

    @Test
    fun fluxoFuturoIncluiSomentePrevistosECsvEscapaAspas() = runBlocking {
        val mes=YearMonth.of(2026,11)
        val l=Lancamento(tipo=TipoLancamento.DESPESA,valor=10000L,data=mes.plusMonths(1).atDay(5),situacao=StatusLancamento.PREVISTO,
            contaId="cc",descricao="Compra; \"especial\"\nsegunda linha")
        lancRepo.salvar(l)
        lancRepo.salvar(l.copy(id="outro",valor=999L,situacao=StatusLancamento.EFETIVADO))
        val rel=RelatoriosUseCase(lancRepo,catRepo)
        assertEquals(10000L,rel.obterRelatorioCompleto(mes).fluxoTresMeses.first().despesasPrevistas)
        val csv=rel.exportarCsv(l.data,l.data)
        assertTrue(csv.contains("\"Compra; \"\"especial\"\"\nsegunda linha\""))
        assertTrue(runCatching { rel.exportarCsv(l.data.plusDays(1),l.data) }.isFailure)
    }

    @Test
    fun moedaNaoTruncaOverflowEAceitaEspacoDeFormatacao() {
        assertEquals(Long.MAX_VALUE, MoedaUtils.converterTextoParaCentavos("92233720368547758,07"))
        assertEquals(123456L, MoedaUtils.converterTextoParaCentavos("R$\u00a01.234,56"))
        assertTrue(runCatching { MoedaUtils.converterTextoParaCentavos("92233720368547758,08") }.isFailure)
        assertTrue(runCatching { MoedaUtils.calcularParcelas(2L,3) }.isFailure)
    }

    @Test
    fun dataInvalidaNaoViraUltimoDiaDoMesSilenciosamente() {
        assertTrue(runCatching { DataUtils.parseData("31/02/2026") }.isFailure)
        assertEquals(LocalDate.of(2024,2,29),DataUtils.parseData("29/02/2024"))
        assertTrue(runCatching { DataUtils.calcularCicloFatura(LocalDate.now(),0,17) }.isFailure)
    }

    @Test
    fun chavesDeTransferenciaPagamentoEParcelamentoEvitamRepeticao() = runBlocking {
        val fatura=criarFaturaComCompra()
        contaRepo.salvar(Conta(id="destino",nome="Destino",tipo=TipoConta.POUPANCA,saldoInicial=0L))
        val transferencia=transferir.executar("cc","destino",100L,LocalDate.now(),chaveIdempotencia="transferencia").getOrThrow()
        assertEquals(transferencia.id,transferir.executar("cc","destino",100L,LocalDate.now(),chaveIdempotencia="transferencia").getOrThrow().id)
        val pagamento=pagarFatura.executar(fatura.id,"cc",10000L,LocalDate.now(),chaveIdempotencia="pagamento").getOrThrow()
        assertEquals(pagamento.id,pagarFatura.executar(fatura.id,"cc",10000L,LocalDate.now(),chaveIdempotencia="pagamento").getOrThrow().id)
        val plano=registrarParcelamento.executar(10000L,3,LocalDate.now(),contaId="cc",chaveIdempotencia="parcelamento").getOrThrow()
        assertEquals(plano.id,registrarParcelamento.executar(10000L,3,LocalDate.now(),contaId="cc",chaveIdempotencia="parcelamento").getOrThrow().id)
        assertEquals(3,lancRepo.obterPorParcelamento(plano.id).size)
    }

    @Test
    fun comparacaoIncluiCategoriaQueZerouNoMesAtual() = runBlocking {
        val mes=YearMonth.of(2026,11)
        catRepo.salvar(Categoria(id="cat",nome="Compras",tipo=TipoCategoria.DESPESA))
        lancRepo.salvar(Lancamento(tipo=TipoLancamento.DESPESA,valor=5000L,data=mes.minusMonths(1).atDay(5),situacao=StatusLancamento.EFETIVADO,contaId="cc",categoriaId="cat"))
        val item=RelatoriosUseCase(lancRepo,catRepo).obterRelatorioCompleto(mes).gastosPorCategoria.single()
        assertEquals(0L,item.valorMesAtual)
        assertEquals(5000L,item.valorMesAnterior)
        assertEquals(-5000L,item.diferenca)
    }

    @Test fun tarifaAjusteECompetenciaNaoDuplicamSaidaDeCaixa() = runBlocking {
        val hoje = LocalDate.now()
        val mes = YearMonth.from(hoje)
        val origem = Conta(id = "origem", nome = "Origem", tipo = TipoConta.CARTEIRA, saldoInicial = 10000L)
        val destino = origem.copy(id = "destino", nome = "Destino", saldoInicial = 0L)
        contaRepo.salvar(origem)
        contaRepo.salvar(destino)
        val transferirComTaxa = TransferirUseCase(lancRepo, auditRepo, TransacaoTeste, contaRepo)
        transferirComTaxa.executar(origem.id, destino.id, 10000L, hoje, taxa = 200L).getOrThrow()
        assertEquals(-200L, calcularSaldos.calcularSaldoAtual(origem.id))
        assertEquals(10000L, calcularSaldos.calcularSaldoAtual(destino.id))
        val semReceita = calcularSaldos.calcularResumoGeral(mes)
        assertEquals(200L, semReceita.despesasMes)
        assertNull(semReceita.taxaPoupanca)

        ajustarSaldo.executar(origem.id, 0L, "Conciliação").getOrThrow()
        assertEquals(0L, calcularSaldos.calcularSaldoAtual(origem.id))
        assertEquals(0L, calcularSaldos.calcularResumoGeral(mes).receitasMes)
        assertTrue(auditRepo.obterTodos().any { it.operacao == "AJUSTE_SALDO" && it.depois!!.contains("Conciliação") })
    }

    @Test fun faturaComEncargosAfetaCaixaNoPagamentoSemDuplicarCompra() = runBlocking {
        val hoje = LocalDate.now()
        val mes = YearMonth.from(hoje)
        val origem = Conta(id = "origem", nome = "Origem", tipo = TipoConta.CARTEIRA, saldoInicial = 10000L)
        contaRepo.salvar(origem)
        val cartao = Cartao(id = "cartao", nome = "Cartão", limite = 100000, diaFechamento = 10, diaVencimento = 17)
        cartaoRepo.salvar(cartao)
        registrarLancamento.executar(TipoLancamento.RECEITA, 10000L, hoje, StatusLancamento.EFETIVADO,
            contaId = origem.id).getOrThrow()
        val compra = registrarLancamento.executar(TipoLancamento.DESPESA, 6000L, mes.minusMonths(1).atDay(5),
            StatusLancamento.EFETIVADO, cartaoId = cartao.id).getOrThrow()
        pagarFatura.executar(compra.faturaId!!, origem.id, 6000L, hoje, encargos = 250L).getOrThrow()
        val relatorio = RelatoriosUseCase(lancRepo, catRepo)
        val anterior = relatorio.obterRelatorioCompleto(mes.minusMonths(1))
        val atual = relatorio.obterRelatorioCompleto(mes)
        assertEquals(6000L, anterior.despesas)
        assertEquals(0L, anterior.saidasCaixa)
        assertEquals(250L, atual.despesas)
        assertEquals(6250L, atual.saidasCaixa)
        assertEquals(37.5, atual.taxaPoupanca!!, 0.001)
        assertEquals(13750L, calcularSaldos.calcularSaldoAtual(origem.id))
        assertEquals(0L, calcularFatura.calcularResumoCartao(cartao.id)!!.limiteComprometido)
    }

    @Test fun importarCsvValidaMapeamentoPreservaDadosEIgnoraDuplicados() = runBlocking {
        val conta = Conta(id = "conta", nome = "Conta", tipo = TipoConta.CARTEIRA, saldoInicial = 0L)
        contaRepo.salvar(conta)
        val importar = ImportarCsvUseCase(contaRepo, catRepo, lancRepo, registrarLancamento, TransacaoTeste)
        val mapa = MapeamentoCsv(data = 2, valor = 0, descricao = 1)
        val valido = importar.ler("Quantia;Detalhes;Dia\n-15,00;\"Mercado; sábado\";2024-02-29\n-15,00;\"Mercado; sábado\";2024-02-29")
        val previa = importar.previa(valido, mapa, conta.id)
        assertTrue(previa.erros.isEmpty())
        assertEquals(listOf(false, true), previa.linhas.map { it.duplicada })
        assertEquals(1, importar.importar(valido, mapa, conta.id, previa, emptySet(), "sessao-a"))
        val reenvio = importar.previa(valido, mapa, conta.id)
        assertEquals(0, importar.importar(valido, mapa, conta.id, reenvio, emptySet(), "sessao-b"))
        assertEquals(1, importar.importar(valido, mapa, conta.id, reenvio, setOf(3), "sessao-c"))
        assertEquals(0, importar.importar(valido, mapa, conta.id, reenvio, setOf(3), "sessao-c"))
        val invalido = importar.ler("Quantia;Detalhes;Dia\n25,00;Crédito;2024-02-29\n5,00;Inválido;31/02/2024")
        assertEquals(1, importar.previa(invalido, mapa, conta.id).erros.size)
        assertTrue(runCatching { importar.importar(invalido, mapa, conta.id, importar.previa(invalido, mapa, conta.id), emptySet(), "sessao-d") }.isFailure)
        assertEquals(listOf("Mercado; sábado", "Mercado; sábado"), lancRepo.obterTodos(false).map { it.descricao })
        assertEquals(-3000L, calcularSaldos.calcularSaldoAtual(conta.id))
    }

    @Test fun projecaoCaixaRespeitaHorizontesSemMoverSaldo() = runBlocking {
        val hoje = LocalDate.now()
        val conta = Conta(id = "conta", nome = "Conta", tipo = TipoConta.CARTEIRA, saldoInicial = 10000L)
        contaRepo.salvar(conta)
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.DESPESA, valor = 1500L, data = hoje.plusDays(30),
            situacao = StatusLancamento.PREVISTO, contaId = conta.id))
        lancRepo.salvar(Lancamento(tipo = TipoLancamento.RECEITA, valor = 2000L, data = hoje.plusDays(90),
            situacao = StatusLancamento.PREVISTO, contaId = conta.id))
        val vencimento = hoje.plusDays(60)
        val fatura = Fatura(cartaoId = "cartao", mesReferencia = YearMonth.from(vencimento),
            dataFechamento = vencimento.minusDays(7), dataVencimento = vencimento)
        val projecoes = RelatoriosUseCase(lancRepo, catRepo, contaRepo, calcularSaldos)
            .obterRelatorioCompleto(YearMonth.from(hoje), listOf(ResumoFatura(fatura, 4000L, 1000L, 3000L))).projecoes
        assertEquals(listOf(30, 60, 90), projecoes.map { it.dias })
        assertEquals(listOf(1500L, 4500L, 4500L), projecoes.map { it.saidas })
        assertEquals(listOf(0L, 0L, 2000L), projecoes.map { it.entradas })
        assertEquals(listOf(10000L, 10000L, 10000L), projecoes.map { it.saldoAtual })
        assertEquals(10000L, calcularSaldos.calcularSaldoAtual(conta.id))
    }

    @Test fun editarMetaPreservaAporteERecalculaSugestao() = runBlocking {
        val prazo = LocalDate.now().plusMonths(6)
        val meta = gerenciarMetas.salvarMeta("Reserva", 200000L, prazo)
        gerenciarMetas.registrarAporte(meta.id, 50000L)
        gerenciarMetas.editarMeta(meta.id, "Reserva", 300000L, prazo)
        val item = gerenciarMetas.obterResumoMetas().single()
        assertEquals(50000L, item.valorAportado)
        assertEquals(35715L, item.valorMensalSugerido)
        assertTrue(lancRepo.obterTodos(false).isEmpty())
    }

    @Test fun relatorioAnualETrimestralRespeitamContaECategoria() = runBlocking {
        val dez = YearMonth.of(2025, 12)
        val jan = dez.plusMonths(1)
        val mar = jan.plusMonths(2)
        val cat = Categoria(id = "cat", nome = "Mercado", tipo = TipoCategoria.DESPESA)
        catRepo.salvar(cat)
        fun despesa(mes: YearMonth, conta: String, valor: Long, categoria: String? = cat.id) =
            Lancamento(tipo = TipoLancamento.DESPESA, valor = valor, data = mes.atDay(1),
                situacao = StatusLancamento.EFETIVADO, contaId = conta, categoriaId = categoria)
        lancRepo.salvar(despesa(dez, "alvo", 500L))
        lancRepo.salvar(despesa(jan, "alvo", 1500L))
        lancRepo.salvar(despesa(jan, "outra", 2500L))
        lancRepo.salvar(despesa(mar, "alvo", 3000L, null))
        val relatorio = RelatoriosUseCase(lancRepo, catRepo)
        val ano = relatorio.relatorioPeriodo(mar, PeriodoRelatorio.ANUAL, "alvo", cat.id)
        assertEquals(12, ano.meses.size)
        assertEquals(1500L, ano.despesas)
        assertEquals(listOf("Mercado" to 1500L), ano.categorias)
        val tri = relatorio.relatorioPeriodo(mar, PeriodoRelatorio.TRIMESTRAL, "alvo")
        assertEquals(jan, tri.meses.first().mes)
        assertEquals(4500L, tri.saidasCaixa)
    }
}

