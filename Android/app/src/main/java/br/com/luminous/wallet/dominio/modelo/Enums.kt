package br.com.luminous.wallet.dominio.modelo

enum class TipoConta {
    CARTEIRA,
    CONTA_BANCARIA,
    POUPANCA
}

enum class TipoCategoria {
    RECEITA,
    DESPESA
}

enum class TipoLancamento {
    RECEITA,
    DESPESA,
    TRANSFERENCIA,
    PAGAMENTO_FATURA,
    PAGAMENTO_COMPROMISSO,
    ESTORNO_CARTAO,
    AJUSTE_CARTAO
}

enum class StatusLancamento {
    PREVISTO,
    EFETIVADO
}

enum class StatusFatura {
    ABERTA,
    FECHADA,
    PARCIALMENTE_PAGA,
    PAGA
}

enum class Frequencia {
    SEMANAL,
    MENSAL,
    ANUAL
}

