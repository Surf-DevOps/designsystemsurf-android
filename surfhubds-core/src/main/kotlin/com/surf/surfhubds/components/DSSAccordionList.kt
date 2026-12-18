package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.surf.surfhubds.R
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.weightParams

/**
 * Perguntas e respostas sem caixa, separadas por uma linha fina, com seta (Figma "Dúvidas
 * frequentes" do Plano Família). A pergunta inteira abre e fecha a resposta. Para o card com borda
 * e "+", use [DSSExpandableListView].
 */
class DSSAccordionList @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Item(val question: CharSequence, val answer: CharSequence)

    private var items: List<Item> = emptyList()
    private val expanded = mutableSetOf<Int>()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    /** [expandedIndex]: pergunta que já começa aberta. */
    fun configure(items: List<Item>, expandedIndex: Int? = null) {
        this.items = items
        expanded.clear()
        expandedIndex?.let(expanded::add)
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        items.forEachIndexed { index, item ->
            val answer = dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textSecondary()).apply {
                text = item.answer
                setLineSpacing(0f, 1.15f)
            }
            val chevron = ImageView(ctx).apply {
                setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_chevron_down))
                setColorFilter(DSSOfferColors.strong())
            }
            fun render() {
                val open = index in expanded
                answer.visibility = if (open) VISIBLE else GONE
                chevron.rotation = if (open) 180f else 0f
            }
            val question = LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = 48f.dpToPx(ctx)
                isClickable = true
                isFocusable = true
                addView(dssText(ctx, DSSWeight.REGULAR, 14f, DSSColors.textPrimary()).apply { text = item.question }, weightParams())
                val size = 20f.dpToPx(ctx)
                addView(chevron, LayoutParams(size, size).apply { marginStart = 12f.dpToPx(ctx) })
                setOnClickListener {
                    if (!expanded.remove(index)) expanded += index
                    render()
                }
            }
            render()
            addView(question, matchWidthParams())
            addView(answer, matchWidthParams().apply { bottomMargin = 14f.dpToPx(ctx) })
            if (index < items.lastIndex) {
                addView(
                    View(ctx).apply { setBackgroundColor(DSSColors.dividerStrong()) },
                    LayoutParams(LayoutParams.MATCH_PARENT, 1f.dpToPx(ctx).coerceAtLeast(1)),
                )
            }
        }
    }
}
