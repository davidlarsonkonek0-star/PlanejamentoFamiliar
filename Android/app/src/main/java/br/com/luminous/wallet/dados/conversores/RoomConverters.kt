package br.com.luminous.wallet.dados.conversores

import androidx.room.TypeConverter
import br.com.luminous.wallet.dominio.modelo.*
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class RoomConverters {
    @TypeConverter
    fun deLocalDate(date: LocalDate?): String? = date?.toString()

    @TypeConverter
    fun paraLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }

    @TypeConverter
    fun deYearMonth(ym: YearMonth?): String? = ym?.toString()

    @TypeConverter
    fun paraYearMonth(value: String?): YearMonth? = value?.let { YearMonth.parse(it) }

    @TypeConverter
    fun deInstant(instant: Instant?): Long? = instant?.toEpochMilli()

    @TypeConverter
    fun paraInstant(value: Long?): Instant? = value?.let { Instant.ofEpochMilli(it) }

    @TypeConverter
    fun deTipoConta(tipo: TipoConta?): String? = tipo?.name

    @TypeConverter
    fun paraTipoConta(value: String?): TipoConta? = value?.let { TipoConta.valueOf(it) }

    @TypeConverter
    fun deTipoCategoria(tipo: TipoCategoria?): String? = tipo?.name

    @TypeConverter
    fun paraTipoCategoria(value: String?): TipoCategoria? = value?.let { TipoCategoria.valueOf(it) }

    @TypeConverter
    fun deTipoLancamento(tipo: TipoLancamento?): String? = tipo?.name

    @TypeConverter
    fun paraTipoLancamento(value: String?): TipoLancamento? = value?.let { TipoLancamento.valueOf(it) }

    @TypeConverter
    fun deStatusLancamento(status: StatusLancamento?): String? = status?.name

    @TypeConverter
    fun paraStatusLancamento(value: String?): StatusLancamento? = value?.let { StatusLancamento.valueOf(it) }

    @TypeConverter
    fun deStatusFatura(status: StatusFatura?): String? = status?.name

    @TypeConverter
    fun paraStatusFatura(value: String?): StatusFatura? = value?.let { StatusFatura.valueOf(it) }

    @TypeConverter
    fun deFrequencia(freq: Frequencia?): String? = freq?.name

    @TypeConverter
    fun paraFrequencia(value: String?): Frequencia? = value?.let { Frequencia.valueOf(it) }
}

