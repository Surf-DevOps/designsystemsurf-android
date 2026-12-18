package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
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

/** Lista de benefícios com check na cor da marca: título forte e detalhe opcional embaixo. */
class DSSCheckList @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Item(val title: CharSequence, val detail: CharSequence? = null)

    private var items: List<Item> = emptyList()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(items: List<Item>) {
        this.items = items
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        items.forEachIndexed { index, item ->
            val texts = LinearLayout(ctx).apply {
                orientation = VERTICAL
                // Figma: as duas linhas em Bold 13, coladas.
                addView(dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.textPrimary()).apply { text = item.title }, matchWidthParams())
                item.detail?.let { detail ->
                    addView(dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.textPrimary()).apply { text = detail }, matchWidthParams())
                }
            }
            val size = 12f.dpToPx(ctx)
            val check = ImageView(ctx).apply {
                setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_check))
                setColorFilter(DSSOfferColors.strong())
            }
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(check, LayoutParams(size, size))
                    addView(texts, weightParams().apply { marginStart = 15f.dpToPx(ctx) })
                },
                matchWidthParams().apply { if (index > 0) topMargin = 16f.dpToPx(ctx) },
            )
        }
    }
}
