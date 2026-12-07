package br.com.luminous.wallet

import br.com.luminous.wallet.dados.backup.*
import br.com.luminous.wallet.dados.entidade.*
import br.com.luminous.wallet.dominio.modelo.*
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class BackupCodecTest {
    private fun dados() = DadosTabelas(
        contas = listOf(ContaEntity("cc", "Conta", TipoConta.CARTEIRA, Long.MAX_VALUE, false, PROPRIETARIO_PADRAO)),
        categorias = emptyList(), lancamentos = emptyList(),
        cartoes = listOf(CartaoEntity("c", "Cartão", 100000L, 10, 17, "cc", false, PROPRIETARIO_PADRAO)),
        faturas = listOf(FaturaEntity("f", "c", YearMonth.of(2026, 11), LocalDate.of(2026,11,10), LocalDate.of(2026,11,17), StatusFatura.ABERTA, PROPRIETARIO_PADRAO)),
        planosParcelas = emptyList(), recorrencias = emptyList(), orcamentos = emptyList(), metas = emptyList(), aportesMeta = emptyList(),
        auditoria = listOf(AuditoriaEntity("a", "Conta", "cc", "CRIACAO", null, null, Instant.parse("2026-11-05T00:00:00Z"), PROPRIETARIO_PADRAO)),
        backupsMetadados = emptyList()
    )

    @Test fun idaEVoltaPreservaLongEDatas() {
        val dados = dados()
        assertEquals(dados, BackupCodec.decodificar(BackupCodec.codificar(dados)))
    }

    @Test fun checksumCorrompidoEVersaoIncompativelSaoRejeitados() {
        val json = JsonParser.parseString(BackupCodec.codificar(dados())).asJsonObject
        json.getAsJsonObject("manifesto").addProperty("checksum", "invalido")
        assertTrue(runCatching { BackupCodec.decodificar(json.toString()) }.isFailure)
        json.getAsJsonObject("manifesto").addProperty("versaoEsquema", 999)
        assertTrue(runCatching { BackupCodec.decodificar(json.toString()) }.isFailure)
    }

    @Test fun tabelaAusenteFalhaMesmoComChecksumValido() {
        val json = JsonParser.parseString(BackupCodec.codificar(dados())).asJsonObject
        val tabelas = JsonParser.parseString(json.get("dadosJson").asString).asJsonObject
        tabelas.remove("aportesMeta")
        val texto = tabelas.toString()
        val hash = MessageDigest.getInstance("SHA-256").digest(texto.toByteArray()).joinToString("") { "%02x".format(it) }
        json.addProperty("dadosJson", texto)
        json.getAsJsonObject("manifesto").addProperty("checksum", hash)
        assertTrue(runCatching { BackupCodec.decodificar(json.toString()) }.isFailure)
    }

    @Test fun referenciaOrfaEBackupMarcadoComoCriptografadoSaoRejeitados() {
        assertTrue(runCatching { BackupCodec.decodificar(BackupCodec.codificar(dados().copy(contas = emptyList()))) }.isFailure)
        val json = JsonParser.parseString(BackupCodec.codificar(dados())).asJsonObject
        json.getAsJsonObject("manifesto").addProperty("criptografado", true)
        assertTrue(runCatching { BackupCodec.decodificar(json.toString()) }.isFailure)
    }
}
