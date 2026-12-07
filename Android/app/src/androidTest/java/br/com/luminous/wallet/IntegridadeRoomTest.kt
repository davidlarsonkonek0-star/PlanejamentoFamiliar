package br.com.luminous.wallet

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.com.luminous.wallet.comum.SegurancaUtils
import br.com.luminous.wallet.dados.backup.*
import br.com.luminous.wallet.dados.banco.LuminousWalletDatabase
import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dados.mapeador.*
import br.com.luminous.wallet.dados.repositorio.*
import br.com.luminous.wallet.dominio.casodeuso.*
import br.com.luminous.wallet.dominio.modelo.*
import kotlinx.coroutines.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class IntegridadeRoomTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: LuminousWalletDatabase
    private val hoje = LocalDate.of(2020, 1, 5)
    private val conta = Conta(id = "cc", nome = "Conta", tipo = TipoConta.CARTEIRA, saldoInicial = 100000L)
    private val cartao = Cartao(id = "c", nome = "Cartão", limite = 100000L, diaFechamento = 10, diaVencimento = 17)

    @Before fun preparar() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, LuminousWalletDatabase::class.java).build()
        db.contaDao().salvar(conta.paraEntidade())
        db.cartaoDao().salvar(cartao.paraEntidade())
    }

    @After fun fechar() { db.close() }

    private fun registrar() = RegistrarLancamentoUseCase(
        LancamentoRepositorioImpl(db.lancamentoDao()), CartaoRepositorioImpl(db.cartaoDao()),
        FaturaRepositorioImpl(db.faturaDao()), CategoriaRepositorioImpl(db.categoriaDao()),
        AuditoriaRepositorioImpl(db.auditoriaDao()), RoomTransacao(db), ContaRepositorioImpl(db.contaDao())
    )

    @Test fun falhaNaAuditoriaDesfazLancamentoEFatura() = runBlocking {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER falhar_auditoria BEFORE INSERT ON auditoria BEGIN SELECT RAISE(ABORT, 'falha simulada'); END")
        val resultado = runCatching { registrar().executar(TipoLancamento.DESPESA, 1000L, hoje, StatusLancamento.EFETIVADO, cartaoId = "c") }
        assertTrue(resultado.isFailure)
        assertTrue(db.lancamentoDao().obterTodos(true).isEmpty())
        assertTrue(db.faturaDao().obterTodas().isEmpty())
    }

    @Test fun falhaNaAuditoriaDaEdicaoPreservaValorOrigemEFaturas() = runBlocking {
        val original = registrar().executar(TipoLancamento.DESPESA,10000L,hoje,StatusLancamento.EFETIVADO,contaId="cc").getOrThrow()
        val editar = EditarLancamentoUseCase(LancamentoRepositorioImpl(db.lancamentoDao()), ContaRepositorioImpl(db.contaDao()),
            CategoriaRepositorioImpl(db.categoriaDao()), CartaoRepositorioImpl(db.cartaoDao()), FaturaRepositorioImpl(db.faturaDao()),
            AuditoriaRepositorioImpl(db.auditoriaDao()), RoomTransacao(db))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER falhar_edicao BEFORE INSERT ON auditoria WHEN NEW.operacao = 'EDICAO' BEGIN SELECT RAISE(ABORT, 'falha simulada'); END")
        assertTrue(runCatching { editar.executar(original.id,5000L,hoje,original.situacao,null,"c",null,"Corrigido") }.isFailure)
        assertEquals(original,db.lancamentoDao().obterPorId(original.id)!!.paraDominio())
        assertTrue(db.faturaDao().obterTodas().isEmpty())
        assertEquals(1,db.auditoriaDao().obterTodos().size)
    }

    @Test fun arquivarContaPreservaLancamentosESaldoHistorico() = runBlocking {
        db.contaDao().salvar(conta.copy(id="poup",nome="Poupança",saldoInicial=0L).paraEntidade())
        registrar().executar(TipoLancamento.DESPESA,1000L,hoje,StatusLancamento.EFETIVADO,contaId="cc").getOrThrow()
        val cadastros = GerenciarCadastrosUseCase(ContaRepositorioImpl(db.contaDao()),CategoriaRepositorioImpl(db.categoriaDao()),
            CartaoRepositorioImpl(db.cartaoDao()),AuditoriaRepositorioImpl(db.auditoriaDao()),RoomTransacao(db))
        cadastros.arquivarConta("cc",true).getOrThrow()
        assertEquals(listOf("poup"),db.contaDao().obterTodas(false).map { it.id })
        assertEquals(1,db.lancamentoDao().obterTodos(false).size)
        val resumo=CalcularSaldosUseCase(ContaRepositorioImpl(db.contaDao()),LancamentoRepositorioImpl(db.lancamentoDao())).calcularResumoGeral()
        assertEquals(99000L,resumo.saldoTotalContas)
        assertTrue(resumo.contas.first { it.conta.id=="cc" }.conta.arquivada)
    }

    @Test fun registroConcorrenteComMesmaChaveRetornaMesmoLancamento() = runBlocking {
        val resultados = (1..2).map {
            async(Dispatchers.Default) { registrar().executar(TipoLancamento.DESPESA, 1000L, hoje,
                StatusLancamento.EFETIVADO, contaId = "cc", chaveIdempotencia = "mesma-acao").getOrThrow() }
        }.awaitAll()
        assertEquals(resultados[0].id, resultados[1].id)
        assertEquals(1, db.lancamentoDao().obterTodos(true).size)
        assertEquals(1, db.auditoriaDao().obterTodos().size)
    }

    @Test fun falhaNaSegundaParcelaDesfazPlanoFaturasELancamentos() = runBlocking {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER falhar_parcela BEFORE INSERT ON lancamentos WHEN NEW.numero_parcela = 2 BEGIN SELECT RAISE(ABORT, 'falha simulada'); END")
        val parcelas = RegistrarParcelamentoUseCase(PlanoParcelasRepositorioImpl(db.planoParcelasDao()), LancamentoRepositorioImpl(db.lancamentoDao()),
            CartaoRepositorioImpl(db.cartaoDao()), FaturaRepositorioImpl(db.faturaDao()), AuditoriaRepositorioImpl(db.auditoriaDao()), RoomTransacao(db),
            ContaRepositorioImpl(db.contaDao()), CategoriaRepositorioImpl(db.categoriaDao()))
        assertTrue(runCatching { parcelas.executar(10000L, 3, hoje, cartaoId = "c") }.isFailure)
        assertTrue(db.planoParcelasDao().obterTodos().isEmpty())
        assertTrue(db.faturaDao().obterTodas().isEmpty())
        assertTrue(db.lancamentoDao().obterTodos(true).isEmpty())
        assertTrue(db.auditoriaDao().obterTodos().isEmpty())
    }

    @Test fun chaveUnicaNaoSubstituiLancamentoExistente() = runBlocking {
        val original = Lancamento(tipo=TipoLancamento.RECEITA, valor=100L, data=hoje, situacao=StatusLancamento.EFETIVADO, contaId="cc", chaveIdempotencia="acao")
        db.lancamentoDao().salvar(original.paraEntidade())
        assertTrue(runCatching { db.lancamentoDao().salvar(original.copy(id="duplicado", valor=999L).paraEntidade()) }.isFailure)
        assertEquals(listOf(original.paraEntidade()),db.lancamentoDao().obterTodos(true))
    }

    @Test fun recorrenciaEParcelaTemUnicidadeMesmoNaLixeira() = runBlocking {
        val l = Lancamento(tipo=TipoLancamento.DESPESA,valor=100L,data=hoje,situacao=StatusLancamento.PREVISTO,contaId="cc",recorrenciaId="rec",excluido=true)
        db.lancamentoDao().salvar(l.paraEntidade())
        assertTrue(runCatching { db.lancamentoDao().salvar(l.copy(id="duplicado").paraEntidade()) }.isFailure)
        val parcela = l.copy(id="parcela",recorrenciaId=null,planoParcelasId="plano",numeroParcela=1,totalParcelas=2)
        db.lancamentoDao().salvar(parcela.paraEntidade())
        assertTrue(runCatching { db.lancamentoDao().salvar(parcela.copy(id="parcela2").paraEntidade()) }.isFailure)
    }

    @Test fun pagamentosConcorrentesNaoUltrapassamFatura() = runBlocking {
        val compra = registrar().executar(TipoLancamento.DESPESA,10000L,hoje,StatusLancamento.EFETIVADO,cartaoId="c").getOrThrow()
        val faturas = FaturaRepositorioImpl(db.faturaDao())
        val lancamentos = LancamentoRepositorioImpl(db.lancamentoDao())
        val calculo = CalcularFaturasECartaoUseCase(CartaoRepositorioImpl(db.cartaoDao()),faturas,lancamentos)
        val pagar = PagarFaturaUseCase(faturas,lancamentos,calculo,AuditoriaRepositorioImpl(db.auditoriaDao()),RoomTransacao(db),ContaRepositorioImpl(db.contaDao()))
        val resultados = (1..2).map { async(Dispatchers.Default) { pagar.executar(compra.faturaId!!,"cc",7000L,hoje) } }.awaitAll()
        assertEquals(1,resultados.count { it.isSuccess })
        assertEquals(7000L,calculo.calcularTotalPagoFatura(compra.faturaId!!))
    }

    @Test fun consultasAgregadasRespeitamStatusCartaoEExclusao() = runBlocking {
        val base=Lancamento(tipo=TipoLancamento.RECEITA,valor=5000L,data=hoje,situacao=StatusLancamento.EFETIVADO,contaId="cc")
        db.lancamentoDao().salvarVarios(listOf(base,base.copy(id="despesa",tipo=TipoLancamento.DESPESA,valor=1000L),
            base.copy(id="cartao",tipo=TipoLancamento.DESPESA,cartaoId="c",valor=9999L),
            base.copy(id="previsto",tipo=TipoLancamento.DESPESA,situacao=StatusLancamento.PREVISTO,valor=2000L),
            base.copy(id="excluido",excluido=true,valor=99999L)).map { it.paraEntidade() })
        val calculo=CalcularSaldosUseCase(ContaRepositorioImpl(db.contaDao()),LancamentoRepositorioImpl(db.lancamentoDao()))
        assertEquals(104000L,calculo.calcularSaldoAtual("cc"))
        assertEquals(102000L,calculo.calcularSaldoPrevisto("cc",hoje))
    }

    @Test fun backupCompletoSubstituiSemMesclarEPreservaDozeTabelas() = runBlocking {
        val cat=Categoria(id="cat",nome="Compras",tipo=TipoCategoria.DESPESA)
        db.categoriaDao().salvar(cat.paraEntidade())
        val parcelas=RegistrarParcelamentoUseCase(PlanoParcelasRepositorioImpl(db.planoParcelasDao()),LancamentoRepositorioImpl(db.lancamentoDao()),
            CartaoRepositorioImpl(db.cartaoDao()),FaturaRepositorioImpl(db.faturaDao()),AuditoriaRepositorioImpl(db.auditoriaDao()),RoomTransacao(db),
            ContaRepositorioImpl(db.contaDao()),CategoriaRepositorioImpl(db.categoriaDao()))
        parcelas.executar(10000L,3,hoje,cartaoId="c",categoriaId="cat").getOrThrow()
        db.recorrenciaDao().salvar(Recorrencia(id="rec",descricao="Mensal",tipo=TipoLancamento.DESPESA,valor=100L,frequencia=Frequencia.MENSAL,contaId="cc",dataInicio=hoje).paraEntidade())
        db.orcamentoDao().salvar(Orcamento(mesReferencia=YearMonth.from(hoje),categoriaId="cat",limite=10000L).paraEntidade())
        db.metaDao().salvar(Meta(id="meta",nome="Reserva",valorAlvo=100000L).paraEntidade())
        db.aporteMetaDao().salvar(AporteMeta(metaId="meta",valor=1000L,data=hoje).paraEntidade())
        db.backupMetadadosDao().registrar(BackupMetadadosEntity("backup",2,Instant.parse("2020-01-01T00:00:00Z"),"hash",false,PROPRIETARIO_PADRAO))
        val manager=BackupManager(db)
        val backup=manager.exportarParaLwb()
        db.contaDao().salvar(conta.copy(id="extra",nome="Extra").paraEntidade())
        assertTrue(manager.restaurarDeLwb(backup).getOrThrow())
        assertEquals(BackupCodec.decodificar(backup),BackupCodec.decodificar(manager.exportarParaLwb()))
        assertNull(db.contaDao().obterPorId("extra"))
    }

    @Test fun falhaDuranteRestauracaoMantemBaseAnterior() = runBlocking {
        val manager=BackupManager(db)
        val antes=manager.exportarParaLwb()
        val dados=BackupCodec.decodificar(antes)
        val novo=BackupCodec.codificar(dados.copy(contas=listOf(conta.copy(nome="Falha").paraEntidade())))
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER falhar_conta BEFORE INSERT ON contas WHEN NEW.nome = 'Falha' BEGIN SELECT RAISE(ABORT, 'falha simulada'); END")
        assertTrue(manager.restaurarDeLwb(novo).isFailure)
        assertEquals(BackupCodec.decodificar(antes),BackupCodec.decodificar(manager.exportarParaLwb()))
        assertTrue(manager.restaurarDeLwb("arquivo corrompido").isFailure)
        assertEquals(BackupCodec.decodificar(antes),BackupCodec.decodificar(manager.exportarParaLwb()))
    }

    @Test fun migracaoUmAteVersaoAtualPreservaRegistros() = runBlocking {
        val nome = "migracao-${UUID.randomUUID()}.db"
        criarBancoLegado(context, nome, 1) { legado ->
            legado.execSQL("INSERT INTO contas (id,nome,tipo,saldo_inicial,arquivada,proprietario_id) VALUES ('legado','Conta antiga','CARTEIRA',12345,0,'local_usuario')")
            legado.execSQL("INSERT INTO lancamentos (id,tipo,valor,data,situacao,conta_id,excluido,proprietario_id,chave_idempotencia) VALUES ('l-legado','RECEITA',100,'2020-01-05','EFETIVADO','legado',0,'local_usuario','legado-acao')")
        }
        val migrado = abrirBancoMigrado(context, nome)
        try {
            assertEquals(12345L,migrado.contaDao().obterPorId("legado")!!.saldoInicial)
            assertEquals("legado-acao",migrado.lancamentoDao().obterPorId("l-legado")!!.chaveIdempotencia)
            val l=migrado.lancamentoDao().obterPorId("l-legado")!!
            assertTrue(runCatching { migrado.lancamentoDao().salvar(l.copy(id="duplicado")) }.isFailure)
        } finally { migrado.close(); context.deleteDatabase(nome) }
    }

    @Test fun backupProtegidoPorPerfilRecusaSenhaErradaECruzamentoDeDonos() = runBlocking {
        val perfil = "mae_cogestora"
        val outra = conta.copy(id = "mae", nome = "Privada", proprietarioId = perfil)
        db.contaDao().salvar(outra.paraEntidade())
        val principal = BackupManager(db, conta.proprietarioId)
        val senha = "Recuperação teste 14"
        val protegido = principal.exportarParaLwb(senha)
        assertTrue(protegido.startsWith("LWB2\n"))
        assertFalse(protegido.contains(outra.nome))
        assertEquals(listOf(conta.id), principal.ler(protegido, senha).contas.map { it.id })
        assertTrue(principal.restaurarDeLwb(protegido, "senha incorreta").isFailure)
        assertTrue(BackupManager(db, perfil).restaurarDeLwb(protegido, senha).isFailure)
        assertTrue(principal.restaurarDeLwb(protegido, senha).getOrThrow())
        assertEquals(outra.paraEntidade(), db.contaDao().obterPorId(outra.id))
    }

    @Test fun recuperaPerfilAdicionalEmOutraInstalacaoSemMisturarDados() = runBlocking {
        val proprietario = UUID.randomUUID().toString()
        val original = conta.copy(id = UUID.randomUUID().toString(), proprietarioId = proprietario)
        db.contaDao().salvar(original.paraEntidade())
        val gerente = BackupManager(db, proprietario)
        val senha = "Frase de recuperação fictícia"
        val backup = gerente.exportarParaLwb(senha)
        val novaInstalacao = Room.inMemoryDatabaseBuilder(context, LuminousWalletDatabase::class.java).build()
        try {
            novaInstalacao.contaDao().salvar(conta.paraEntidade())
            val perfilAtual = BackupManager(novaInstalacao, conta.proprietarioId)
            assertTrue(runCatching { perfilAtual.prepararRestauracao(backup, "incorreta") }.isFailure)
            assertTrue(runCatching { perfilAtual.prepararRestauracao(gerente.exportarParaLwb(), null) }.isFailure)
            val versaoAntiga = gerente.exportarParaLwb().replace("\"versaoEsquema\":3", "\"versaoEsquema\":2")
            val antigoProtegido = BackupCriptografado.cifrar(versaoAntiga, senha)
            assertEquals(proprietario, perfilAtual.prepararRestauracao(antigoProtegido, senha).proprietarioId)
            val restauracao = perfilAtual.prepararRestauracao(backup, senha)
            assertEquals(proprietario, restauracao.proprietarioId)
            val destino = BackupManager(novaInstalacao, proprietario)
            destino.recuperarPerfil(context, restauracao.dados, "Perfil recuperado", "4829")
            assertTrue(SegurancaUtils.verificarCredencial(context, proprietario, "4829"))
            assertFalse(SegurancaUtils.podeRecuperarPerfil(context, proprietario))
            assertTrue(runCatching { destino.recuperarPerfil(context, restauracao.dados, "Troca indevida", "7979") }.isFailure)
            assertEquals(listOf(conta.paraEntidade()), novaInstalacao.contaDao().obterTodas(true, conta.proprietarioId))
            assertEquals(listOf(original.paraEntidade()), novaInstalacao.contaDao().obterTodas(true, proprietario))
        } finally {
            novaInstalacao.close()
        }
    }

    @Test fun transferenciaComTaxaDebitaUmaVezEmRoom() = runBlocking {
        val hoje = LocalDate.now()
        val origem = conta.copy(saldoInicial = 10000L)
        val destino = conta.copy(id = "destino-teste", nome = "Destino teste", saldoInicial = 0L)
        val contas = ContaRepositorioImpl(db.contaDao())
        val lancamentos = LancamentoRepositorioImpl(db.lancamentoDao())
        contas.salvar(origem)
        contas.salvar(destino)
        val transferir = TransferirUseCase(lancamentos, AuditoriaRepositorioImpl(db.auditoriaDao()), RoomTransacao(db), contas)
        val chave = "transferencia-taxa"
        repeat(2) { transferir.executar(origem.id, destino.id, 10000L, hoje, chaveIdempotencia = chave, taxa = 200L).getOrThrow() }
        val saldos = CalcularSaldosUseCase(contas, lancamentos)
        assertEquals(-200L, saldos.calcularSaldoAtual(origem.id))
        assertEquals(10000L, saldos.calcularSaldoAtual(destino.id))
        assertEquals(200L, lancamentos.obterTodos(false).single().encargos)
    }

    @Test fun compromissoParcialPreservaVencimentoECalculaSaldoUmaVez() = runBlocking {
        val c = br.com.luminous.wallet.ui.AppContainer(context, db, conta.proprietarioId)
        val hoje = LocalDate.now()
        val vencimento = hoje.minusDays(2)
        val compromisso = c.registrarLancamentoUseCase.executar(TipoLancamento.DESPESA, 30000L, vencimento,
            StatusLancamento.PREVISTO, contaId = conta.id, descricao = "Obrigação fictícia").getOrThrow()
        val pagar = c.compromissosUseCase
        pagar.pagar(compromisso.id, conta.id, 12000L, 200L, hoje.minusDays(4), "parcial-a")
        pagar.pagar(compromisso.id, conta.id, 8000L, 100L, hoje, "parcial-b")
        pagar.pagar(compromisso.id, conta.id, 8000L, 100L, hoje, "parcial-b")
        val item = pagar.listar(c.lancamentoRepositorio.obterTodos(true)).single()
        assertEquals(vencimento, item.compromisso.data)
        assertEquals(listOf(hoje.minusDays(4), hoje), item.pagamentos.map { it.data })
        assertEquals(10000L, item.saldoAberto)
        assertEquals(79700L, c.calcularSaldosUseCase.calcularSaldoAtual(conta.id))
        assertEquals(69700L, c.calcularSaldosUseCase.calcularSaldoPrevisto(conta.id, hoje))
        assertTrue(runCatching { pagar.pagar(compromisso.id, conta.id, 10001L, 0L, hoje, "excesso") }.isFailure)
        assertTrue(c.efetivarLancamentoUseCase.efetivar(compromisso.id).isFailure)
        pagar.cancelar(compromisso.id, "Serviço encerrado")
        val cancelado = pagar.listar(c.lancamentoRepositorio.obterTodos(true)).single()
        assertTrue(cancelado.compromisso.excluido)
        assertEquals(2, cancelado.pagamentos.size)
        assertEquals(79700L, c.calcularSaldosUseCase.calcularSaldoPrevisto(conta.id, hoje))
    }

    @Test fun editarECancelarParcelasEmLoteRevalidamPreviaEPreservamPagamento() = runBlocking {
        val c = br.com.luminous.wallet.ui.AppContainer(context, db, conta.proprietarioId)
        val hoje = LocalDate.now()
        val plano = c.registrarParcelamentoUseCase.executar(30000L, 3, hoje.plusMonths(2), contaId = conta.id).getOrThrow()
        val parcelas = c.lancamentoRepositorio.obterPorParcelamento(plano.id)
        c.compromissosUseCase.pagar(parcelas.first().id, conta.id, 10000L, 0L, hoje, "entrada")
        val lote = c.gerenciarParcelasUseCase
        val pedido = SolicitacaoParcelas(parcelas[1].id, true, 7500L, hoje.plusMonths(4))
        val previa = lote.prever(pedido)
        assertEquals(2, previa.mudancas.size)
        lote.aplicar(previa, "Valor renegociado", "lote-a")
        assertTrue(runCatching { lote.aplicar(previa, "Prévia antiga", "lote-b") }.isFailure)
        val editadas = c.lancamentoRepositorio.obterPorParcelamento(plano.id)
        assertEquals(listOf(10000L, 7500L, 7500L), editadas.map { it.valor })
        val cancelar = lote.prever(SolicitacaoParcelas(editadas[1].id, true))
        lote.aplicar(cancelar, "Contrato encerrado", "lote-c")
        val finais = c.lancamentoRepositorio.obterPorParcelamento(plano.id)
        assertFalse(finais.first().excluido)
        assertTrue(finais.drop(1).all { it.excluido })
        assertEquals(10000L, c.lancamentoRepositorio.obterVinculados(parcelas.first().id).single().valor)
    }

    @Test fun faturaFechadaConservaCompraEAceitaEstornoAposPagamento() = runBlocking {
        val c = br.com.luminous.wallet.ui.AppContainer(context, db, conta.proprietarioId)
        val hoje = LocalDate.now()
        val cartao = Cartao(nome = "Cartão fictício", limite = 60000, diaFechamento = 5, diaVencimento = 20)
        c.cartaoRepositorio.salvar(cartao)
        val mes = YearMonth.from(hoje.minusMonths(1))
        val fatura = Fatura(cartaoId = cartao.id, mesReferencia = mes, dataFechamento = mes.atDay(5), dataVencimento = mes.atDay(20))
        c.faturaRepositorio.salvar(fatura)
        val original = Lancamento(tipo = TipoLancamento.DESPESA, valor = 20000, data = mes.atDay(1),
            situacao = StatusLancamento.EFETIVADO, cartaoId = cartao.id, faturaId = fatura.id)
        c.lancamentoRepositorio.salvar(original)
        assertTrue(c.lixeiraLancamentoUseCase.excluir(original.id).isFailure)
        c.retificarFaturaUseCase.executar(original.id, 1500L, false, "Acréscimo autorizado", hoje, "acrescimo")
        c.retificarFaturaUseCase.executar(original.id, 5000L, true, "Devolução parcial", hoje, "estorno-1")
        assertEquals(16500L, c.calcularFaturasECartaoUseCase.calcularResumoCartao(cartao.id)!!.limiteComprometido)
        c.cartaoRepositorio.salvar(cartao.copy(limite = 80000))
        assertEquals(63500L, c.calcularFaturasECartaoUseCase.calcularResumoCartao(cartao.id)!!.limiteDisponivel)
        c.pagarFaturaUseCase.executar(fatura.id, conta.id, 16500, hoje).getOrThrow()
        c.retificarFaturaUseCase.executar(original.id, 2500L, true, "Devolução posterior", hoje, "estorno-2")
        val resumo = c.calcularFaturasECartaoUseCase.calcularResumoCartao(cartao.id)!!.faturas.single()
        assertEquals(20000L, resumo.totalOriginal)
        assertEquals(16500L, resumo.totalPago)
        assertEquals(2500L, resumo.credito)
        assertEquals(0L, resumo.restante)
        assertEquals(original, c.lancamentoRepositorio.obterPorId(original.id))
        assertEquals(fatura.dataVencimento, resumo.fatura.dataVencimento)
        assertEquals(83500L, c.calcularSaldosUseCase.calcularSaldoAtual(conta.id))
        val manager = BackupManager(db, conta.proprietarioId)
        assertEquals(5, manager.ler(manager.exportarParaLwb()).lancamentos.size)
    }

    @Test fun reservaLogicaETransferenciaRealNaoDuplicamAporte() = runBlocking {
        val c = br.com.luminous.wallet.ui.AppContainer(context, db, conta.proprietarioId)
        val destino = Conta(nome = "Reserva fictícia", tipo = TipoConta.POUPANCA, saldoInicial = 10000)
        c.contaRepositorio.salvar(destino)
        val meta = c.gerenciarMetasUseCase.salvarMeta("Meta fictícia", 90000, null)
        c.gerenciarMetasUseCase.registrarAporte(meta.id, 5000, contaReservaId = destino.id, chave = "reserva-logica")
        assertEquals(10000L, c.calcularSaldosUseCase.calcularSaldoAtual(destino.id))
        repeat(2) {
            c.gerenciarMetasUseCase.registrarAporte(meta.id, 20000, contaReservaId = destino.id,
                contaOrigemId = conta.id, chave = "reserva-real")
        }
        val saldo = c.calcularSaldosUseCase.calcularResumoGeral()
        assertEquals(80000L, c.calcularSaldosUseCase.calcularSaldoAtual(conta.id))
        val resumoReserva = saldo.contas.first { it.conta.id == destino.id }
        assertEquals(30000L, resumoReserva.saldoAtual)
        assertEquals(5000L, resumoReserva.saldoDisponivel)
        assertEquals(25000L, c.gerenciarMetasUseCase.obterResumoMetas().single().valorAportado)
        val movimento = c.lancamentoRepositorio.obterTodos(false).single()
        assertTrue(c.lixeiraLancamentoUseCase.excluir(movimento.id).isFailure)
        assertEquals(0L, saldo.receitasMes)
    }

    @Test fun arquivoPessoalInteroperavelEAutenticado() = runBlocking {
        val manager = BackupManager(db, conta.proprietarioId)
        val senha = "Arquivo de teste · 2026"
        val argumentos = InstrumentationRegistry.getArguments()
        val pacote = java.io.File(context.cacheDir, "compat-pessoal.lwb")
        val origem = java.io.File(context.cacheDir, "compat-recebido.lwb")
        if (argumentos.getString("backupCompat") == "receber") {
            val texto = origem.readText()
            val restaurado = manager.restaurarDeLwb(texto, senha)
            if (android.os.Build.VERSION.SDK_INT < 26 && texto.lineSequence().elementAt(1) == "PBKDF2-SHA256") {
                assertTrue(restaurado.isFailure)
                assertTrue(restaurado.exceptionOrNull()!!.message!!.contains("Android 8"))
            } else {
                assertTrue(restaurado.getOrThrow())
            }
            assertEquals(100000L, db.contaDao().obterPorId(conta.id)!!.saldoInicial)
            return@runBlocking
        }
        val texto = manager.exportarParaLwb(senha)
        val partes = texto.lines().toMutableList()
        assertEquals("LWB2", partes[0])
        assertEquals(if (android.os.Build.VERSION.SDK_INT < 26) "PBKDF2-SHA1" else "PBKDF2-SHA256", partes[1])
        if (argumentos.getString("backupCompat") == "gerar") pacote.writeText(texto)
        val cifras = java.util.Base64.getDecoder().decode(partes[4])
        cifras[cifras.lastIndex] = (cifras.last().toInt() xor 1).toByte()
        partes[4] = java.util.Base64.getEncoder().encodeToString(cifras)
        assertTrue(manager.restaurarDeLwb(partes.joinToString("\n"), senha).isFailure)
        assertEquals(100000L, db.contaDao().obterPorId(conta.id)!!.saldoInicial)
    }
}
