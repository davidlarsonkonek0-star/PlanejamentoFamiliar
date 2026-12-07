package br.com.luminous.wallet.comum

object DinheiroBorda {
    fun longParaStringCentavos(valor: Long): String = valor.toString()
    fun stringCentavosParaLong(valor: String?): Long = valor?.toLongOrNull() ?: 0L
}
