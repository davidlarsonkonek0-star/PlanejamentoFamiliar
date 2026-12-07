package br.com.luminous.wallet.comum

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

object MoedaUtils {
    private val localePtBr = Locale.forLanguageTag("pt-BR")

    /**
     * Formata um valor em centavos (Long) para a representação monetária brasileira (ex: R$ 1.349,50).
     */
    fun formatarMoeda(centavos: Long): String {
        val formato = NumberFormat.getCurrencyInstance(localePtBr)
        val decimal = BigDecimal(centavos).divide(BigDecimal(100), 2, RoundingMode.UNNECESSARY)
        return formato.format(decimal)
    }

    /**
     * Converte uma string digitada pelo usuário (ex: "1349,50" ou "1.349,50" ou "100") em centavos inteiros (Long).
     * Utiliza estritamente BigDecimal e operações inteiras para evitar perda de precisão de Float/Double (RN-01).
     */
    fun converterTextoParaCentavos(texto: String): Long {
        if (texto.isBlank()) return 0L
        val limpo = texto.trim()
            .replace("R$", "")
            .replace(Regex("[\\s\\u00A0\\u202F]"), "")
            .replace(".", "")
            .replace(",", ".")
            .trim()
        if (limpo.isEmpty()) return 0L
        val decimal = BigDecimal(limpo)
        val centavos = decimal.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        return centavos
    }

    /**
     * Divide um valor total em centavos pelo número de parcelas (RN-08).
     * As primeiras parcelas recebem o valor base inteiro, e o resto de centavos é adicionado à última parcela.
     */
    fun calcularParcelas(valorTotal: Long, quantidadeParcelas: Int): List<Long> {
        require(quantidadeParcelas >= 2) { "Quantidade de parcelas deve ser pelo menos 2." }
        require(valorTotal > 0) { "Valor total deve ser maior que zero." }
        require(valorTotal >= quantidadeParcelas) { "Cada parcela deve ter pelo menos um centavo." }

        val baseCentavos = valorTotal / quantidadeParcelas
        val restoCentavos = valorTotal % quantidadeParcelas

        return List(quantidadeParcelas) { index ->
            if (index == quantidadeParcelas - 1) {
                baseCentavos + restoCentavos
            } else {
                baseCentavos
            }
        }
    }
}

