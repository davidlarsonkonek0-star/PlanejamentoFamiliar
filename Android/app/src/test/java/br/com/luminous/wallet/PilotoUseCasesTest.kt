package br.com.luminous.wallet

import br.com.luminous.wallet.dominio.casodeuso.*
import br.com.luminous.wallet.dominio.modelo.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PilotoUseCasesTest {
    private val contas = FakeContaRepositorio()
    private val categorias = FakeCategoriaRepositorio()
    private val lancamentos = FakeLancamentoRepositorio()
    private val cartoes = FakeCartaoRepositorio()
    private val faturas = FakeFaturaRepositorio()
    private val auditoria = FakeAuditoriaRepositorio()
    private val editar = EditarLancamentoUseCase(lancamentos, contas, categorias, cartoes, faturas, auditoria, TransacaoTeste)
    private val cadastros = GerenciarCadastrosUseCase(contas, categorias, cartoes, auditoria, TransacaoTeste)
    private val saldos = CalcularSaldosUseCase(contas, lancamentos)
    private val hoje = LocalDate.now()
    private val conta = Conta(id="cc",nome="Conta",tipo=TipoConta.CONTA_BANCARIA,saldoInicial=100000L)
    private val cat = Categoria(id="cat",nome="Mercado",tipo=TipoCategoria.DESPESA)

    @Before fun preparar() = runBlocking {
        contas.salvar(conta); categorias.salvar(cat)
        contas.salvar(conta.copy(id="poup",nome="Poupança",saldoInicial=0L))
        cartoes.salvar(Cartao(id="c",nome="Cartão",limite=100000L,diaFechamento=10,diaVencimento=17))
    }

    private suspend fun despesa() = Lancamento(tipo=TipoLancamento.DESPESA,valor=10000L,data=hoje,
        situacao=StatusLancamento.EFETIVADO,contaId="cc",categoriaId="cat",chaveIdempotencia="acao").also { lancamentos.salvar(it) }

    @Test fun editarMantemIdentidadeERecalculaContasEAuditoria() = runBlocking {
        val l=despesa()
        val novo=editar.executar(l.id,2500L,hoje,StatusLancamento.EFETIVADO,"poup",null,"cat","Mercado corrigido").getOrThrow()
        assertEquals(l.id,novo.id); assertEquals(l.chaveIdempotencia,novo.chaveIdempotencia)
        assertEquals(100000L,saldos.calcularSaldoAtual("cc")); assertEquals(-2500L,saldos.calcularSaldoAtual("poup"))
        assertEquals("EDICAO",auditoria.eventos.single().operacao)
        assertTrue(auditoria.eventos.single().antes!!.contains("10000"))
    }

    @Test fun edicaoSemAlteracaoNaoAcrescentaAuditoria() = runBlocking {
        val l=despesa()
        editar.executar(l.id,l.valor,l.data,l.situacao,l.contaId,null,l.categoriaId,null).getOrThrow()
        assertTrue(auditoria.eventos.isEmpty())
    }

    @Test fun dataFuturaExigePrevistoEValorInvalidoNaoAlteraRegistro() = runBlocking {
        val l=despesa()
        assertTrue(editar.executar(l.id,100L,hoje.plusDays(1),StatusLancamento.EFETIVADO,"cc",null,"cat",null).isFailure)
        assertTrue(editar.executar(l.id,0L,hoje,l.situacao,"cc",null,"cat",null).isFailure)
        assertEquals(l,lancamentos.obterPorId(l.id)); assertTrue(auditoria.eventos.isEmpty())
    }

    @Test fun compraPodeMudarDeContaParaCartaoSemDuplicarDespesa() = runBlocking {
        val l=despesa()
        val novo=editar.executar(l.id,l.valor,hoje,l.situacao,null,"c","cat",null).getOrThrow()
        assertNotNull(novo.faturaId)
        assertEquals(100000L,saldos.calcularSaldoAtual("cc"))
        assertEquals(10000L,saldos.calcularResumoGeral(YearMonth.from(hoje)).despesasMes)
        assertEquals(1,lancamentos.lancamentos.size)
    }

    @Test fun reduzirOuMoverCompraJaPagaNaoCorrompeFatura() = runBlocking {
        val mes=YearMonth.from(hoje)
        val f=Fatura(id="f",cartaoId="c",mesReferencia=mes,dataFechamento=mes.atDay(10),dataVencimento=mes.atDay(17))
        faturas.salvar(f)
        val l=Lancamento(tipo=TipoLancamento.DESPESA,valor=10000L,data=hoje,situacao=StatusLancamento.EFETIVADO,cartaoId="c",faturaId="f",categoriaId="cat")
        lancamentos.salvar(l)
        lancamentos.salvar(Lancamento(tipo=TipoLancamento.PAGAMENTO_FATURA,valor=10000L,data=hoje,situacao=l.situacao,contaId="cc",cartaoId="c",faturaId="f"))
        assertTrue(editar.executar(l.id,9000L,hoje,l.situacao,null,"c","cat",null).isFailure)
        assertTrue(editar.executar(l.id,l.valor,hoje,l.situacao,"cc",null,"cat",null).isFailure)
        assertEquals(l,lancamentos.obterPorId(l.id))
        assertEquals(1,faturas.faturas.size)
    }

    @Test fun itemExcluidoParcelaERecorrenciaNaoEntramNaEdicaoSimples() = runBlocking {
        val l=despesa()
        for (bloqueado in listOf(l.copy(excluido=true),l.copy(planoParcelasId="plano"),l.copy(recorrenciaId="rec"))) {
            lancamentos.salvar(bloqueado)
            assertTrue(editar.executar(l.id,100L,hoje,l.situacao,"cc",null,"cat",null).isFailure)
            assertEquals(bloqueado,lancamentos.obterPorId(l.id))
        }
    }

    @Test fun contaArquivadaPodeSerMantidaMasNaoEscolhidaComoNovaOrigem() = runBlocking {
        val l=despesa(); contas.arquivar("cc",true)
        assertTrue(editar.executar(l.id,500L,hoje,l.situacao,"cc",null,"cat",null).isSuccess)
        val outro=l.copy(id="outro",contaId="poup"); lancamentos.salvar(outro)
        assertTrue(editar.executar(outro.id,500L,hoje,l.situacao,"cc",null,"cat",null).isFailure)
    }

    @Test fun transferenciaPodeContinuarPrevistaHoje() = runBlocking {
        val transferir=TransferirUseCase(lancamentos,auditoria,TransacaoTeste,contas)
        val l=transferir.executar("cc","poup",1000L,hoje,situacao=StatusLancamento.PREVISTO).getOrThrow()
        assertEquals(StatusLancamento.PREVISTO,l.situacao)
        assertEquals(100000L,saldos.calcularSaldoAtual("cc"))
        assertTrue(editar.executar(l.id,1000L,hoje,l.situacao,"cc",null,null,null,"cc").isFailure)
    }

    @Test fun renomearContaPreservaSaldoInicialMesmoSeEntradaDiferente() = runBlocking {
        val novo=cadastros.salvarConta("cc","Minha conta",TipoConta.CARTEIRA,999L).getOrThrow()
        assertEquals(100000L,novo.saldoInicial)
        assertEquals("cc",novo.id)
    }

    @Test fun nomeAtivoDuplicadoBloqueiaEReativacaoConfereConflito() = runBlocking {
        assertTrue(cadastros.salvarConta(null,"  conta  ",TipoConta.CARTEIRA,0L).isFailure)
        cadastros.arquivarConta("poup",true).getOrThrow()
        cadastros.salvarConta(null,"Poupança",TipoConta.POUPANCA,0L).getOrThrow()
        assertTrue(cadastros.arquivarConta("poup",false).isFailure)
        assertTrue(contas.obterPorId("poup")!!.arquivada)
    }

    @Test fun ultimaContaAtivaNaoPodeSerArquivada() = runBlocking {
        cadastros.arquivarConta("poup",true).getOrThrow()
        assertTrue(cadastros.arquivarConta("cc",true).isFailure)
        assertFalse(contas.obterPorId("cc")!!.arquivada)
    }

    @Test fun arquivarCategoriaPreservaHistoricoETipo() = runBlocking {
        val l=despesa()
        cadastros.arquivarCategoria("cat",true).getOrThrow()
        assertTrue(categorias.obterPorTipo(TipoCategoria.DESPESA).isEmpty())
        assertEquals("cat",lancamentos.obterPorId(l.id)!!.categoriaId)
        assertTrue(cadastros.salvarCategoria("cat","Outra",TipoCategoria.RECEITA).isFailure)
        assertEquals(TipoCategoria.DESPESA,categorias.obterPorId("cat")!!.tipo)
    }

    @Test fun arquivarCartaoPreservaHistorico() = runBlocking {
        cadastros.arquivarCartao("c", true).getOrThrow()
        assertTrue(cartoes.obterPorId("c")!!.arquivado)
        cadastros.arquivarCartao("c", false).getOrThrow()
        assertFalse(cartoes.obterPorId("c")!!.arquivado)
    }

    @Test fun chaveDoCadastroPermiteRetomarSemDuplicar() = runBlocking {
        val primeira=cadastros.salvarConta(null,"Nova",TipoConta.CARTEIRA,500L,"mesma-chave").getOrThrow()
        val repetida=cadastros.salvarConta(null,"Nova",TipoConta.CARTEIRA,500L,"mesma-chave").getOrThrow()
        assertEquals(primeira,repetida)
        assertEquals(3,contas.contas.size)
        assertEquals(1,auditoria.eventos.size)
    }
}
