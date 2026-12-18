package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.widget.LinearLayout
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText

/** Contador "− 4 +" em pílula com borda. Nos limites o botão fica apagado e não responde. */
class DSSQuantityStepper @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    var onChange: ((Int) -> Unit)? = null

    var value: Int = 1
        private set
    private var range = 1..1

    private val minus = dssText(context, DSSWeight.MEDIUM, 18f, DSSColors.textPrimary(), maxLines = 1)
    private val label = dssText(context, DSSWeight.BOLD, 18f, DSSColors.textPrimary(), maxLines = 1)
    private val plus = dssText(context, DSSWeight.MEDIUM, 18f, DSSColors.textPrimary(), maxLines = 1)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = 4f.dpToPx(context)
        setPadding(pad, pad, pad, pad)
        val size = 36f.dpToPx(context)
        minus.text = "−"
        plus.text = "+"
        listOf(minus, label, plus).forEach { it.gravity = Gravity.CENTER }
        addView(minus, LayoutParams(size, size))
        addView(label, LayoutParams(40f.dpToPx(context), size))
        addView(plus, LayoutParams(size, size))
        minus.setOnClickListener { step(-1) }
        plus.setOnClickListener { step(1) }
        refresh()
        setupThemeObserver()
    }

    fun configure(value: Int, range: IntRange, decreaseDescription: String = "Diminuir", increaseDescription: String = "Aumentar") {
        this.range = range
        this.value = value.coerceIn(range)
        minus.contentDescription = decreaseDescription
        plus.contentDescription = increaseDescription
        refresh()
    }

    private fun step(delta: Int) {
        val next = (value + delta).coerceIn(range)
        if (next == value) return
        value = next
        refresh()
        onChange?.invoke(next)
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        val ctx = context
        val strong = DSSOfferColors.strong()
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 22f, strong, 1.5f)
        label.text = value.toString()
        label.setTextColor(strong)
        minus.background = DrawableFactory.rounded(ctx, DSSOfferColors.primarySoft(), 18f)
        minus.setTextColor(strong)
        plus.background = DrawableFactory.rounded(ctx, strong, 18f)
        plus.setTextColor(DSSColors.contrastOn(strong))
        minus.isEnabled = value > range.first
        plus.isEnabled = value < range.last
        minus.alpha = if (minus.isEnabled) 1f else 0.35f
        plus.alpha = if (plus.isEnabled) 1f else 0.35f
    }
}
