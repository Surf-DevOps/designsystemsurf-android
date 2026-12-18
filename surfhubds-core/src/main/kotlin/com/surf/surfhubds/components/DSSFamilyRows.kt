package com.surf.surfhubds.components

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageView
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

/** Cartão da renovação (Figma "Minha família"): bandeira, "Mastercard •••• 4821", detalhe e o link "Alterar". */
class DSSPaymentCardRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: String,
        val subtitle: String? = null,
        /** Nulo: sem link. */
        val action: String? = null,
        val icon: Drawable? = null,
        /** Cobrança recusada: borda e detalhe na cor de erro. */
        val isError: Boolean = false,
    )

    var onAction: (() -> Unit)? = null
    private var model: Model? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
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
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 12f, if (model.isError) DSSColors.error() else DSSColors.dividerStrong(), 1f)
        val tile = ImageView(ctx).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            val pad = 6f.dpToPx(ctx)
            setPadding(pad, pad, pad, pad)
            background = DrawableFactory.rounded(ctx, DSSOfferColors.primarySoft(), 6f)
            if (model.icon != null) {
                setImageDrawable(model.icon)
            } else {
                setImageResource(R.drawable.dss_creditcard)
                setColorFilter(DSSOfferColors.strong())
            }
        }
        addView(tile, LayoutParams(44f.dpToPx(ctx), 30f.dpToPx(ctx)))
        addView(
            LinearLayout(ctx).apply {
                orientation = VERTICAL
                addView(dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSColors.textPrimary(), maxLines = 1).apply { text = model.title }, wrapParams())
                model.subtitle?.let {
                    val color = if (model.isError) DSSColors.error() else DSSColors.textSecondary()
                    addView(dssText(ctx, DSSWeight.REGULAR, 12f, color).apply { text = it }, wrapParams().apply { topMargin = 3f.dpToPx(ctx) })
                }
            },
            weightParams().apply { marginStart = 12f.dpToPx(ctx) },
        )
        model.action?.let { action ->
            addView(
                dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSOfferColors.strong()).apply {
                    text = action
                    paint.isUnderlineText = true
                    val p = 8f.dpToPx(ctx)
                    setPadding(p, p, 0, p)
                    setOnClickListener { onAction?.invoke() }
                },
                wrapParams(),
            )
        }
    }
}

/** Atalho em caixa cinza com ícone, título e seta ("Histórico de cobranças"). */
class DSSLinkRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    var onTap: (() -> Unit)? = null
    private var title: String = ""
    private var icon: Int = R.drawable.dss_ic_receipt

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val p = 14f.dpToPx(context)
        setPadding(p, p, p, p)
        setOnClickListener { onTap?.invoke() }
        setupThemeObserver()
    }

    fun configure(title: String, @androidx.annotation.DrawableRes icon: Int = R.drawable.dss_ic_receipt) {
        this.title = title
        this.icon = icon
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        background = DrawableFactory.rippleOver(
            DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 12f),
            ColorUtils.setAlphaComponent(DSSColors.textPrimary(), 24),
        )
        val size = 20f.dpToPx(ctx)
        addView(DSSFamilyAvatar.icon(ctx, icon, DSSOfferColors.strong()), LayoutParams(size, size))
        addView(dssText(ctx, DSSWeight.MEDIUM, 14f, DSSColors.textPrimary()).apply { text = title }, weightParams().apply { marginStart = 12f.dpToPx(ctx) })
        addView(DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_chevron_right, DSSOfferColors.strong()), LayoutParams(size, size))
    }
}

/** Integrantes da família em uma caixa só; tocar na linha (ou no "⋮") abre as ações de quem não é o titular. */
class DSSFamilyMemberList @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Member(
        val name: String,
        /** "(21) 9 6262-2020 · até 70GB". */
        val detail: String? = null,
        val badge: String? = null,
        val highlighted: Boolean = false,
        /** Nulo mostra o ícone de pessoa. */
        val avatarName: String? = null,
        /** Com ações: mostra o "⋮" e responde ao toque. */
        val hasActions: Boolean = false,
    )

    var onMemberTap: ((index: Int) -> Unit)? = null
    /** Descrição do "⋮" para leitores de tela. */
    var actionsDescription: String? = null
    private var members: List<Member> = emptyList()

    init {
        orientation = VERTICAL
        setupThemeObserver()
    }

    fun configure(members: List<Member>) {
        this.members = members
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 14f, DSSColors.dividerStrong(), 1f)
        members.forEachIndexed { index, member ->
            if (index > 0) {
                addView(View(ctx).apply { setBackgroundColor(DSSColors.dividerStrong()) }, LayoutParams(LayoutParams.MATCH_PARENT, 1f.dpToPx(ctx)))
            }
            addView(row(member, index), matchWidthParams())
        }
    }

    private fun row(member: Member, index: Int): View {
        val ctx = context
        val size = 38f.dpToPx(ctx)
        val h = 14f.dpToPx(ctx)
        val v = 12f.dpToPx(ctx)
        return LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(h, v, h, v)
            addView(DSSFamilyAvatar.create(ctx, member.avatarName, 38f, member.highlighted), LayoutParams(size, size))
            addView(
                LinearLayout(ctx).apply {
                    orientation = VERTICAL
                    addView(
                        LinearLayout(ctx).apply {
                            orientation = HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            addView(dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSColors.textPrimary(), maxLines = 1).apply { text = member.name }, wrapParams())
                            member.badge?.let { addView(DSSFamilyPills.badge(ctx, it), wrapParams().apply { marginStart = 6f.dpToPx(ctx) }) }
                        },
                        wrapParams(),
                    )
                    member.detail?.let {
                        addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = it }, wrapParams().apply { topMargin = 3f.dpToPx(ctx) })
                    }
                },
                weightParams().apply { marginStart = 12f.dpToPx(ctx) },
            )
            if (member.hasActions) {
                addView(
                    DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_more, DSSOfferColors.strong()).apply { contentDescription = actionsDescription },
                    LayoutParams(24f.dpToPx(ctx), 24f.dpToPx(ctx)),
                )
                setOnClickListener { onMemberTap?.invoke(index) }
            }
        }
    }
}

/** "Adicionar integrante / 2 vagas com desconto", com a borda tracejada do Figma. */
class DSSAddMemberButton @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    var onTap: (() -> Unit)? = null
    private var title: String = ""
    private var subtitle: String? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val p = 14f.dpToPx(context)
        setPadding(p, p, p, p)
        setOnClickListener { onTap?.invoke() }
        setupThemeObserver()
    }

    fun configure(title: String, subtitle: String? = null) {
        this.title = title
        this.subtitle = subtitle
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        background = GradientDrawable().apply {
            cornerRadius = 14f.dpToPx(ctx).toFloat()
            setColor(ColorUtils.setAlphaComponent(DSSOfferColors.accent(), 0x14))
            setStroke(1.5f.dpToPx(ctx).coerceAtLeast(2), DSSOfferColors.accent(), 6f.dpToPx(ctx).toFloat(), 4f.dpToPx(ctx).toFloat())
        }
        val size = 32f.dpToPx(ctx)
        val fill = DSSOfferColors.strong()
        addView(
            DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_plus, DSSColors.contrastOn(fill), 7f.dpToPx(ctx)).apply {
                background = DrawableFactory.rounded(ctx, fill, 16f)
            },
            LayoutParams(size, size),
        )
        addView(
            LinearLayout(ctx).apply {
                orientation = VERTICAL
                addView(dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSOfferColors.strong()).apply { text = title }, wrapParams())
                subtitle?.let { addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textPrimary()).apply { text = it }, wrapParams().apply { topMargin = 2f.dpToPx(ctx) }) }
            },
            weightParams().apply { marginStart = 12f.dpToPx(ctx) },
        )
    }
}

/** Selos pequenos das telas da Família ("TITULAR"). */
internal object DSSFamilyPills {
    fun badge(context: Context, value: String) = DSSOfferColors.accent().let { fill ->
        dssText(context, DSSWeight.BOLD, 9f, DSSColors.contrastOn(fill), maxLines = 1).apply {
            text = value
            background = DrawableFactory.rounded(context, fill, 4f)
            val h = 6f.dpToPx(context)
            val v = 3f.dpToPx(context)
            setPadding(h, v, h, v)
        }
    }
}
