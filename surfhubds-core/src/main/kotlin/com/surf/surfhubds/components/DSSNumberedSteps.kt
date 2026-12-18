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
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.weightParams

/** Passos numerados ("Como funciona"): círculo com o número, título forte e explicação. */
class DSSNumberedSteps @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Step(val title: CharSequence, val message: CharSequence)

    private var steps: List<Step> = emptyList()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(steps: List<Step>) {
        this.steps = steps
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        val strong = DSSOfferColors.strong()
        steps.forEachIndexed { index, step ->
            val size = 24f.dpToPx(ctx)
            val number = dssText(ctx, DSSWeight.BOLD, 12f, DSSColors.contrastOn(strong), maxLines = 1).apply {
                text = (index + 1).toString()
                gravity = Gravity.CENTER
                background = DrawableFactory.rounded(ctx, strong, 12f)
            }
            val texts = LinearLayout(ctx).apply {
                orientation = VERTICAL
                addView(dssText(ctx, DSSWeight.BOLD, 14f, strong).apply { text = step.title }, matchWidthParams())
                addView(
                    dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textSecondary()).apply {
                        text = step.message
                        setLineSpacing(0f, 1.15f)
                    },
                    matchWidthParams().apply { topMargin = 3f.dpToPx(ctx) },
                )
            }
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(number, LayoutParams(size, size))
                    addView(texts, weightParams().apply { marginStart = 14f.dpToPx(ctx) })
                },
                matchWidthParams().apply { if (index > 0) topMargin = 18f.dpToPx(ctx) },
            )
        }
    }
}
