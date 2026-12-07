package com.surf.surfhubds.components

import android.content.Context
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.util.AttributeSet
import android.util.TypedValue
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
 * "Grupo selecionado" da programada em grupo (Figma `grupo para programada`): nome do grupo
 * na cor primária, "4 integrantes" discreto e o valor à direita com os centavos menores
 * ("R$300,00"). [isSelected] troca a borda neutra pela primária (variante selecionada).
 */
class DSSGroupSummaryCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val name: CharSequence,
        val info: CharSequence? = null,
        /** Valor já formatado ("R$ 300,00"). A parte depois da vírgula sai menor. */
        val value: CharSequence? = null,
    )

    private val nameLabel = dssText(context, DSSWeight.BOLD, 16f, DSSColors.primary(), maxLines = 1)
    private val infoLabel = dssText(context, DSSWeight.REGULAR, 11f, DSSColors.textSecondary(), maxLines = 1)
    private val valueLabel = dssText(context, DSSWeight.BOLD, 16f, DSSColors.textPrimary(), maxLines = 1)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val ctx = context
        minimumHeight = 58f.dpToPx(ctx)
        setPadding(20f.dpToPx(ctx), 14f.dpToPx(ctx), 20f.dpToPx(ctx), 14f.dpToPx(ctx))
        val left = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(nameLabel, wrapParams())
            addView(infoLabel, wrapParams().apply { marginStart = 6f.dpToPx(ctx) })
        }
        addView(left, weightParams())
        addView(valueLabel, wrapParams().apply { marginStart = 12f.dpToPx(ctx) })
        refresh()
        setupThemeObserver()
    }

    fun configure(model: Model) {
        nameLabel.text = model.name
        infoLabel.text = model.info
        infoLabel.visibility = if (model.info.isNullOrEmpty()) GONE else VISIBLE
        valueLabel.text = model.value?.let(::smallCents)
        valueLabel.visibility = if (model.value == null) GONE else VISIBLE
        contentDescription = listOfNotNull(model.name, model.info, model.value).joinToString(", ")
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        // O construtor da View pode chamar antes dos campos existirem.
        @Suppress("SENSELESS_COMPARISON")
        if (nameLabel != null) refresh()
    }

    override fun applyTheme(theme: Theme) { refresh() }

    /** "R$ 300,00" → os centavos (",00") em 11sp, como no Figma. */
    private fun smallCents(value: CharSequence): CharSequence {
        val comma = value.lastIndexOf(',')
        if (comma < 0) return value
        val small = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics).toInt()
        return SpannableStringBuilder(value).apply {
            setSpan(AbsoluteSizeSpan(small), comma, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun refresh() {
        background = DrawableFactory.rounded(
            context,
            DSSColors.background(),
            6f,
            strokeColor = if (isSelected) DSSColors.primary() else DSSColors.borderSubtle(),
            strokeWidthDp = if (isSelected) 2f else 1f,
        )
        nameLabel.setTextColor(DSSColors.primary())
        infoLabel.setTextColor(DSSColors.textSecondary())
        valueLabel.setTextColor(DSSColors.textSecondary())
    }
}
