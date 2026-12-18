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
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams

/** Card com borda e linhas "rótulo … valor" ("Início da vigência … 14/12/2026"), divididas por traço fino. */
class DSSKeyValueCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Row(val label: CharSequence, val value: CharSequence)

    private var rows: List<Row> = emptyList()

    init {
        orientation = VERTICAL
        val h = 14f.dpToPx(context)
        val v = 4f.dpToPx(context)
        setPadding(h, v, h, v)
        setupThemeObserver()
    }

    fun configure(rows: List<Row>) {
        this.rows = rows
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 10f, DSSColors.dividerStrong(), 1f)
        rows.forEachIndexed { index, row ->
            if (index > 0) {
                addView(
                    View(ctx).apply { setBackgroundColor(DSSColors.dividerStrong()) },
                    LayoutParams(LayoutParams.MATCH_PARENT, 1f.dpToPx(ctx).coerceAtLeast(1)),
                )
            }
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val v = 11f.dpToPx(ctx)
                    setPadding(0, v, 0, v)
                    addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textSecondary()).apply { text = row.label }, weightParams())
                    addView(
                        dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.textPrimary()).apply { text = row.value },
                        wrapParams().apply { marginStart = 12f.dpToPx(ctx) },
                    )
                    contentDescription = "${row.label}: ${row.value}"
                },
                matchWidthParams(),
            )
        }
    }
}
