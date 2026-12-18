package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import androidx.core.graphics.ColorUtils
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
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams

/** Cobrança no histórico da família: situação, data, cartão e valor; tocar mostra o valor de cada linha. */
class DSSChargeRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Line(val name: String, val value: String)

    data class Model(
        val title: String,
        val subtitle: String,
        val value: String,
        val isDeclined: Boolean = false,
        val lines: List<Line> = emptyList(),
    )

    private var model: Model? = null
    private var expanded = false

    init {
        orientation = VERTICAL
        val p = 14f.dpToPx(context)
        setPadding(p, p, p, p)
        setupThemeObserver()
    }

    fun configure(model: Model) {
        this.model = model
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        val model = model ?: return
        removeAllViews()
        val ctx = context
        val tone = if (model.isDeclined) DSSColors.error() else DSSColors.success()
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 12f, DSSColors.dividerStrong(), 1f)
        val size = 36f.dpToPx(ctx)
        val header = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                DSSFamilyAvatar.icon(ctx, if (model.isDeclined) R.drawable.dss_ic_close else R.drawable.dss_ic_check, tone, 10f.dpToPx(ctx)).apply {
                    background = DrawableFactory.rounded(ctx, ColorUtils.setAlphaComponent(tone, 26), 18f)
                },
                LayoutParams(size, size),
            )
            addView(
                LinearLayout(ctx).apply {
                    orientation = VERTICAL
                    addView(dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSColors.textPrimary()).apply { text = model.title }, wrapParams())
                    addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = model.subtitle }, wrapParams().apply { topMargin = 3f.dpToPx(ctx) })
                },
                weightParams().apply { marginStart = 12f.dpToPx(ctx) },
            )
            addView(dssText(ctx, DSSWeight.BOLD, 14f, if (model.isDeclined) DSSColors.textSecondary() else DSSColors.textPrimary(), maxLines = 1).apply { text = model.value }, wrapParams())
            if (model.lines.isNotEmpty()) {
                addView(
                    DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_chevron_down, DSSColors.textSecondary()).apply { rotation = if (expanded) 180f else 0f },
                    LayoutParams(20f.dpToPx(ctx), 20f.dpToPx(ctx)).apply { marginStart = 6f.dpToPx(ctx) },
                )
            }
        }
        addView(header, matchWidthParams())
        setOnClickListener(if (model.lines.isEmpty()) null else View.OnClickListener {
            expanded = !expanded
            rebuild()
        })
        isClickable = model.lines.isNotEmpty()
        if (!expanded) return
        model.lines.forEachIndexed { index, line ->
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textSecondary(), maxLines = 1).apply { text = line.name }, weightParams())
                    addView(dssText(ctx, DSSWeight.MEDIUM, 13f, DSSColors.textPrimary()).apply { text = line.value }, wrapParams())
                },
                matchWidthParams().apply { topMargin = (if (index == 0) 14f else 8f).dpToPx(ctx) },
            )
        }
    }
}
