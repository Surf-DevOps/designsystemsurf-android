package com.surf.surfhubds.components

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.AppStrings
import com.surf.surfhubds.util.dpToPx

/**
 * Formulário de cartão de crédito dentro da tela (Figma "PROGRAMAR RECARGA DO GRUPO_PRIMEIRO
 * CARTAO"): número, validade + CVV, nome impresso e CPF/CNPJ, com a mesma formatação, os mesmos
 * textos (AppStrings `card_form_*`) e as mesmas validações do [DSSCardFormBottomSheet]. Não tem
 * botão próprio: a tela chama [read] no botão dela.
 */
class DSSCardFormView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    private val numberField = field("card_form_card_number", "Número do cartão", DSSLabelTextField.Type.Numeric(19))
    private val expiryField = field("card_form_expiry", "Validade (MM/AA)", DSSLabelTextField.Type.Numeric(5))
    private val cvvField = field("card_form_cvv", "CVV", DSSLabelTextField.Type.Numeric(3))
    private val holderField = field("card_form_holder_name", "Nome impresso no cartão", DSSLabelTextField.Type.Text)
    private val documentField = field("card_form_document", "CPF / CNPJ", DSSLabelTextField.Type.CpfOrCnpj)

    private val numberError = errorLabel()
    private val expiryError = errorLabel()
    private val cvvError = errorLabel()
    private val holderError = errorLabel()
    private val documentError = errorLabel()

    init {
        orientation = VERTICAL
        val ctx = context
        addView(numberField, fieldParams(0f))
        addView(numberError, errorParams())
        val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        row.addView(column(expiryField, expiryError), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = 6f.dpToPx(ctx) })
        row.addView(column(cvvField, cvvError), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = 6f.dpToPx(ctx) })
        addView(row, fieldParams(12f))
        addView(holderField, fieldParams(12f))
        addView(holderError, errorParams())
        addView(documentField, fieldParams(12f))
        addView(documentError, errorParams())

        format(numberField, 16) { d -> d.chunked(4).joinToString(" ") }
        format(expiryField, 4) { d -> if (d.length > 2) d.take(2) + "/" + d.drop(2) else d }
        format(cvvField, 3) { it }
        numberField.editText.inputType = InputType.TYPE_CLASS_NUMBER
        expiryField.editText.inputType = InputType.TYPE_CLASS_NUMBER
        cvvField.editText.inputType = InputType.TYPE_CLASS_NUMBER
        holderField.editText.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PERSON_NAME
        numberField.setupNavigation(next = expiryField)
        expiryField.setupNavigation(previous = numberField, next = cvvField)
        cvvField.setupNavigation(previous = expiryField, next = holderField)
        holderField.setupNavigation(previous = cvvField, next = documentField)
        documentField.setupNavigation(previous = holderField)
        refresh()
        setupThemeObserver()
    }

    /**
     * Valida e devolve os dados, ou `null` mostrando os erros embaixo de cada campo
     * (mesmas regras do sheet: 16 dígitos, MM/AA, CVV, nome e documento obrigatórios).
     */
    fun read(): DSSCardFormData? {
        val errors = listOf(numberError, expiryError, cvvError, holderError, documentError)
        errors.forEach { it.visibility = View.GONE }
        val number = numberField.digits()
        val expiry = expiryField.digits()
        val cvv = cvvField.digits()
        val holder = holderField.editText.text?.toString().orEmpty().trim()
        val document = documentField.digits()
        fun fail(label: TextView, key: String, fallback: String) {
            label.text = AppStrings.brand(context, key, fallback)
            label.visibility = View.VISIBLE
        }
        if (number.length != 16) fail(numberError, "card_form_error_card_number", "Número do cartão é obrigatório.")
        if (expiry.length < 4) fail(expiryError, "card_form_error_expiry", "Validade é obrigatório.")
        if (cvv.isEmpty()) fail(cvvError, "card_form_error_cvv", "CVV é obrigatório.")
        if (holder.isEmpty()) fail(holderError, "card_form_error_holder", "Nome impresso é obrigatório.")
        if (document.isEmpty()) fail(documentError, "card_form_error_document", "CPF / CNPJ é obrigatório.")
        if (errors.any { it.visibility == View.VISIBLE }) return null
        return DSSCardFormData(
            number = number,
            expiryMonth = expiry.take(2),
            expiryYear = expiry.takeLast(2),
            cvv = cvv,
            holderName = holder,
            document = document,
        )
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        // Como no sheet: o erro usa a cor da marca (primary), não o token de erro.
        listOf(numberError, expiryError, cvvError, holderError, documentError).forEach { it.setTextColor(DSSColors.primary()) }
    }

    private fun field(key: String, fallback: String, type: DSSLabelTextField.Type) = DSSLabelTextField(context).apply {
        configure(placeholder = AppStrings.brand(context, key, fallback), type = type)
    }

    private fun errorLabel() = TextView(context).apply {
        textSize = 12f
        visibility = View.GONE
    }

    private fun column(field: View, error: View) = LinearLayout(context).apply {
        orientation = VERTICAL
        addView(field, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(error, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = 4f.dpToPx(context) })
    }

    private fun fieldParams(topDp: Float) = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        topMargin = topDp.dpToPx(context)
    }

    private fun errorParams() = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
        topMargin = 4f.dpToPx(context)
    }

    private fun DSSLabelTextField.digits() = editText.text?.toString().orEmpty().filter(Char::isDigit)

    private fun format(field: DSSLabelTextField, maxDigits: Int, block: (String) -> String) {
        val edit = field.editText
        edit.addTextChangedListener(object : TextWatcher {
            private var updating = false
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (updating || s == null) return
                val formatted = block(s.toString().filter(Char::isDigit).take(maxDigits))
                if (formatted != s.toString()) {
                    updating = true
                    edit.setText(formatted)
                    edit.setSelection(formatted.length)
                    updating = false
                }
            }
        })
    }
}
