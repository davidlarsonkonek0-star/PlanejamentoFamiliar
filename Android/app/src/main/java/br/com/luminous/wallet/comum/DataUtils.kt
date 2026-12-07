package br.com.luminous.wallet.comum

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

object DataUtils {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.forLanguageTag("pt-BR"))
        .withResolverStyle(ResolverStyle.STRICT)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"))
    private val shortMonthYearFormatter = DateTimeFormatter.ofPattern("MM/yyyy", Locale.forLanguageTag("pt-BR"))

    fun formatarData(data: LocalDate): String {
        return data.format(dateFormatter)
    }

    fun parseData(texto: String): LocalDate {
        return LocalDate.parse(texto.trim(), dateFormatter)
    }

    fun formatarMesAno(mesAno: YearMonth): String {
        return mesAno.format(monthYearFormatter)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.forLanguageTag("pt-BR")) else it.toString() }
    }

    fun formatarMesAnoCurto(mesAno: YearMonth): String {
        return mesAno.format(shortMonthYearFormatter)
    }

    /**
     * Ajusta um dia desejado para caber no mês (ex: dia 31 em fevereiro vira 28 ou 29).
     */
    fun ajustarDiaParaMes(mesAno: YearMonth, diaDesejado: Int): LocalDate {
        val maxDias = mesAno.lengthOfMonth()
        val diaFinal = diaDesejado.coerceIn(1, maxDias)
        return mesAno.atDay(diaFinal)
    }

    /**
     * Calcula o ciclo da fatura (mês de referência, data de fechamento e data de vencimento)
     * para uma compra em uma data específica, seguindo rigorosamente a RN-07:
     * - Compras feitas até o dia de fechamento (inclusive) entram na fatura que fecha naquele mês.
     * - Compras feitas após o dia de fechamento entram na fatura do mês seguinte.
     * - O vencimento é no dia de vencimento do mês de fechamento, se diaVencimento > diaFechamento;
     *   ou no mês seguinte ao fechamento, caso contrário.
     */
    fun calcularCicloFatura(
        dataCompra: LocalDate,
        diaFechamento: Int,
        diaVencimento: Int
    ): Triple<YearMonth, LocalDate, LocalDate> {
        require(diaFechamento in 1..31 && diaVencimento in 1..31) { "Os dias do cartão devem estar entre 1 e 31." }
        val mesFechamento = if (dataCompra.dayOfMonth <= diaFechamento) {
            YearMonth.from(dataCompra)
        } else {
            YearMonth.from(dataCompra).plusMonths(1)
        }

        val mesVencimento = if (diaVencimento > diaFechamento) mesFechamento else mesFechamento.plusMonths(1)
        return calcularCicloPorVencimento(mesVencimento, diaFechamento, diaVencimento)
    }

    fun calcularCicloPorVencimento(
        mesVencimento: YearMonth,
        diaFechamento: Int,
        diaVencimento: Int
    ): Triple<YearMonth, LocalDate, LocalDate> {
        require(diaFechamento in 1..31 && diaVencimento in 1..31) { "Os dias do cartão devem estar entre 1 e 31." }
        val mesFechamento = if (diaVencimento > diaFechamento) mesVencimento else mesVencimento.minusMonths(1)
        return Triple(mesFechamento, ajustarDiaParaMes(mesFechamento, diaFechamento),
            ajustarDiaParaMes(mesVencimento, diaVencimento))
    }
}
