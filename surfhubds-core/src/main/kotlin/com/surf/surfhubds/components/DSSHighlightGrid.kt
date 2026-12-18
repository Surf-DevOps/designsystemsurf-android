package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Space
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
 * Blocos curtos de destaque lado a lado (Figma do Plano Família): título forte na cor da marca e
 * uma legenda ("70GB / em cada linha", "até 48% / de desconto"). Os blocos de uma linha têm a
 * mesma altura; sobra de coluna fica vazia.
 */
class DSSHighlightGrid @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Item(val title: CharSequence, val caption: CharSequence)

    private var items: List<Item> = emptyList()
    private var columns = 2
    private var centered = false

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(items: List<Item>, columns: Int = 2, centered: Boolean = false) {
        this.items = items
        this.columns = columns.coerceAtLeast(1)
        this.centered = centered
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        val gap = 8f.dpToPx(ctx)
        items.chunked(columns).forEachIndexed { index, line ->
            val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
            repeat(columns) { i ->
                val view = line.getOrNull(i)?.let(::tile) ?: Space(ctx)
                row.addView(view, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) marginStart = gap })
            }
            addView(row, matchWidthParams().apply { if (index > 0) topMargin = gap })
        }
    }

    private fun tile(item: Item): View {
        val ctx = context
        val align = if (centered) Gravity.CENTER else Gravity.START
        return LinearLayout(ctx).apply {
            orientation = VERTICAL
            gravity = if (centered) Gravity.CENTER else Gravity.CENTER_VERTICAL
            minimumHeight = 58f.dpToPx(ctx)
            background = DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 10f)
            val h = (if (centered) 6f else 10f).dpToPx(ctx)
            val v = 8f.dpToPx(ctx)
            setPadding(h, v, h, v)
            addView(dssText(ctx, DSSWeight.BOLD, 15f, DSSOfferColors.strong()).apply {
                text = item.title
                gravity = align
            }, matchWidthParams())
            addView(dssText(ctx, DSSWeight.REGULAR, 11f, DSSColors.textSecondary()).apply {
                text = item.caption
                gravity = align
            }, matchWidthParams().apply { topMargin = 3f.dpToPx(ctx) })
            contentDescription = "${item.title} ${item.caption}"
        }
    }
}
