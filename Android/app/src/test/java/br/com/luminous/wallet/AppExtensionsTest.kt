package br.com.luminous.wallet

import br.com.luminous.wallet.comum.DinheiroBorda
import org.junit.Assert.assertEquals
import org.junit.Test

class AppExtensionsTest {
    @Test
    fun testDinheiroBordaConversion() {
        val cents = 1250L
        val str = DinheiroBorda.longParaStringCentavos(cents)
        assertEquals("1250", str)
        val backToLong = DinheiroBorda.stringCentavosParaLong(str)
        assertEquals(1250L, backToLong)
        assertEquals(0L, DinheiroBorda.stringCentavosParaLong(null))
    }
}
