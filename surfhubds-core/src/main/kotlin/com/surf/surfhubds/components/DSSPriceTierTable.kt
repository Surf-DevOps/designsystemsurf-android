package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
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
 * Tabela de preço por faixa ("Quanto maior a família, menor o valor"): cabeçalho cinza, uma linha
 * por faixa com a última coluna em destaque e a melhor faixa com fundo na cor de destaque.
 */
class DSSPriceTierTable @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    /** Três colunas, já formatadas. */
    data class Row(val label: String, val total: String, val unit: String, val highlighted: Boolean = false)

    private var header: Row? = null
    private var rows: List<Row> = emptyList()

    init {
        orientation = VERTICAL
        clipToOutline = true
        setupThemeObserver()
    }

    fun configure(header: Row, rows: List<Row>) {
        this.header = header
        this.rows = rows
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 10f, DSSColors.dividerStrong(), 1f)
        val border = 1f.dpToPx(ctx).coerceAtLeast(1)
        setPadding(border, border, border, border)
        header?.let { addView(rowView(it, isHeader = true), matchWidthParams()) }
        rows.forEach { row ->
            addView(View(ctx).apply { setBackgroundColor(DSSColors.dividerStrong()) }, LayoutParams(LayoutParams.MATCH_PARENT, border))
            addView(rowView(row, isHeader = false), matchWidthParams())
        }
    }

    private fun rowView(row: Row, isHeader: Boolean): View {
        val ctx = context
        val regular = if (isHeader) DSSColors.textSecondary() else DSSColors.textPrimary()
        fun cell(value: String, weight: DSSWeight, color: Int, align: Int) =
            dssText(ctx, weight, if (isHeader) 11f else 13f, color, maxLines = 1).apply {
                text = value
                gravity = align
            }
        return LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val h = 12f.dpToPx(ctx)
            val v = 9f.dpToPx(ctx)
            setPadding(h, v, h, v)
            if (isHeader) setBackgroundColor(DSSColors.cardBackground())
            if (row.highlighted) setBackgroundColor(DSSOfferColors.accentSoft())
            addView(cell(row.label, if (isHeader) DSSWeight.SEMIBOLD else DSSWeight.REGULAR, regular, Gravity.START), LayoutParams(0, LayoutParams.WRAP_CONTENT, 0.9f))
            addView(cell(row.total, if (isHeader) DSSWeight.SEMIBOLD else DSSWeight.REGULAR, regular, Gravity.START), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.1f))
            addView(cell(row.unit, if (isHeader) DSSWeight.SEMIBOLD else DSSWeight.BOLD, if (isHeader) regular else DSSOfferColors.strong(), Gravity.END), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            contentDescription = "${row.label}, ${row.total}, ${row.unit}"
        }
    }
}
