package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.styleText
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams

/**
 * Comprovante em seções (Figma "CONFIRMAÇÃO PROGRAMADA DO GRUPO"): cada seção tem um rótulo
 * discreto ("Grupo", "Valor", "Pagamento"), linhas com texto à esquerda e valor à direita e uma
 * legenda opcional ("Próxima recarga 25/10/2023"), separadas por uma linha fina.
 *
 * O valor pode ser comum, uma ação na cor primária ("Ver contatos", com [Row.onTap]) ou um
 * status de sucesso ("Ativa").
 */
class DSSReceiptView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    enum class ValueStyle { DEFAULT, ACTION, SUCCESS }

    data class Row(
        val text: CharSequence,
        val value: CharSequence? = null,
        val valueStyle: ValueStyle = ValueStyle.DEFAULT,
        val onTap: (() -> Unit)? = null,
    )

    data class Section(
        val title: CharSequence,
        val rows: List<Row>,
        val caption: CharSequence? = null,
    )

    private var sections: List<Section> = emptyList()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(sections: List<Section>) {
        this.sections = sections
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        sections.forEach { section ->
            addView(
                dssText(ctx, DSSWeight.REGULAR, 14f, DSSColors.textSecondary()).apply { text = section.title },
                matchWidthParams().apply { topMargin = 16f.dpToPx(ctx) },
            )
            section.rows.forEach { row -> addView(rowView(row), matchWidthParams().apply { topMargin = 12f.dpToPx(ctx) }) }
            section.caption?.let { caption ->
                addView(
                    dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = caption },
                    matchWidthParams().apply { topMargin = 12f.dpToPx(ctx) },
                )
            }
            addView(
                View(ctx).apply { setBackgroundColor(DSSColors.divider()) },
                LayoutParams(LayoutParams.MATCH_PARENT, 1f.dpToPx(ctx).coerceAtLeast(1)).apply { topMargin = 14f.dpToPx(ctx) },
            )
        }
    }

    private fun rowView(row: Row): View {
        val ctx = context
        val textView = dssText(ctx, DSSWeight.REGULAR, 15f, DSSColors.textPrimary()).apply { text = row.text }
        val valueView = TextView(ctx).apply {
            includeFontPadding = false
            gravity = Gravity.END
            text = row.value
            val (weight, color) = when (row.valueStyle) {
                ValueStyle.DEFAULT -> DSSWeight.REGULAR to DSSColors.textSecondary()
                ValueStyle.ACTION -> DSSWeight.REGULAR to DSSColors.primary()
                ValueStyle.SUCCESS -> DSSWeight.REGULAR to DSSColors.success()
            }
            styleText(weight, 15f, color)
            visibility = if (row.value == null) GONE else VISIBLE
        }
        return LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(textView, weightParams())
            addView(valueView, wrapParams().apply { marginStart = 12f.dpToPx(ctx) })
            row.onTap?.let { tap ->
                // A linha toda responde ao toque, não só o texto da ação.
                isClickable = true
                setOnClickListener { tap() }
                contentDescription = listOfNotNull(row.text, row.value).joinToString(", ")
            }
        }
    }
}
