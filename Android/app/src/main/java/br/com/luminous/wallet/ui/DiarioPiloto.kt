package br.com.luminous.wallet.ui

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import androidx.core.content.edit

class DiarioPiloto(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("luminous_piloto", Context.MODE_PRIVATE)

    fun registrar(tela: String, impacto: String, relato: String, id: String = UUID.randomUUID().toString()) = synchronized(trava) {
        require(relato.isNotBlank()) { "Descreva o que aconteceu." }
        require(relato.length <= 2000)
        val notas = JSONArray(prefs.getString("observacoes", "[]"))
        for (i in 0 until notas.length()) if (notas.getJSONObject(i).getString("id") == id) return@synchronized
        notas.put(JSONObject().put("id", id)
            .put("data", LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm")))
            .put("tela", tela).put("impacto", impacto).put("relato", relato.trim()))
        prefs.edit(commit = true) { putString("observacoes", notas.toString()) }
    }

    fun quantidade(): Int = synchronized(trava) { JSONArray(prefs.getString("observacoes", "[]")).length() }

    fun exportar(versao: String): String = synchronized(trava) {
        val notas = JSONArray(prefs.getString("observacoes", "[]"))
        buildString {
            append("Luminous Wallet — observações do piloto\nVersão: $versao\n")
            append("Registros deste aparelho. Nenhum envio automático.\n\n")
            for (i in 0 until notas.length()) {
                val n = notas.getJSONObject(i)
                append("${i + 1}. ${n.getString("data")} — ${n.getString("tela")}\n")
                append("Impacto: ${n.getString("impacto")}\n${n.getString("relato")}\n\n")
            }
            if (notas.length() == 0) append("Nenhuma observação registrada.\n")
        }
    }

    companion object { private val trava = Any() }
}
