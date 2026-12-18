package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import com.google.android.material.chip.ChipGroup
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText

/**
 * Pílulas informativas em linha, quebrando quando não cabem ("50GB do plano", "+20GB bônus
 * portabilidade"). [Pill.highlighted] usa a cor de destaque da brand.
 */
class DSSPillRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : ChipGroup(context, attrs), ThemeAware {

    data class Pill(val text: CharSequence, val highlighted: Boolean = false)

    private var pills: List<Pill> = emptyList()

    init {
        chipSpacingHorizontal = 6f.dpToPx(context)
        chipSpacingVertical = 6f.dpToPx(context)
        setupThemeObserver()
    }

    fun configure(pills: List<Pill>) {
        this.pills = pills
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        val h = 10f.dpToPx(ctx)
        val v = 6f.dpToPx(ctx)
        pills.forEach { pill ->
            val color = if (pill.highlighted) DSSColors.textPrimary() else DSSOfferColors.strong()
            addView(
                dssText(ctx, DSSWeight.BOLD, 11f, color, maxLines = 1).apply {
                    text = pill.text
                    background = DrawableFactory.rounded(ctx, if (pill.highlighted) DSSOfferColors.accentSoft() else DSSOfferColors.primarySoft(), 13f)
                    setPadding(h, v, h, v)
                },
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
            )
        }
    }
}
