package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.core.widget.doAfterTextChanged
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams

/**
 * Integrante a preencher (Figma "Quem vai fazer parte da sua família?"): card com borda, título
 * ("Você", "Integrante 1"), nome e número. Com erro no número a borda do card fica vermelha e a
 * mensagem aparece embaixo do campo. [Model.editable] desligado mostra os dados travados (titular).
 */
class DSSMemberFormCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: CharSequence,
        val name: String = "",
        val phone: String = "",
        val namePlaceholder: String = "Nome",
        val phonePlaceholder: String = "Número",
        val editable: Boolean = true,
    )

    var onNameChanged: ((String) -> Unit)? = null
    var onPhoneChanged: ((String) -> Unit)? = null

    val nameField = DSSLabelTextField(context)
    val phoneField = DSSLabelTextField(context)

    private val titleLabel = dssText(context, DSSWeight.SEMIBOLD, 12f, DSSColors.textSecondary())
    private var error: String? = null

    init {
        orientation = VERTICAL
        val p = 12f.dpToPx(context)
        setPadding(p, 16f.dpToPx(context), p, p)
        addView(titleLabel, matchWidthParams())
        addView(nameField, matchWidthParams().apply { topMargin = 10f.dpToPx(context) })
        addView(phoneField, matchWidthParams().apply { topMargin = 8f.dpToPx(context) })
        nameField.editText.doAfterTextChanged { onNameChanged?.invoke(it?.toString().orEmpty()) }
        phoneField.editText.doAfterTextChanged {
            setPhoneError(null)
            onPhoneChanged?.invoke(it?.toString().orEmpty())
        }
        refresh()
        setupThemeObserver()
    }

    fun configure(model: Model) {
        titleLabel.text = model.title
        nameField.configure(placeholder = model.namePlaceholder, fontSize = 14f)
        phoneField.configure(placeholder = model.phonePlaceholder, type = DSSLabelTextField.Type.Phone, showsErrorLabel = true, fontSize = 14f)
        if (nameField.text?.toString() != model.name) nameField.text = model.name
        if (phoneField.text?.toString() != model.phone) phoneField.text = model.phone
        listOf(nameField, phoneField).forEach {
            it.isEnabled = model.editable
            it.editText.isEnabled = model.editable
            it.alpha = if (model.editable) 1f else 0.6f
        }
    }

    fun setPhoneError(message: String?) {
        if (message == error) return
        error = message
        phoneField.setError(message)
        refresh()
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        titleLabel.setTextColor(DSSColors.textSecondary())
        val border = if (error != null) DSSColors.error() else DSSColors.dividerStrong()
        background = DrawableFactory.rounded(context, DSSColors.background(), 10f, border, 1f)
    }
}
