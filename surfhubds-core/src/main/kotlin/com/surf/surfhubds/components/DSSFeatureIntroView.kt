package com.surf.surfhubds.components

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.widget.NestedScrollView
import androidx.core.content.ContextCompat
import com.surf.surfhubds.R
import com.surf.surfhubds.font.DSSFont
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams

/**
 * Tela de apresentação de uma funcionalidade (Figma "Combo recarga_apresentação", 360×800):
 * - "fechar" (X em círculo, 28dp) no canto superior direito, a 20dp da borda;
 * - coluna de 298dp centralizada começando em y=140: título SemiBold 28 na cor `primary`,
 *   texto Regular 14 (5dp abaixo), ilustração 298×309 e botão pílula de 45dp, com 40dp
 *   entre os três blocos.
 * O conteúdo rola em telas baixas. Ocupa a tela toda (use match_parent).
 *
 * Sem [Model.illustration] usa a ilustração genérica de grupo do DS ([R.drawable.dss_ill_group]),
 * tingida com a cor `primary`. Uma imagem própria da brand é mostrada como veio, sem tint.
 */
class DSSFeatureIntroView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: CharSequence,
        val message: CharSequence,
        val primaryTitle: String,
        /** Imagem da brand; nulo usa a ilustração do DS tingida. */
        val illustration: Drawable? = null,
        val closeDescription: String = "Fechar",
    )

    var onClose: (() -> Unit)? = null
    var onPrimary: (() -> Unit)? = null

    private val closeButton = ImageView(context)
    private val titleLabel = dssText(context, DSSWeight.SEMIBOLD, 28f, DSSColors.primary())
    private val messageLabel = dssText(context, DSSWeight.REGULAR, 14f, DSSColors.textPrimary())
    private val illustrationView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val primaryButton = DSSPrincipalButton(context).apply {
        applyPillStyle(heightDp = 45f, textSizeSp = 16f)
        typeface = DSSFont.medium(context, 16f).typeface
    }
    private var usesDefaultIllustration = true

    init {
        val ctx = context
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val side = 31f.dpToPx(ctx)
            setPadding(side, 140f.dpToPx(ctx), side, 32f.dpToPx(ctx))
        }
        titleLabel.setLineSpacing(0f, 1.15f)
        messageLabel.setLineSpacing(0f, 1.22f)
        column.addView(titleLabel, matchWidthParams())
        column.addView(messageLabel, matchWidthParams().apply { topMargin = 5f.dpToPx(ctx) })
        column.addView(illustrationView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 309f.dpToPx(ctx)).apply {
            topMargin = 40f.dpToPx(ctx)
        })
        column.addView(primaryButton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 45f.dpToPx(ctx)).apply {
            topMargin = 40f.dpToPx(ctx)
        })
        primaryButton.onTap = { onPrimary?.invoke() }

        val scroll = NestedScrollView(ctx).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(column, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // Ícone de 28dp com área de toque de 44dp: o recuo compensa a margem extra.
        val touch = 44f.dpToPx(ctx)
        val inset = 8f.dpToPx(ctx)
        closeButton.setPadding(inset, inset, inset, inset)
        closeButton.setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_close_circle))
        closeButton.setOnClickListener { onClose?.invoke() }
        addView(closeButton, LayoutParams(touch, touch, Gravity.TOP or Gravity.END).apply {
            topMargin = 28f.dpToPx(ctx) - inset
            marginEnd = 20f.dpToPx(ctx) - inset
        })

        refresh()
        setupThemeObserver()
    }

    fun configure(model: Model) {
        titleLabel.text = model.title
        messageLabel.text = model.message
        primaryButton.text = model.primaryTitle
        closeButton.contentDescription = model.closeDescription
        usesDefaultIllustration = model.illustration == null
        illustrationView.setImageDrawable(
            model.illustration ?: ContextCompat.getDrawable(context, R.drawable.dss_ill_group),
        )
        refresh()
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        setBackgroundColor(DSSColors.background())
        titleLabel.setTextColor(DSSColors.primary())
        messageLabel.setTextColor(DSSColors.textPrimary())
        closeButton.imageTintList = ColorStateList.valueOf(DSSColors.textSecondary())
        if (usesDefaultIllustration) {
            illustrationView.imageTintList = ColorStateList.valueOf(DSSColors.primary())
            illustrationView.imageTintMode = PorterDuff.Mode.SRC_IN
        } else {
            illustrationView.imageTintList = null
        }
    }
}
