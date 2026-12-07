package br.com.luminous.wallet.comum

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import java.lang.ref.WeakReference
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * TextWatcher que formata a entrada do usuário como moeda brasileira em tempo real (R$ 0,00).
 * Converte o texto digitado em BigDecimal e aplica o formato brasileiro com NumberFormat.getCurrencyInstance(Locale("pt", "BR")).
 */
class MoneyTextWatcher(editText: EditText) : TextWatcher {
    private val editTextRef = WeakReference(editText)
    private val locale = Locale("pt", "BR")
    private var isUpdating = false

    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

    override fun afterTextChanged(editable: Editable?) {
        val editText = editTextRef.get() ?: return
        if (isUpdating) return

        val originalString = editable.toString()
        // Mantém apenas os dígitos
        val cleanString = originalString.replace("[^\\d]".toRegex(), "")

        if (cleanString.isEmpty()) {
            isUpdating = true
            editText.setText("")
            isUpdating = false
            return
        }

        val parsed = BigDecimal(cleanString).divide(BigDecimal(100), 2, RoundingMode.UNNECESSARY)
        val formatted = NumberFormat.getCurrencyInstance(locale).format(parsed)

        isUpdating = true
        editText.setText(formatted)
        editText.setSelection(formatted.length)
        isUpdating = false
    }
}

