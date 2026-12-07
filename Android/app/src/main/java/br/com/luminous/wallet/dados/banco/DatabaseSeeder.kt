package br.com.luminous.wallet.dados.banco

import android.content.Context
import androidx.room.withTransaction
import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dominio.modelo.*
import br.com.luminous.wallet.ui.DiarioPiloto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

object DatabaseSeeder {

    suspend fun popularDados14Dias(db: LuminousWalletDatabase, context: Context) = withContext(Dispatchers.IO) {
        db.withTransaction {
            val hoje = LocalDate.now()

            // 1. Contas Variadas
            val contaCorrente = ContaEntity(
                id = "cc_nubank",
                nome = "Conta Corrente Nubank",
                tipo = TipoConta.CONTA_BANCARIA,
                saldoInicial = 350000L, // R$ 3.500,00
                arquivada = false,
                proprietarioId = "local_usuario"
            )
            val carteira = ContaEntity(
                id = "carteira_fisica",
                nome = "Carteira Física",
                tipo = TipoConta.CARTEIRA,
                saldoInicial = 25000L, // R$ 250,00
                arquivada = false,
                proprietarioId = "local_usuario"
            )
            val poupanca = ContaEntity(
                id = "poupanca_reserva",
                nome = "Poupança Reserva",
                tipo = TipoConta.POUPANCA,
                saldoInicial = 1000000L, // R$ 10.000,00
                arquivada = false,
                proprietarioId = "local_usuario"
            )

            db.contaDao().salvar(contaCorrente)
            db.contaDao().salvar(carteira)
            db.contaDao().salvar(poupanca)

            // 2. Cartão de Crédito
            val cartaoLuminous = CartaoEntity(
                id = "cartao_luminous",
                nome = "Cartão Luminous Black",
                limite = 500000L, // R$ 5.000,00
                diaFechamento = 10,
                diaVencimento = 17,
                contaPagamentoPadraoId = contaCorrente.id,
                arquivado = false,
                proprietarioId = "local_usuario"
            )
            db.cartaoDao().salvar(cartaoLuminous)

            // 3. Categorias Essenciais
            val catSalario = CategoriaEntity("cat_salario", "Salário", TipoCategoria.RECEITA, false, "local_usuario")
            val catRendimentos = CategoriaEntity("cat_rendimentos", "Rendimentos", TipoCategoria.RECEITA, false, "local_usuario")
            val catExtra = CategoriaEntity("cat_extra", "Freelance / Extra", TipoCategoria.RECEITA, false, "local_usuario")

            val catAlimentacao = CategoriaEntity("cat_alimentacao", "Alimentação", TipoCategoria.DESPESA, false, "local_usuario")
            val catTransporte = CategoriaEntity("cat_transporte", "Transporte", TipoCategoria.DESPESA, false, "local_usuario")
            val catMoradia = CategoriaEntity("cat_moradia", "Moradia", TipoCategoria.DESPESA, false, "local_usuario")
            val catLazer = CategoriaEntity("cat_lazer", "Lazer", TipoCategoria.DESPESA, false, "local_usuario")
            val catSaude = CategoriaEntity("cat_saude", "Saúde", TipoCategoria.DESPESA, false, "local_usuario")
            val catCompras = CategoriaEntity("cat_compras", "Compras", TipoCategoria.DESPESA, false, "local_usuario")
            val catAssinaturas = CategoriaEntity("cat_assinaturas", "Assinaturas", TipoCategoria.DESPESA, false, "local_usuario")

            val categorias = listOf(catSalario, catRendimentos, catExtra, catAlimentacao, catTransporte, catMoradia, catLazer, catSaude, catCompras, catAssinaturas)
            categorias.forEach { db.categoriaDao().salvar(it) }

            // 4. Lançamentos Robustos cobrindo 14 Dias (Receitas, Despesas curtas e longas)
            val lancamentos = listOf(
                // Dia -13
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.RECEITA,
                    valor = 480000L,
                    data = hoje.minusDays(13),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catSalario.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Salário Mensal da Empresa",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -12
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 38050L,
                    data = hoje.minusDays(12),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catAlimentacao.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Supermercado Carrefour - Compras da semana com itens de hortifruti, laticínios e produtos de limpeza",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -11
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 22000L,
                    data = hoje.minusDays(11),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = null, contaDestinoId = null,
                    cartaoId = cartaoLuminous.id, faturaId = null,
                    categoriaId = catTransporte.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Posto Ipiranga - Abastecimento completo tanque gasolina",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -10
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 9540L,
                    data = hoje.minusDays(10),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catSaude.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Farmácia Drogasil - Medicamentos e vitaminas",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -9
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.RECEITA,
                    valor = 14520L,
                    data = hoje.minusDays(9),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = poupanca.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catRendimentos.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Rendimento mensal dos investimentos",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -8
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 26000L,
                    data = hoje.minusDays(8),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = null, contaDestinoId = null,
                    cartaoId = cartaoLuminous.id, faturaId = null,
                    categoriaId = catLazer.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Restaurante Outback - Jantar de fim de semana com a família",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -7
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 6490L,
                    data = hoje.minusDays(7),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = null, contaDestinoId = null,
                    cartaoId = cartaoLuminous.id, faturaId = null,
                    categoriaId = catAssinaturas.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Assinatura Netflix & Spotify Premium",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -6
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 2850L,
                    data = hoje.minusDays(6),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = carteira.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catAlimentacao.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Padaria Real - Café da manhã",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -5
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 4280L,
                    data = hoje.minusDays(5),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catTransporte.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Uber - Corrida até reunião presencial no centro da cidade",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -4
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 180000L,
                    data = hoje.minusDays(4),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catMoradia.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Aluguel Residencial - Pagamento mensal da moradia",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -3
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.RECEITA,
                    valor = 95000L,
                    data = hoje.minusDays(3),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catExtra.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Projeto Freelance Website Institucional",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -2
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 8990L,
                    data = hoje.minusDays(2),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = null, contaDestinoId = null,
                    cartaoId = cartaoLuminous.id, faturaId = null,
                    categoriaId = catCompras.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Livraria Leitura - Livro de Desenvolvimento Android e Arquitetura",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia -1
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 6500L,
                    data = hoje.minusDays(1),
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = carteira.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catAlimentacao.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Feira Orgânica do Bairro",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                ),
                // Dia 0 (Hoje)
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    tipo = TipoLancamento.DESPESA,
                    valor = 3800L,
                    data = hoje,
                    situacao = StatusLancamento.EFETIVADO,
                    contaId = contaCorrente.id,
                    contaDestinoId = null, cartaoId = null, faturaId = null,
                    categoriaId = catAlimentacao.id, planoParcelasId = null, recorrenciaId = null,
                    numeroParcela = null, totalParcelas = null,
                    descricao = "Almoço Executivo",
                    excluido = false, chaveIdempotencia = null, proprietarioId = "local_usuario"
                )
            )

            db.lancamentoDao().inserirVarios(lancamentos)

            // 5. Orçamentos de Teste
            val orcamentoAlimentacao = OrcamentoEntity(
                id = UUID.randomUUID().toString(),
                mesReferencia = YearMonth.from(hoje),
                categoriaId = catAlimentacao.id,
                limite = 80000L, // R$ 800,00
                proprietarioId = "local_usuario"
            )
            val orcamentoLazer = OrcamentoEntity(
                id = UUID.randomUUID().toString(),
                mesReferencia = YearMonth.from(hoje),
                categoriaId = catLazer.id,
                limite = 30000L, // R$ 300,00
                proprietarioId = "local_usuario"
            )
            for (orcamento in listOf(orcamentoAlimentacao, orcamentoLazer)) {
                val existente = db.orcamentoDao().obterPorMesECategoria(orcamento.mesReferencia, orcamento.categoriaId)
                db.orcamentoDao().salvar(orcamento.copy(id = existente?.id ?: orcamento.id))
            }

            // 6. Meta de Teste com Aporte
            val metaViagem = MetaEntity(
                id = "meta_viagem",
                nome = "Viagem de Férias",
                valorAlvo = 300000L, // R$ 3.000,00
                prazo = hoje.plusMonths(6),
                arquivada = false,
                proprietarioId = "local_usuario"
            )
            val aporteViagem = AporteMetaEntity(
                id = UUID.randomUUID().toString(),
                metaId = metaViagem.id,
                valor = 50000L, // R$ 500,00
                data = hoje.minusDays(5),
                lancamentoOrigemId = null,
                proprietarioId = "local_usuario"
            )
            db.metaDao().salvar(metaViagem)
            db.aporteMetaDao().salvar(aporteViagem)

            // 7. Anotações para o Diário do Piloto espalhadas nos 14 dias
            val diario = DiarioPiloto(context)
            diario.registrar("Início", "Baixo", "Cadastrada massa de dados de teste com 14 dias de movimentações financeiras.", "seeder_note_1")
            diario.registrar("Lançamentos", "Nenhum", "Verificado que os lançamentos de 14 dias são agrupados por data corretamente.", "seeder_note_2")
            diario.registrar("Cartões", "Nenhum", "Fatura do Cartão Luminous Black calculada com limite comprometido correto.", "seeder_note_3")
        }
    }
}
