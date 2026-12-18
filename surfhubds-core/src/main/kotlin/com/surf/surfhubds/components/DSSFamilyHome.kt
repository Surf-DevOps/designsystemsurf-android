package com.surf.surfhubds.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
import com.surf.surfhubds.util.dssBold
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams
import kotlin.math.cos
import kotlin.math.sin

/** Cabeçalho da Home da família: coroa, "Olá, Gustavo" e "Plano Família · (11) 9 0000-0000". */
class DSSFamilyHeader @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    private var title = ""
    private var subtitle = ""

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setupThemeObserver()
    }

    fun configure(title: String, subtitle: String) {
        this.title = title
        this.subtitle = subtitle
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        val on = DSSColors.textOnPrimary()
        val size = 44f.dpToPx(ctx)
        addView(
            DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_crown, DSSColors.contrastOn(on), 12f.dpToPx(ctx)).apply {
                background = DrawableFactory.rounded(ctx, on, 22f)
            },
            LayoutParams(size, size),
        )
        addView(
            LinearLayout(ctx).apply {
                orientation = VERTICAL
                addView(dssText(ctx, DSSWeight.BOLD, 18f, on, maxLines = 1).apply { text = title }, wrapParams())
                addView(dssText(ctx, DSSWeight.REGULAR, 13f, on).apply { text = subtitle }, wrapParams().apply { topMargin = 4f.dpToPx(ctx) })
            },
            weightParams().apply { marginStart = 12f.dpToPx(ctx) },
        )
    }
}

/** "Sua família" na Home: quem faz parte, em cards que rolam de lado, e "Gerenciar" para o titular. */
class DSSFamilyStrip @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Member(
        val name: String,
        /** "Titular" ou "•••• 2020". */
        val caption: String,
        val avatarName: String? = null,
        /** Quem está logado: card cheio. */
        val highlighted: Boolean = false,
        val isOwner: Boolean = false,
    )

    data class Model(
        val title: String,
        val members: List<Member>,
        /** Nulo: sem "Gerenciar" (visão do integrante). */
        val action: String? = null,
        /** Último card: "Adicionar" e "2 vagas"; nulo esconde. */
        val addTitle: String? = null,
        val addCaption: String? = null,
    )

    var onAction: (() -> Unit)? = null
    var onAdd: (() -> Unit)? = null
    var onMemberTap: ((index: Int) -> Unit)? = null
    private var model: Model? = null

    init {
        orientation = VERTICAL
        clipChildren = false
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
        val side = 16f.dpToPx(ctx)
        addView(
            LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(side, 0, side, 0)
                addView(dssText(ctx, DSSWeight.BOLD, 17f, DSSOfferColors.strong()).apply { text = model.title }, weightParams())
                model.action?.let { action ->
                    addView(
                        dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSOfferColors.strong()).apply {
                            text = action
                            val p = 8f.dpToPx(ctx)
                            setPadding(p, p, 0, p)
                            setOnClickListener { onAction?.invoke() }
                        },
                        wrapParams(),
                    )
                }
            },
            matchWidthParams(),
        )
        val row = LinearLayout(ctx).apply { orientation = HORIZONTAL }
        model.members.forEachIndexed { index, member ->
            row.addView(memberCard(member).apply { setOnClickListener { onMemberTap?.invoke(index) } }, cardParams(index > 0))
        }
        model.addTitle?.let { row.addView(addCard(it, model.addCaption), cardParams(model.members.isNotEmpty())) }
        addView(
            HorizontalScrollView(ctx).apply {
                isHorizontalScrollBarEnabled = false
                clipToPadding = false
                setPadding(side, 0, side, 0)
                addView(row)
            },
            matchWidthParams().apply { topMargin = 12f.dpToPx(ctx) },
        )
    }

    private fun cardParams(spaced: Boolean) = LayoutParams(94f.dpToPx(context), LayoutParams.MATCH_PARENT).apply {
        if (spaced) marginStart = 10f.dpToPx(context)
    }

    private fun memberCard(member: Member): View {
        val ctx = context
        val accent = DSSOfferColors.accent()
        val fill = if (member.highlighted) accent else ColorUtils.setAlphaComponent(accent, 0x1F)
        val text = if (member.highlighted) DSSColors.contrastOn(accent) else DSSOfferColors.strong()
        return column(DrawableFactory.rounded(ctx, fill, 14f)).apply {
            // Com o destaque da mesma cor do avatar, ele inverte para não sumir no card.
            val sameTone = member.highlighted && accent == DSSOfferColors.strong()
            val badge = DSSFamilyAvatar.Badge.CROWN.takeIf { member.isOwner }
            addView(DSSFamilyAvatar.create(ctx, member.avatarName, 46f, member.highlighted && !sameTone, badge), LayoutParams(46f.dpToPx(ctx), 46f.dpToPx(ctx)))
            if (sameTone) (getChildAt(0) as FrameLayout).getChildAt(0).background = DrawableFactory.rounded(ctx, DSSColors.background(), 23f)
            addView(label(member.name, DSSWeight.BOLD, 13f, text), labelParams(8f))
            addView(label(member.caption, DSSWeight.REGULAR, 11f, if (member.highlighted) text else DSSColors.textSecondary()), labelParams(3f))
        }
    }

    private fun addCard(title: String, caption: String?): View {
        val ctx = context
        val accent = DSSOfferColors.accent()
        val dashed = GradientDrawable().apply {
            cornerRadius = 14f.dpToPx(ctx).toFloat()
            setColor(ColorUtils.setAlphaComponent(accent, 0x0F))
            setStroke(1.5f.dpToPx(ctx).coerceAtLeast(2), accent, 6f.dpToPx(ctx).toFloat(), 4f.dpToPx(ctx).toFloat())
        }
        return column(dashed).apply {
            val fill = DSSOfferColors.strong()
            addView(
                DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_plus, DSSColors.contrastOn(fill), 12f.dpToPx(ctx)).apply { background = DrawableFactory.rounded(ctx, fill, 23f) },
                LayoutParams(46f.dpToPx(ctx), 46f.dpToPx(ctx)),
            )
            addView(label(title, DSSWeight.BOLD, 13f, DSSOfferColors.strong()), labelParams(8f))
            caption?.let { addView(label(it, DSSWeight.REGULAR, 11f, DSSColors.textSecondary()), labelParams(3f)) }
            setOnClickListener { onAdd?.invoke() }
        }
    }

    private fun column(background: Drawable) = LinearLayout(context).apply {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        this.background = background
        val h = 6f.dpToPx(context)
        val v = 12f.dpToPx(context)
        setPadding(h, v, h, v)
    }

    private fun label(value: String, weight: DSSWeight, size: Float, color: Int) =
        dssText(context, weight, size, color, maxLines = 1).apply {
            text = value
            gravity = Gravity.CENTER
        }

    private fun labelParams(topDp: Float) = matchWidthParams().apply { topMargin = topDp.dpToPx(context) }
}

/** "Consumo" da Home da família: rosca com o que resta e as legendas "Usado" e "Disponível". */
class DSSConsumptionDonutCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Model(
        val title: String,
        /** "Internet". */
        val label: String,
        val available: String,
        val total: String,
        /** "Usado: **10GB**" e "Disponível **25GB**". */
        val usedCaption: String,
        val availableCaption: String,
        /** Parte usada, de 0 a 1. */
        val usedFraction: Float,
        /** Link à direita do título (ex.: "Ver detalhes"); nulo esconde. O toque vai para [onAction]. */
        val action: String? = null,
    )

    private var model: Model? = null

    var onAction: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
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
        background = DrawableFactory.rounded(ctx, DSSColors.background(), 12f, DSSColors.divider(), 1f)
        addView(
            LinearLayout(ctx).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(dssText(ctx, DSSWeight.BOLD, 17f, DSSOfferColors.strong()).apply { text = model.title }, weightParams())
                model.action?.let { action ->
                    addView(
                        dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSOfferColors.strong(), maxLines = 1).apply {
                            text = "$action \u203A"
                            contentDescription = action
                            val p = 8f.dpToPx(ctx)
                            setPadding(p, p, 0, p)
                            setOnClickListener { onAction?.invoke() }
                        },
                        wrapParams(),
                    )
                }
            },
            matchWidthParams(),
        )
        val side = 190f.dpToPx(ctx)
        addView(
            FrameLayout(ctx).apply {
                addView(Ring(ctx, model.usedFraction), FrameLayout.LayoutParams(side, side))
                addView(
                    LinearLayout(ctx).apply {
                        orientation = VERTICAL
                        gravity = Gravity.CENTER_HORIZONTAL
                        addView(dssText(ctx, DSSWeight.SEMIBOLD, 16f, DSSOfferColors.strong()).apply { text = model.label }, wrapParams())
                        addView(
                            LinearLayout(ctx).apply {
                                orientation = HORIZONTAL
                                isBaselineAligned = true
                                addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textPrimary()).apply { text = model.available }, wrapParams())
                                addView(dssText(ctx, DSSWeight.REGULAR, 17f, DSSColors.textPrimary()).apply { text = " / ${model.total}" }, wrapParams())
                            },
                            wrapParams().apply { topMargin = 4f.dpToPx(ctx) },
                        )
                    },
                    FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
                )
            },
            wrapParams().apply { topMargin = 14f.dpToPx(ctx) },
        )
        addView(
            DSSAdaptiveRow(ctx).apply {
                gravity = Gravity.CENTER
                addView(legend(model.usedCaption, DSSOfferColors.accent(), DSSOfferColors.accentSoft()), wrapParams())
                addView(legend(model.availableCaption, DSSColors.dividerStrong(), DSSColors.cardBackground()), wrapParams().apply { marginStart = 8f.dpToPx(ctx) })
            },
            wrapParams().apply { topMargin = 16f.dpToPx(ctx) },
        )
    }

    private fun legend(value: String, dot: Int, fill: Int) = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = DrawableFactory.rounded(context, fill, 14f)
        setPadding(10f.dpToPx(context), 5f.dpToPx(context), 10f.dpToPx(context), 5f.dpToPx(context))
        val size = 12f.dpToPx(context)
        addView(View(context).apply { background = DrawableFactory.rounded(context, dot, 6f) }, LayoutParams(size, size))
        addView(dssText(context, DSSWeight.REGULAR, 13f, DSSColors.textPrimary(), maxLines = 1).apply { text = value.dssBold(context) }, wrapParams().apply { marginStart = 6f.dpToPx(context) })
    }

    /** Arco do que foi usado, com a bolinha na ponta. */
    private class Ring(context: Context, fraction: Float) : View(context) {
        private val fraction = fraction.coerceIn(0f, 1f)
        private val stroke = 18f.dpToPx(context).toFloat()
        private val oval = RectF()
        private val track = paint(DSSColors.divider())
        private val used = paint(DSSOfferColors.accent()).apply { strokeCap = Paint.Cap.ROUND }
        private val knob = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DSSColors.background() }

        private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = color
        }

        override fun onDraw(canvas: Canvas) {
            val half = stroke / 2f
            oval.set(half, half, width - half, height - half)
            canvas.drawArc(oval, 0f, 360f, false, track)
            if (fraction <= 0f) return
            val sweep = 360f * fraction
            canvas.drawArc(oval, -90f, sweep, false, used)
            val angle = Math.toRadians((sweep - 90f).toDouble())
            val radius = width / 2f - half
            canvas.drawCircle(width / 2f + radius * cos(angle).toFloat(), height / 2f + radius * sin(angle).toFloat(), stroke * 0.36f, knob)
        }
    }
}

/** Atalhos da Home em quadrados com o nome embaixo. */
class DSSShortcutRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Shortcut(val title: String, val icon: Int, val action: () -> Unit)

    private var shortcuts: List<Shortcut> = emptyList()

    init {
        orientation = HORIZONTAL
        setupThemeObserver()
    }

    fun configure(shortcuts: List<Shortcut>) {
        this.shortcuts = shortcuts
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        removeAllViews()
        val ctx = context
        shortcuts.forEach { shortcut ->
            val size = 54f.dpToPx(ctx)
            addView(
                LinearLayout(ctx).apply {
                    orientation = VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    addView(
                        DSSFamilyAvatar.icon(ctx, shortcut.icon, DSSOfferColors.strong(), 14f.dpToPx(ctx)).apply {
                            background = DrawableFactory.rounded(ctx, DSSColors.background(), 8f, DSSColors.divider(), 1f)
                        },
                        LayoutParams(size, size),
                    )
                    addView(
                        dssText(ctx, DSSWeight.MEDIUM, 12f, DSSColors.textPrimary()).apply {
                            text = shortcut.title
                            gravity = Gravity.CENTER
                        },
                        matchWidthParams().apply { topMargin = 8f.dpToPx(ctx) },
                    )
                    setOnClickListener { shortcut.action() }
                },
                weightParams(),
            )
        }
    }
}

/** "Ver consumo de": pílulas com avatar, uma por pessoa. */
class DSSPersonSelector @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : HorizontalScrollView(context, attrs, defStyleAttr), ThemeAware {

    data class Person(val name: String, val avatarName: String? = null)

    var onSelect: ((index: Int) -> Unit)? = null
    private var people: List<Person> = emptyList()
    private var selected = 0

    init {
        isHorizontalScrollBarEnabled = false
        clipToPadding = false
        setupThemeObserver()
    }

    fun configure(people: List<Person>, selected: Int) {
        this.people = people
        this.selected = selected
        rebuild()
    }

    override fun applyTheme(theme: Theme) { rebuild() }

    private fun rebuild() {
        val position = scrollX
        removeAllViews()
        val ctx = context
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        people.forEachIndexed { index, person ->
            val isSelected = index == selected
            val fill = if (isSelected) DSSOfferColors.accentSoft() else DSSColors.background()
            val border = if (isSelected) DSSOfferColors.accent() else DSSColors.dividerStrong()
            row.addView(
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = DrawableFactory.rounded(ctx, fill, 22f, border, if (isSelected) 1.5f else 1f)
                    val p = 5f.dpToPx(ctx)
                    setPadding(p, p, 12f.dpToPx(ctx), p)
                    val size = 30f.dpToPx(ctx)
                    addView(DSSFamilyAvatar.create(ctx, person.avatarName, 30f, isSelected), LinearLayout.LayoutParams(size, size))
                    addView(
                        dssText(ctx, if (isSelected) DSSWeight.BOLD else DSSWeight.REGULAR, 13f, DSSOfferColors.strong(), maxLines = 1).apply { text = person.name },
                        wrapParams().apply { marginStart = 8f.dpToPx(ctx) },
                    )
                    this.isSelected = isSelected
                    setOnClickListener {
                        if (index == this@DSSPersonSelector.selected) return@setOnClickListener
                        this@DSSPersonSelector.selected = index
                        rebuild()
                        onSelect?.invoke(index)
                    }
                },
                wrapParams().apply { if (index > 0) marginStart = 8f.dpToPx(ctx) },
            )
        }
        addView(row)
        post { scrollTo(position, 0) }
    }
}
