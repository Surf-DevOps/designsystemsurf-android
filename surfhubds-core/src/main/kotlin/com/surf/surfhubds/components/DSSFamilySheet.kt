package com.surf.surfhubds.components

import android.content.Context
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.graphics.ColorUtils
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.surf.surfhubds.R
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.util.DSSWeight
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.ImageLoader
import com.surf.surfhubds.util.dpToPx
import com.surf.surfhubds.util.dssBold
import com.surf.surfhubds.util.dssText
import com.surf.surfhubds.util.matchWidthParams
import com.surf.surfhubds.util.weightParams
import com.surf.surfhubds.util.wrapParams
import java.io.Serializable

/**
 * Bottom sheet da Família, montado por blocos na ordem em que aparecem (Figma: ações da linha,
 * "Nome na família", "Remover Lucas da família?", "Não conseguimos renovar", "Você agora faz parte
 * de uma família!"). Nos textos, o que está entre `**` sai em negrito.
 *
 * Como no [DSSGroupBottomSheet], a resposta volta por Fragment Result, para não se perder se a
 * Activity for recriada com o sheet aberto: registre [listen] sempre, não só ao abrir.
 */
class DSSFamilySheet : BottomSheetDialogFragment() {

    sealed interface Block : Serializable

    /** Avatar com nome e detalhe, sem caixa. */
    data class Person(val name: String, val detail: String? = null, val avatarName: String? = null, val badge: String? = null, val boxed: Boolean = false) : Block

    /** Avatar grande, com o sinal de remover. */
    data class RemoveAvatar(val avatarName: String?) : Block

    enum class AlertKind(val icon: Int) { CARD(R.drawable.dss_creditcard), INTERNET(R.drawable.dss_ic_wifi), GROUP(R.drawable.dss_ic_group) }

    data class Alert(val kind: AlertKind) : Block

    /** Imagem da brand ([imageName], pelo ImageLoader) e o selo com a coroa; sem a imagem, um ícone de grupo. */
    data class Illustration(val imageName: String, val pill: String? = null) : Block

    data class Title(val text: String, val centered: Boolean = false) : Block

    data class Text(val text: String, val centered: Boolean = false, val sizeSp: Float = 13f) : Block

    data class Fact(val label: String, val value: String) : Serializable

    /** Pares lado a lado ("Na família desde", "Valor da linha"). */
    data class Facts(val items: ArrayList<Fact>, val bordered: Boolean = false) : Block

    enum class ActionIcon(val icon: Int, val destructive: Boolean = false) {
        CONSUMPTION(R.drawable.dss_ic_chart),
        EDIT(R.drawable.dss_ic_edit),
        REMOVE(R.drawable.dss_ic_trash, true),
    }

    data class Action(val id: String, val icon: ActionIcon, val title: String, val subtitle: String? = null) : Block

    /** Campo de nome com contador; só um por sheet. O valor volta em [Result.input]. */
    data class NameInput(val label: String, val hint: String, val value: String, val helper: String, val maxLength: Int) : Block

    /** "Hoje · 4 linhas R$ 269,99" → "Depois · 3 linhas R$ 219,99". */
    data class ValueChange(
        val title: String,
        val caption: String? = null,
        val beforeLabel: String,
        val before: String,
        val beforeNote: String? = null,
        val afterLabel: String,
        val after: String,
        val afterNote: String? = null,
    ) : Block

    /** Quem é afetado: texto, avatares e nomes em uma caixa de destaque. Nome nulo mostra o ícone de pessoa. */
    data class People(val text: String, val avatarNames: ArrayList<String?>, val caption: String) : Block

    enum class FeatureIcon(val icon: Int?) { DATA(null), RENEW(R.drawable.dss_ic_renew) }

    /** Vantagem com ícone à esquerda. */
    data class Feature(val icon: FeatureIcon, val text: String) : Block

    enum class SecondaryStyle {
        /** Link sublinhado. */
        LINK,

        /** Botão com borda, separado do principal por "ou". */
        ALTERNATIVE,
    }

    data class Spec(
        val requestKey: String,
        val blocks: ArrayList<Block>,
        val primaryTitle: String? = null,
        val secondaryTitle: String? = null,
        val secondaryStyle: SecondaryStyle = SecondaryStyle.LINK,
        /** "ou", entre os dois botões. */
        val alternativeLabel: String = "ou",
        /** `false`: só fecha pelos botões. */
        val cancelable: Boolean = true,
    ) : Serializable

    enum class Event { PRIMARY, SECONDARY, ACTION }

    data class Result(val event: Event, val actionId: String?, val input: String?)

    private var inputField: DSSLabelTextField? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val ctx = requireContext()
        val spec = spec()
        isCancelable = spec.cancelable
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24f.dpToPx(ctx), 12f.dpToPx(ctx), 24f.dpToPx(ctx), 28f.dpToPx(ctx))
        }
        root.addView(
            View(ctx).apply { background = DrawableFactory.rounded(ctx, DSSColors.divider(), 2f) },
            LinearLayout.LayoutParams(150f.dpToPx(ctx), 4f.dpToPx(ctx)).apply { gravity = Gravity.CENTER_HORIZONTAL },
        )
        val primary = DSSPrincipalButton(ctx)
        spec.blocks.forEachIndexed { index, block ->
            val (view, params) = build(ctx, block, spec, primary, savedInstanceState)
            params.topMargin = (if (index == 0) 28f else topSpace(block)).dpToPx(ctx)
            root.addView(view, params)
        }
        spec.primaryTitle?.let { title ->
            primary.applyPillStyle(heightDp = 48f, textSizeSp = 16f)
            primary.text = title
            primary.onTap = { send(Event.PRIMARY) }
            root.addView(primary, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 48f.dpToPx(ctx)).apply { topMargin = 28f.dpToPx(ctx) })
        }
        spec.secondaryTitle?.let { addSecondary(ctx, root, spec, it) }
        return ScrollView(ctx).apply {
            setBackgroundColor(DSSColors.background())
            isVerticalScrollBarEnabled = false
            addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    override fun onStart() {
        super.onStart()
        (dialog as? BottomSheetDialog)?.behavior?.apply {
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        inputField?.let { outState.putString(STATE_INPUT, it.text?.toString()) }
    }

    @Suppress("DEPRECATION")
    private fun spec(): Spec = requireNotNull(requireArguments().getSerializable(ARG_SPEC) as? Spec) { "DSSFamilySheet sem Spec; use show()" }

    private fun send(event: Event, actionId: String? = null) {
        parentFragmentManager.setFragmentResult(
            spec().requestKey,
            bundleOf(RESULT_EVENT to event.name, RESULT_ACTION to actionId, RESULT_INPUT to inputField?.text?.toString()?.trim()),
        )
        dismiss()
    }

    private fun topSpace(block: Block): Float = when (block) {
        is Title -> 20f
        is Text -> 8f
        is Action -> 12f
        is Feature -> 14f
        else -> 20f
    }

    private fun build(ctx: Context, block: Block, spec: Spec, primary: DSSPrincipalButton, state: Bundle?): Pair<View, LinearLayout.LayoutParams> {
        val match = matchWidthParams()
        return when (block) {
            is Person -> person(ctx, block) to match
            is RemoveAvatar -> DSSFamilyAvatar.create(ctx, block.avatarName, 62f, badge = DSSFamilyAvatar.Badge.REMOVE) to
                LinearLayout.LayoutParams(62f.dpToPx(ctx), 62f.dpToPx(ctx)).apply { gravity = Gravity.CENTER_HORIZONTAL }
            is Alert -> alert(ctx, block.kind) to LinearLayout.LayoutParams(66f.dpToPx(ctx), 66f.dpToPx(ctx))
            is Illustration -> illustration(ctx, block) to wrapParams().apply { gravity = Gravity.CENTER_HORIZONTAL }
            is Title -> dssText(ctx, DSSWeight.BOLD, 21f, DSSOfferColors.strong()).apply {
                text = block.text
                gravity = if (block.centered) Gravity.CENTER else Gravity.START
            } to match
            is Text -> dssText(ctx, DSSWeight.REGULAR, block.sizeSp, DSSColors.textSecondary()).apply {
                text = block.text.dssBold(ctx)
                gravity = if (block.centered) Gravity.CENTER else Gravity.START
                setLineSpacing(0f, 1.15f)
            } to match
            is Facts -> facts(ctx, block) to match
            is Action -> action(ctx, block) to match
            is NameInput -> nameInput(ctx, block, primary, state) to match
            is ValueChange -> valueChange(ctx, block) to match
            is People -> people(ctx, block) to match
            is Feature -> feature(ctx, block) to match
        }
    }

    private fun addSecondary(ctx: Context, root: LinearLayout, spec: Spec, title: String) {
        if (spec.secondaryStyle == SecondaryStyle.LINK) {
            root.addView(
                dssText(ctx, DSSWeight.SEMIBOLD, 14f, DSSOfferColors.strong()).apply {
                    text = title
                    paint.isUnderlineText = true
                    gravity = Gravity.CENTER
                    val p = 10f.dpToPx(ctx)
                    setPadding(p, p, p, p)
                    setOnClickListener { send(Event.SECONDARY) }
                },
                wrapParams().apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = 8f.dpToPx(ctx)
                },
            )
            return
        }
        root.addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                fun line() = View(ctx).apply { setBackgroundColor(DSSColors.divider()) }
                addView(line(), LinearLayout.LayoutParams(0, 1f.dpToPx(ctx), 1f))
                addView(dssText(ctx, DSSWeight.MEDIUM, 12f, DSSColors.textTertiary()).apply { text = spec.alternativeLabel }, wrapParams().apply {
                    marginStart = 8f.dpToPx(ctx)
                    marginEnd = 8f.dpToPx(ctx)
                })
                addView(line(), LinearLayout.LayoutParams(0, 1f.dpToPx(ctx), 1f))
            },
            matchWidthParams().apply { topMargin = 6f.dpToPx(ctx) },
        )
        root.addView(
            DSSSecondaryButton(ctx).apply {
                text = title
                applyPillStyle(heightDp = 48f, textSizeSp = 16f)
                borderWidthDp = 1.5f
                onTap = { send(Event.SECONDARY) }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 48f.dpToPx(ctx)).apply { topMargin = 6f.dpToPx(ctx) },
        )
    }

    private fun person(ctx: Context, block: Person) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (block.boxed) {
            background = DrawableFactory.rounded(ctx, DSSColors.background(), 14f, DSSColors.dividerStrong(), 1f)
            val p = 14f.dpToPx(ctx)
            setPadding(p, p, p, p)
        }
        val size = 42f.dpToPx(ctx)
        addView(DSSFamilyAvatar.create(ctx, block.avatarName, 42f, highlighted = block.boxed), LinearLayout.LayoutParams(size, size))
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(
                    LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        addView(dssText(ctx, DSSWeight.SEMIBOLD, 15f, DSSColors.textPrimary(), maxLines = 1).apply { text = block.name }, wrapParams())
                        block.badge?.let { addView(DSSFamilyPills.badge(ctx, it), wrapParams().apply { marginStart = 6f.dpToPx(ctx) }) }
                    },
                    wrapParams(),
                )
                block.detail?.let { addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textSecondary()).apply { text = it }, wrapParams().apply { topMargin = 3f.dpToPx(ctx) }) }
            },
            weightParams().apply { marginStart = 12f.dpToPx(ctx) },
        )
    }

    private fun alert(ctx: Context, kind: AlertKind) = FrameLayout(ctx).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val error = DSSColors.error()
        val size = 56f.dpToPx(ctx)
        addView(
            DSSFamilyAvatar.icon(ctx, kind.icon, error, 15f.dpToPx(ctx)).apply { background = DrawableFactory.rounded(ctx, ColorUtils.setAlphaComponent(error, 26), 14f) },
            FrameLayout.LayoutParams(size, size, Gravity.BOTTOM or Gravity.START),
        )
        val mark = 22f.dpToPx(ctx)
        addView(
            dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.contrastOn(error)).apply {
                text = "!"
                gravity = Gravity.CENTER
                background = DrawableFactory.rounded(ctx, error, 11f, DSSColors.background(), 1.5f)
            },
            FrameLayout.LayoutParams(mark, mark, Gravity.TOP or Gravity.END),
        )
    }

    private fun illustration(ctx: Context, block: Illustration) = FrameLayout(ctx).apply {
        val drawable = ImageLoader.image(ctx, block.imageName)
        if (drawable != null) {
            addView(
                ImageView(ctx).apply {
                    setImageDrawable(drawable)
                    adjustViewBounds = true
                    maxHeight = 200f.dpToPx(ctx)
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                },
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL).apply { bottomMargin = 12f.dpToPx(ctx) },
            )
        } else {
            val size = 96f.dpToPx(ctx)
            addView(
                DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_group, DSSOfferColors.strong(), 24f.dpToPx(ctx)).apply { background = DrawableFactory.rounded(ctx, DSSOfferColors.accentSoft(), 48f) },
                FrameLayout.LayoutParams(size, size, Gravity.CENTER_HORIZONTAL).apply { bottomMargin = 16f.dpToPx(ctx) },
            )
        }
        block.pill?.let { pill ->
            val fill = ColorUtils.compositeColors(DSSOfferColors.accentSoft(), ColorUtils.setAlphaComponent(DSSColors.background(), 0xFF))
            addView(
                dssText(ctx, DSSWeight.BOLD, 12f, DSSOfferColors.strong(), maxLines = 1).apply {
                    text = pill
                    background = DrawableFactory.rounded(ctx, fill, 14f)
                    setPadding(14f.dpToPx(ctx), 6f.dpToPx(ctx), 14f.dpToPx(ctx), 6f.dpToPx(ctx))
                    val size = 13f.dpToPx(ctx)
                    val crown = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.dss_ic_crown)?.mutate()
                    crown?.setTint(DSSOfferColors.strong())
                    crown?.setBounds(0, 0, size, size)
                    setCompoundDrawablesRelative(crown, null, null, null)
                    compoundDrawablePadding = 8f.dpToPx(ctx)
                },
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL),
            )
        }
    }

    private fun facts(ctx: Context, block: Facts) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        background = if (block.bordered) {
            DrawableFactory.rounded(ctx, DSSColors.background(), 12f, DSSColors.dividerStrong(), 1f)
        } else {
            DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 10f)
        }
        val p = 14f.dpToPx(ctx)
        block.items.forEachIndexed { index, fact ->
            if (index > 0 && block.bordered) {
                addView(View(ctx).apply { setBackgroundColor(DSSColors.dividerStrong()) }, LinearLayout.LayoutParams(1f.dpToPx(ctx), LinearLayout.LayoutParams.MATCH_PARENT))
            }
            addView(
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(p, p, p, p)
                    addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = fact.label }, wrapParams())
                    addView(dssText(ctx, DSSWeight.BOLD, 13f, DSSColors.textPrimary()).apply { text = fact.value }, wrapParams().apply { topMargin = 4f.dpToPx(ctx) })
                },
                weightParams(),
            )
        }
    }

    private fun action(ctx: Context, block: Action) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = DrawableFactory.rippleOver(
            DrawableFactory.rounded(ctx, DSSColors.background(), 12f, DSSColors.dividerStrong(), 1f),
            ColorUtils.setAlphaComponent(DSSColors.textPrimary(), 24),
        )
        val p = 14f.dpToPx(ctx)
        setPadding(p, p, p, p)
        val tone = if (block.icon.destructive) DSSColors.error() else DSSOfferColors.strong()
        val size = 30f.dpToPx(ctx)
        addView(
            DSSFamilyAvatar.icon(ctx, block.icon.icon, tone, 7f.dpToPx(ctx)).apply { background = DrawableFactory.rounded(ctx, ColorUtils.setAlphaComponent(tone, 26), 6f) },
            LinearLayout.LayoutParams(size, size),
        )
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(dssText(ctx, DSSWeight.SEMIBOLD, 14f, tone).apply { text = block.title }, wrapParams())
                block.subtitle?.let { addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = it }, wrapParams().apply { topMargin = 3f.dpToPx(ctx) }) }
            },
            weightParams().apply { marginStart = 12f.dpToPx(ctx) },
        )
        addView(DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_chevron_right, DSSOfferColors.strong()), LinearLayout.LayoutParams(20f.dpToPx(ctx), 20f.dpToPx(ctx)))
        contentDescription = listOfNotNull(block.title, block.subtitle).joinToString(". ")
        setOnClickListener { send(Event.ACTION, block.id) }
    }

    private fun nameInput(ctx: Context, block: NameInput, primary: DSSPrincipalButton, state: Bundle?) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val counter = dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary())
        val field = DSSLabelTextField(ctx).apply {
            configure(
                label = block.label,
                placeholder = block.hint,
                fontSize = 15f,
                rightIcon = androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.dss_ic_close_circle),
                rightAction = { inputField?.text = "" },
            )
            editText.filters = arrayOf(InputFilter.LengthFilter(block.maxLength))
            editText.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
            text = state?.getString(STATE_INPUT) ?: block.value.take(block.maxLength)
            editText.setSelection(editText.text?.length ?: 0)
        }
        fun refresh() {
            val length = field.text?.length ?: 0
            counter.text = "$length/${block.maxLength}"
            primary.isEnabled = !field.text.isNullOrBlank()
            primary.alpha = if (primary.isEnabled) 1f else 0.4f
        }
        inputField = field
        field.editText.doAfterTextChanged { refresh() }
        refresh()
        addView(field, matchWidthParams())
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = block.helper }, weightParams())
                addView(counter, wrapParams().apply { marginStart = 8f.dpToPx(ctx) })
            },
            matchWidthParams().apply { topMargin = 8f.dpToPx(ctx) },
        )
    }

    private fun valueChange(ctx: Context, block: ValueChange) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val p = 14f.dpToPx(ctx)
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = DrawableFactory.rounded(ctx, DSSColors.cardBackground(), 10f)
                setPadding(p, 12f.dpToPx(ctx), p, 12f.dpToPx(ctx))
                addView(dssText(ctx, DSSWeight.BOLD, 13f, DSSOfferColors.strong()).apply { text = block.title }, weightParams())
                block.caption?.let { addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = it }, wrapParams()) }
            },
            matchWidthParams(),
        )
        fun side(label: String, value: String, note: String?, isAfter: Boolean) = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = if (isAfter) Gravity.END else Gravity.START
            addView(dssText(ctx, DSSWeight.REGULAR, 12f, DSSColors.textSecondary()).apply { text = label }, wrapParams())
            addView(
                dssText(ctx, DSSWeight.BOLD, if (isAfter) 20f else 16f, if (isAfter) DSSOfferColors.strong() else DSSColors.textTertiary(), maxLines = 1).apply {
                    text = value
                    paint.isStrikeThruText = !isAfter
                },
                wrapParams().apply { topMargin = 4f.dpToPx(ctx) },
            )
            note?.let {
                addView(
                    dssText(ctx, if (isAfter) DSSWeight.BOLD else DSSWeight.REGULAR, 12f, if (isAfter) DSSColors.error() else DSSColors.textSecondary()).apply { text = it },
                    wrapParams().apply { topMargin = 4f.dpToPx(ctx) },
                )
            }
        }
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(p, 0, p, 0)
                addView(side(block.beforeLabel, block.before, block.beforeNote, false), weightParams())
                addView(DSSFamilyAvatar.icon(ctx, R.drawable.dss_ic_arrow_right, DSSOfferColors.strong()), LinearLayout.LayoutParams(20f.dpToPx(ctx), 20f.dpToPx(ctx)))
                addView(side(block.afterLabel, block.after, block.afterNote, true), weightParams())
            },
            matchWidthParams().apply { topMargin = 16f.dpToPx(ctx) },
        )
    }

    private fun people(ctx: Context, block: People) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = DrawableFactory.rounded(ctx, DSSOfferColors.accentSoft(), 12f)
        val p = 14f.dpToPx(ctx)
        setPadding(p, p, p, p)
        addView(dssText(ctx, DSSWeight.REGULAR, 13f, DSSColors.textPrimary()).apply { text = block.text.dssBold(ctx) }, matchWidthParams())
        addView(
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val size = 32f.dpToPx(ctx)
                val ring = 2f.dpToPx(ctx)
                block.avatarNames.take(MAX_AVATARS).forEachIndexed { index, name ->
                    // O fundo do bloco é o mesmo dos avatares: o anel na cor da página os separa.
                    val avatar = DSSFamilyAvatar.create(ctx, name, 28f, highlighted = index == 0).apply {
                        setPadding(ring, ring, ring, ring)
                        background = DrawableFactory.rounded(ctx, DSSColors.background(), 16f)
                    }
                    addView(avatar, LinearLayout.LayoutParams(size, size).apply { if (index > 0) marginStart = -6f.dpToPx(ctx) })
                }
                addView(dssText(ctx, DSSWeight.BOLD, 12f, DSSColors.textPrimary()).apply { text = block.caption }, weightParams().apply { marginStart = 10f.dpToPx(ctx) })
            },
            matchWidthParams().apply { topMargin = 10f.dpToPx(ctx) },
        )
    }

    private fun feature(ctx: Context, block: Feature) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val size = 38f.dpToPx(ctx)
        val icon = block.icon.icon
        val badge: View = if (icon != null) {
            DSSFamilyAvatar.icon(ctx, icon, DSSOfferColors.strong(), 9f.dpToPx(ctx))
        } else {
            dssText(ctx, DSSWeight.BOLD, 11f, DSSOfferColors.strong()).apply {
                text = "GB"
                gravity = Gravity.CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
        badge.background = DrawableFactory.rounded(ctx, DSSOfferColors.accentSoft(), 10f)
        addView(badge, LinearLayout.LayoutParams(size, size))
        addView(dssText(ctx, DSSWeight.REGULAR, 14f, DSSColors.textPrimary()).apply { text = block.text.dssBold(ctx) }, weightParams().apply { marginStart = 12f.dpToPx(ctx) })
    }

    companion object {
        private const val ARG_SPEC = "dss_family_sheet_spec"
        private const val STATE_INPUT = "dss_family_sheet_input"
        private const val RESULT_EVENT = "event"
        private const val RESULT_ACTION = "actionId"
        private const val RESULT_INPUT = "input"
        private const val MAX_AVATARS = 4

        /** Não abre por cima de outro com a mesma chave, nem com o estado da tela já salvo. */
        fun show(fragmentManager: FragmentManager, spec: Spec) {
            if (fragmentManager.isStateSaved || fragmentManager.findFragmentByTag(spec.requestKey) != null) return
            DSSFamilySheet().apply { arguments = bundleOf(ARG_SPEC to spec) }.show(fragmentManager, spec.requestKey)
        }

        fun listen(fragmentManager: FragmentManager, requestKey: String, owner: LifecycleOwner, listener: (Result) -> Unit) {
            fragmentManager.setFragmentResultListener(requestKey, owner) { _, result ->
                listener(Result(Event.valueOf(result.getString(RESULT_EVENT) ?: Event.SECONDARY.name), result.getString(RESULT_ACTION), result.getString(RESULT_INPUT)))
            }
        }
    }
}
