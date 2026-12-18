package com.surf.surfhubds.components

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.surf.surfhubds.R
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssInitial
import com.surf.surfhubds.util.dssText

/** Avatar das telas da Família: cheio na cor da marca para quem está logado, suave para os demais. */
internal object DSSFamilyAvatar {

    enum class Badge { CROWN, REMOVE }

    /** [name] nulo (só o número é conhecido) mostra o ícone de pessoa. */
    fun create(context: Context, name: String?, sizeDp: Float, highlighted: Boolean = false, badge: Badge? = null): FrameLayout {
        val size = sizeDp.dpToPx(context)
        val page = ColorUtils.setAlphaComponent(DSSColors.background(), 0xFF)
        val fill = if (highlighted) DSSOfferColors.strong() else ColorUtils.compositeColors(DSSOfferColors.accentSoft(), page)
        val onFill = if (highlighted) DSSColors.contrastOn(fill) else DSSOfferColors.strong()
        val circle: View = if (name != null) {
            dssText(context, DSSWeight.BOLD, sizeDp * 0.38f, onFill, maxLines = 1).apply {
                text = name.dssInitial()
                gravity = Gravity.CENTER
            }
        } else {
            icon(context, R.drawable.dss_ic_person, onFill, (sizeDp * 0.24f).dpToPx(context))
        }
        circle.background = DrawableFactory.rounded(context, fill, sizeDp / 2f)
        return FrameLayout(context).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            clipChildren = false
            addView(circle, FrameLayout.LayoutParams(size, size))
            badge?.let {
                val badgeSize = (sizeDp * 0.42f).dpToPx(context)
                val top = it == Badge.CROWN
                val tint = if (top) DSSOfferColors.accent(on = page) else DSSColors.contrastOn(DSSColors.error())
                val view = icon(context, if (top) R.drawable.dss_ic_crown else R.drawable.dss_ic_minus, tint, badgeSize / 5)
                view.background = DrawableFactory.rounded(context, if (top) page else DSSColors.error(), sizeDp, page, 2f)
                addView(view, FrameLayout.LayoutParams(badgeSize, badgeSize, Gravity.END or if (top) Gravity.TOP else Gravity.BOTTOM))
            }
        }
    }

    fun icon(context: Context, @DrawableRes res: Int, tint: Int, padding: Int = 0): ImageView = ImageView(context).apply {
        setImageDrawable(ContextCompat.getDrawable(context, res)?.mutate())
        setColorFilter(tint)
        setPadding(padding, padding, padding, padding)
    }
}
