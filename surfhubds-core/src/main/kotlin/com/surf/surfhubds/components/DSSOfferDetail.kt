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
import com.surf.surfhubds.util.wrapParams

/** Resumo de "Minha oferta": plano e preço na primeira linha, selo e data na segunda. */
class DSSOfferSummaryCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: String,
        val subtitle: String? = null,
        val price: String? = null,
        /** "/mês". */
        val unit: String? = null,
        /** "por linha". */
        val priceNote: String? = null,
        /** "Início da vigência". */
        val dateLabel: String? = null,
        val date: String? = null,
    )

    private var model: Model? = null

    init {
        orientation = VERTICAL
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
        background = DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 14f)
        addView(
            DSSAdaptiveRow(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    LinearLayout(ctx).apply {
                        orientation = VERTICAL
                        addView(dssText(ctx, DSSWeight.BOLD, 20f, DSSColors.textPrimary()).apply { text = model.title }, wrapParams())
                        model.subtitle?.let { addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = it }, wrapParams().apply { topMargin = 2f.dpToPx(ctx) }) }
                    },
                    weightParams(),
                )
                model.price?.let { price ->
                    addView(
                        LinearLayout(ctx).apply {
                            orientation = VERTICAL
                            gravity = Gravity.END
                            addView(
                                LinearLayout(ctx).apply {
                                    orientation = HORIZONTAL
                                    addView(dssText(ctx, DSSWeight.BOLD, 20f, DSSColors.textPrimary(), maxLines = 1).apply { text = price }, wrapParams())
                                    model.unit?.let { addView(dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.textPrimary(), maxLines = 1).apply { text = it }, wrapParams()) }
                                },
                                wrapParams(),
                            )
                            model.priceNote?.let { addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = it }, wrapParams()) }
                        },
                        wrapParams().apply { marginStart = 12f.dpToPx(ctx) },
                    )
                }
            },
            matchWidthParams(),
        )
        val label = model.dateLabel ?: return
        val date = model.date ?: return
        addView(
            LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val fill = DSSOfferColors.accent()
                addView(
                    dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.contrastOn(fill)).apply {
                        text = label
                        background = DrawableFactory.rounded(ctx, fill, 12f)
                        val h = 14f.dpToPx(ctx)
                        val v = 4f.dpToPx(ctx)
                        setPadding(h, v, h, v)
                    },
                    wrapParams(),
                )
                addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textPrimary()).apply { text = date; gravity = Gravity.END }, weightParams().apply { marginStart = 12f.dpToPx(ctx) })
            },
            matchWidthParams().apply { topMargin = 14f.dpToPx(ctx) },
        )
    }
}

/** O que a oferta dá: "Oferta Família / até 70GB /mês / para cada integrante", benefícios e aplicativos. */
class DSSOfferDetailCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: String,
        /** "até", "70GB", "/mês" e "para cada integrante"; sem [amount], a linha não aparece. */
        val prefix: String = "",
        val amount: String? = null,
        val unit: String = "",
        val caption: String = "",
        val benefits: List<DSSCheckList.Item> = emptyList(),
        val appsTitle: String = "",
        val apps: List<DSSAppTileRow.App> = emptyList(),
    )

    private var model: Model? = null

    init {
        orientation = VERTICAL
        val p = 20f.dpToPx(context)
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
        val strong = DSSOfferColors.strong()
        background = DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 14f)
        addView(dssText(ctx, DSSWeight.BOLD, 22f, strong).apply { text = model.title }, matchWidthParams())
        model.amount?.let { amount ->
            addView(
                LinearLayout(ctx).apply {
                    orientation = HORIZONTAL
                    isBaselineAligned = true
                    val gap = 6f.dpToPx(ctx)
                    addView(dssText(ctx, DSSWeight.REGULAR, 18f, strong).apply { text = model.prefix }, wrapParams())
                    addView(dssText(ctx, DSSWeight.BOLD, 38f, strong, maxLines = 1).apply { text = amount }, wrapParams().apply { marginStart = gap })
                    addView(dssText(ctx, DSSWeight.REGULAR, 18f, strong).apply { text = model.unit }, wrapParams().apply { marginStart = gap })
                },
                matchWidthParams().apply { topMargin = 16f.dpToPx(ctx) },
            )
            addView(dssText(ctx, DSSWeight.REGULAR, 14f, strong).apply { text = model.caption }, matchWidthParams())
        }
        if (model.benefits.isNotEmpty()) {
            addView(DSSCheckList(ctx).apply { configure(model.benefits) }, matchWidthParams().apply { topMargin = 16f.dpToPx(ctx) })
        }
        if (model.apps.isNotEmpty()) {
            addView(dssText(ctx, DSSWeight.BOLD, 14f, DSSColors.textPrimary()).apply { text = model.appsTitle }, matchWidthParams().apply { topMargin = 18f.dpToPx(ctx) })
            addView(DSSAppTileRow(ctx).apply { configure(model.apps) }, matchWidthParams().apply { topMargin = 10f.dpToPx(ctx) })
        }
    }
}
