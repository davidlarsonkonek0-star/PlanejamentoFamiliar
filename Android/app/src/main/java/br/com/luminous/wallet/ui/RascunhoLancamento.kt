package br.com.luminous.wallet.ui

import android.os.Bundle
import br.com.luminous.wallet.comum.MoedaUtils
import br.com.luminous.wallet.dominio.modelo.*
import java.time.LocalDate
import java.util.UUID

data class RascunhoLancamento(
    val chave: String = UUID.randomUUID().toString(),
    val id: String? = null,
    var tipo: TipoLancamento = TipoLancamento.DESPESA,
    var valor: String = "",
    var data: LocalDate = LocalDate.now(),
    var situacao: StatusLancamento = StatusLancamento.EFETIVADO,
    var origem: String? = null,
    var destino: String? = null,
    var categoria: String? = null,
    var descricao: String = "",
    var taxa: String = ""
) {
    fun paraBundle() = Bundle().apply {
        putString("chave", chave); putString("id", id); putString("tipo", tipo.name)
        putString("valor", valor); putString("data", data.toString()); putString("situacao", situacao.name)
        putString("origem", origem); putString("destino", destino); putString("categoria", categoria)
        putString("descricao", descricao)
        putString("taxa", taxa)
    }

    companion object {
        fun deBundle(b: Bundle) = RascunhoLancamento(
            chave = requireNotNull(b.getString("chave")), id = b.getString("id"),
            tipo = TipoLancamento.valueOf(requireNotNull(b.getString("tipo"))), valor = b.getString("valor").orEmpty(),
            data = LocalDate.parse(b.getString("data")), situacao = StatusLancamento.valueOf(requireNotNull(b.getString("situacao"))),
            origem = b.getString("origem"), destino = b.getString("destino"), categoria = b.getString("categoria"), descricao = b.getString("descricao").orEmpty(), taxa = b.getString("taxa").orEmpty()
        )

        fun deLancamento(l: Lancamento) = RascunhoLancamento(id = l.id, tipo = l.tipo,
            valor = MoedaUtils.formatarMoeda(l.valor), data = l.data, situacao = l.situacao,
            origem = l.cartaoId?.let { "CARTAO_$it" } ?: l.contaId?.let { "CONTA_$it" },
            destino = l.contaDestinoId, categoria = l.categoriaId, descricao = l.descricao.orEmpty(), taxa = l.encargos.takeIf { it > 0 }?.let(MoedaUtils::formatarMoeda).orEmpty())
    }
}
