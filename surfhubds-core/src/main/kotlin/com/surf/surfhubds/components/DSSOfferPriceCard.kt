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
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams

/**
 * Preço da oferta: "R$ 67,50 /linha", "Total R$ 269,99/mês" e o selo "Economia de R$ 209,97/mês".
 * Figma: preço e unidade Bold 13 na mesma linha, total Regular 12, padding 9×14 e o selo Bold 11
 * alinhado à direita.
 */
class DSSOfferPriceCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    private val priceLabel = dssText(context, DSSWeight.BOLD, 13f, DSSColors.primary(), maxLines = 1)
    private val unitLabel = dssText(context, DSSWeight.BOLD, 13f, DSSColors.primary(), maxLines = 1)
    private val totalLabel = dssText(context, DSSWeight.REGULAR, 12f, DSSColors.textSecondary(), maxLines = 1)
    private val savingLabel = dssText(context, DSSWeight.BOLD, 11f, DSSColors.textPrimary())

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val h = 14f.dpToPx(context)
        val v = 9f.dpToPx(context)
        setPadding(h, v, h, v)
        val price = LinearLayout(context).apply {
            orientation = HORIZONTAL
            isBaselineAligned = true
            addView(priceLabel, wrapParams())
            addView(unitLabel, wrapParams().apply { marginStart = 4f.dpToPx(context) })
        }
        val left = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(price, wrapParams())
            addView(totalLabel, wrapParams().apply { topMargin = 1f.dpToPx(context) })
        }
        savingLabel.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        savingLabel.minHeight = 38f.dpToPx(context)
        val sh = 17f.dpToPx(context)
        val sv = 6f.dpToPx(context)
        savingLabel.setPadding(sh, sv, sh, sv)
        addView(left, weightParams())
        addView(savingLabel, wrapParams().apply { marginStart = 8f.dpToPx(context) })
        refresh()
        setupThemeObserver()
    }

    /** [saving] nulo esconde o selo (ex.: uma linha só, sem desconto). */
    fun configure(price: CharSequence, unit: CharSequence, total: CharSequence, saving: CharSequence?) {
        priceLabel.text = price
        unitLabel.text = unit
        totalLabel.text = total
        savingLabel.text = saving
        savingLabel.visibility = if (saving == null) GONE else VISIBLE
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        background = DrawableFactory.rounded(context, DSSColors.cardBackground(), 10f)
        priceLabel.setTextColor(DSSOfferColors.strong())
        unitLabel.setTextColor(DSSOfferColors.strong())
        totalLabel.setTextColor(DSSColors.textSecondary())
        savingLabel.setTextColor(DSSOfferColors.strong())
        savingLabel.background = DrawableFactory.rounded(context, DSSOfferColors.accentSoft(), 8f)
    }
}
