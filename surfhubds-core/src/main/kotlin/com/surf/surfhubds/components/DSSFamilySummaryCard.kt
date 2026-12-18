package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.surf.surfhubds.R
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssBold
import com.surf.surfhubds.util.dssInitial
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams

/**
 * Resumo da família na cor da marca (Figma "Sua família agora está conectada!"): quantas linhas e
 * o total por mês, o selo de economia e os integrantes com a franquia de cada um.
 */
class DSSFamilySummaryCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Member(
        val name: String,
        /** Nulo quando o nome já é o próprio número. */
        val phone: String? = null,
        /** Ex.: "até 70GB". */
        val data: String? = null,
        /** Ex.: "TITULAR"; nulo esconde. */
        val badge: String? = null,
        val highlighted: Boolean = false,
        /** Nome da inicial do avatar; nulo (só o número é conhecido) mostra o ícone de pessoa. */
        val avatarName: String? = null,
    )

    data class Model(
        /** "4 linhas por". */
        val caption: String,
        /** "R$ 269,99". */
        val price: String,
        /** "/mês". */
        val unit: String,
        /** "Economia de\nR$ 209,97/mês"; nulo esconde. */
        val saving: String? = null,
        val members: List<Member> = emptyList(),
        /** Selo com a coroa no topo: "OFERTA FAMÍLIA"; nulo esconde. */
        val badge: String? = null,
        /** Linha do rodapé, com `**` no que vai em negrito: "Próxima renovação em **03/12/2026**"; nulo esconde. */
        val footer: String? = null,
    )

    private var model: Model? = null

    init {
        orientation = VERTICAL
        // Figma: padding 18, cantos 10; valor "R$ 269,99 /mês" Bold 24; integrantes a cada 10dp.
        val p = 18f.dpToPx(context)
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
        val fill = DSSOfferColors.summaryFill()
        val onFill = DSSColors.contrastOn(fill)
        val soft = ColorUtils.setAlphaComponent(onFill, 0xCC)
        val accent = DSSOfferColors.accent(on = fill)
        background = DrawableFactory.rounded(ctx, fill, 10f)

        model.badge?.let { addView(crownPill(it, accent), wrapParams().apply { bottomMargin = 12f.dpToPx(ctx) }) }
        val price = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            addView(dssText(ctx, DSSWeight.BOLD, 24f, onFill, maxLines = 1).apply { text = "${model.price} ${model.unit}" }, wrapParams())
        }
        val left = LinearLayout(ctx).apply {
            orientation = VERTICAL
            addView(dssText(ctx, DSSWeight.REGULAR, 11f, soft).apply { text = model.caption }, wrapParams())
            addView(price, wrapParams().apply { topMargin = 2f.dpToPx(ctx) })
        }
        addView(
            LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(left, weightParams())
                model.saving?.let { saving ->
                    addView(
                        pill(saving, DSSWeight.BOLD, 11f, accent, radius = 8f).apply {
                            gravity = Gravity.CENTER
                            val h = 8f.dpToPx(ctx)
                            val v = 7f.dpToPx(ctx)
                            setPadding(h, v, h, v)
                        },
                        wrapParams().apply { marginStart = 8f.dpToPx(ctx) },
                    )
                }
            },
            matchWidthParams(),
        )
        model.footer?.let { footer ->
            addView(divider(onFill), dividerParams())
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    addView(DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_renew, accent), LayoutParams(18f.dpToPx(ctx), 18f.dpToPx(ctx)))
                    addView(dssText(ctx, DSSWeight.REGULAR, 13f, onFill).apply { text = footer.dssBold(ctx) }, weightParams().apply { marginStart = 8f.dpToPx(ctx) })
                },
                matchWidthParams().apply { topMargin = 10f.dpToPx(ctx) },
            )
        }
        if (model.members.isEmpty()) return
        addView(divider(onFill), dividerParams())
        model.members.forEach { addView(memberRow(it, fill, onFill, soft, accent), matchWidthParams().apply { topMargin = 10f.dpToPx(ctx) }) }
    }

    private fun divider(@ColorInt onFill: Int) = View(context).apply { setBackgroundColor(ColorUtils.setAlphaComponent(onFill, 0x2E)) }

    private fun dividerParams() = LayoutParams(LayoutParams.MATCH_PARENT, 1f.dpToPx(context).coerceAtLeast(1)).apply {
        topMargin = 14f.dpToPx(context)
        bottomMargin = 4f.dpToPx(context)
    }

    private fun crownPill(value: String, @ColorInt fill: Int) = pill(value, DSSWeight.BOLD, 10f, fill, radius = 12f).apply {
        val size = 11f.dpToPx(context)
        val crown = ContextCompat.getDrawable(context, R.drawable.dss_ic_crown)?.mutate()
        crown?.setTint(DSSColors.contrastOn(fill))
        crown?.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(crown, null, null, null)
        compoundDrawablePadding = 4f.dpToPx(context)
    }

    private fun memberRow(member: Member, @ColorInt fill: Int, @ColorInt onFill: Int, @ColorInt soft: Int, @ColorInt accent: Int): View {
        val ctx = context
        val size = 32f.dpToPx(ctx)
        val avatarFill = if (member.highlighted) accent else ColorUtils.blendARGB(fill, onFill, 0.85f)
        val initial = member.avatarName?.dssInitial()
        val avatar: View = if (initial != null) {
            dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.contrastOn(avatarFill), maxLines = 1).apply {
                text = initial
                gravity = Gravity.CENTER
            }
        } else {
            ImageView(ctx).apply {
                setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_person))
                setColorFilter(DSSColors.contrastOn(avatarFill))
                val pad = 7f.dpToPx(ctx)
                setPadding(pad, pad, pad, pad)
            }
        }
        avatar.background = DrawableFactory.rounded(ctx, avatarFill, 16f)
        avatar.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val nameRow = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(dssText(ctx, DSSWeight.BOLD, 13f, onFill, maxLines = 1).apply { text = member.name }, wrapParams())
            member.badge?.let { addView(pill(it, DSSWeight.BOLD, 9f, accent, radius = 4f), wrapParams().apply { marginStart = 6f.dpToPx(ctx) }) }
        }
        val texts = LinearLayout(ctx).apply {
            orientation = VERTICAL
            addView(nameRow, wrapParams())
            member.phone?.let { phone ->
                addView(
                    dssText(ctx, DSSWeight.REGULAR, 11f, soft, maxLines = 1).apply { text = phone },
                    wrapParams().apply { topMargin = 2f.dpToPx(ctx) },
                )
            }
        }
        return LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(avatar, LayoutParams(size, size))
            addView(texts, weightParams().apply { marginStart = 10f.dpToPx(ctx) })
            member.data?.let { data ->
                val pillFill = ColorUtils.blendARGB(fill, onFill, 0.14f)
                addView(pill(data, DSSWeight.BOLD, 10f, pillFill, radius = 10f), wrapParams().apply { marginStart = 8f.dpToPx(ctx) })
            }
        }
    }

    private fun pill(value: String, weight: DSSWeight, size: Float, @ColorInt fill: Int, radius: Float): TextView =
        dssText(context, weight, size, DSSColors.contrastOn(fill)).apply {
            text = value
            background = DrawableFactory.rounded(context, fill, radius)
            val h = 8f.dpToPx(context)
            val v = 4f.dpToPx(context)
            setPadding(h, v, h, v)
        }
}
