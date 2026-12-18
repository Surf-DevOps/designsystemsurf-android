package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.surf.surfhubds.R
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams

/** Apps da oferta em blocos ("Apps sem gastar internet"): ícone por URL e nome, três por linha. */
class DSSAppTileRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class App(val name: String, val imageUrl: String? = null)

    private var apps: List<App> = emptyList()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(apps: List<App>) {
        this.apps = apps
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        val gap = 8f.dpToPx(ctx)
        apps.chunked(COLUMNS).forEachIndexed { index, line ->
            val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
            repeat(COLUMNS) { i ->
                row.addView(
                    line.getOrNull(i)?.let(::tile) ?: View(ctx),
                    LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) marginStart = gap },
                )
            }
            addView(row, matchWidthParams().apply { if (index > 0) topMargin = gap })
        }
    }

    private fun tile(app: App): View {
        val ctx = context
        val size = 26f.dpToPx(ctx)
        val icon = ImageView(ctx)
        if (app.imageUrl.isNullOrBlank()) {
            icon.setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_globe))
            icon.setColorFilter(DSSOfferColors.strong())
        } else {
            Glide.with(ctx.applicationContext).load(app.imageUrl).circleCrop().into(icon)
        }
        return LinearLayout(ctx).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            minimumHeight = 64f.dpToPx(ctx)
            background = DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 10f)
            val p = 8f.dpToPx(ctx)
            setPadding(p / 2, p, p / 2, p)
            addView(icon, LayoutParams(size, size))
            addView(dssText(ctx, DSSWeight.REGULAR, 11f, DSSColors.textSecondary(), maxLines = 1).apply {
                text = app.name
                gravity = Gravity.CENTER
            }, matchWidthParams().apply { topMargin = 5f.dpToPx(ctx) })
        }
    }

    private companion object {
        const val COLUMNS = 3
    }
}
