package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doAfterTextChanged
import androidx.transition.TransitionManager
import com.surf.surfhubds.R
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
 * Integrante na tela "Editar grupo" (Figma do Grupo de Recarga): card cinza com o nome e o
 * número editáveis, o botão de excluir à direita e o plano da linha embaixo ("Até 20GB
 * R$30,00 [Validade 30 dias]"). A seta abre a lista dos planos permitidos; tocar num plano
 * escolhe e fecha. O plano escolhido fica na cor da marca; os outros, em cinza.
 */
class DSSGroupMemberEditCard @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class PlanOption(
        val id: String,
        /** Franquia, ex.: "20GB". */
        val data: String,
        /** Preço já formatado, ex.: "R$30,00". */
        val price: String,
        /** Ex.: "Validade 30 dias"; nulo esconde a etiqueta. */
        val validity: String? = null,
    )

    data class Model(
        val name: String = "",
        val phone: String = "",
        val namePlaceholder: String = "Nome",
        val phonePlaceholder: String = "Número",
        val plans: List<PlanOption> = emptyList(),
        val selectedPlanId: String? = null,
        /** Texto pequeno acima da franquia ("Até"). */
        val dataPrefix: String = "Até",
        /** Descrição do botão de excluir, para leitores de tela. */
        val removeDescription: String = "Excluir contato",
        /** `false` esconde o excluir (ex.: a linha do titular). */
        val removable: Boolean = true,
        /** `false` trava o número (linha já no grupo: trocar o número é excluir e adicionar outro). */
        val phoneEditable: Boolean = true,
    )

    /** Toque no ícone de excluir. */
    var onRemove: (() -> Unit)? = null

    /** Plano escolhido na lista (id do [PlanOption]). */
    var onPlanSelected: ((String) -> Unit)? = null

    /** Texto do número mudou (com a máscara). */
    var onPhoneChanged: ((String) -> Unit)? = null

    /** Texto do nome mudou. */
    var onNameChanged: ((String) -> Unit)? = null

    val nameField = DSSLabelTextField(context)
    val phoneField = DSSLabelTextField(context)

    val name: String get() = nameField.text?.toString()?.trim().orEmpty()
    val phone: String get() = phoneField.text?.toString().orEmpty()

    var selectedPlanId: String? = null
        private set

    private val removeButton = ImageView(context).apply {
        setImageDrawable(ContextCompat.getDrawable(context, R.drawable.dss_ic_close_circle))
        isClickable = true
        isFocusable = true
        setOnClickListener { onRemove?.invoke() }
    }
    private val plansContainer = LinearLayout(context).apply { orientation = VERTICAL }
    private var model = Model()
    private var expanded = false

    init {
        orientation = VERTICAL
        val ctx = context
        val p = 16f.dpToPx(ctx)
        setPadding(p, p, p, 12f.dpToPx(ctx))

        nameField.configure(placeholder = model.namePlaceholder, fontSize = 14f)
        phoneField.configure(placeholder = model.phonePlaceholder, type = DSSLabelTextField.Type.Phone, showsErrorLabel = true, fontSize = 14f)
        nameField.editText.doAfterTextChanged { onNameChanged?.invoke(it?.toString().orEmpty()) }
        phoneField.editText.doAfterTextChanged {
            phoneField.setError(null)
            onPhoneChanged?.invoke(it?.toString().orEmpty())
        }

        val fields = LinearLayout(ctx).apply {
            orientation = VERTICAL
            addView(nameField, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            addView(phoneField, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = 8f.dpToPx(ctx) })
        }
        val top = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(fields, weightParams())
            val size = 24f.dpToPx(ctx)
            addView(removeButton, LayoutParams(size, size).apply { marginStart = 12f.dpToPx(ctx) })
        }
        addView(top, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(plansContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = 12f.dpToPx(ctx) })
        refresh()
        setupThemeObserver()
    }

    fun configure(model: Model) {
        this.model = model
        nameField.configure(placeholder = model.namePlaceholder, fontSize = 14f)
        phoneField.configure(placeholder = model.phonePlaceholder, type = DSSLabelTextField.Type.Phone, showsErrorLabel = true, fontSize = 14f)
        if (nameField.text?.toString() != model.name) nameField.text = model.name
        if (phoneField.text?.toString() != model.phone) phoneField.text = model.phone
        removeButton.contentDescription = model.removeDescription
        removeButton.visibility = if (model.removable) VISIBLE else INVISIBLE
        phoneField.isEnabled = model.phoneEditable
        phoneField.editText.isEnabled = model.phoneEditable
        selectedPlanId = model.selectedPlanId ?: model.plans.firstOrNull()?.id
        expanded = false
        renderPlans()
    }

    /** Troca só a lista de planos (ela depende do número): os campos e o foco ficam como estão. */
    fun setPlans(plans: List<PlanOption>, selectedPlanId: String?) {
        val selected = selectedPlanId ?: plans.firstOrNull()?.id
        if (model.plans == plans && this.selectedPlanId == selected) return
        model = model.copy(plans = plans, selectedPlanId = selected)
        this.selectedPlanId = selected
        renderPlans()
    }

    fun setPhoneError(message: String?) = phoneField.setError(message)

    private fun renderPlans() {
        plansContainer.removeAllViews()
        val plans = model.plans
        plansContainer.visibility = if (plans.isEmpty()) GONE else VISIBLE
        if (plans.isEmpty()) return
        val selected = plans.firstOrNull { it.id == selectedPlanId } ?: plans.first()
        val ordered = if (expanded) listOf(selected) + plans.filter { it.id != selected.id } else listOf(selected)
        ordered.forEachIndexed { index, plan ->
            val row = planRow(plan, isSelected = plan.id == selected.id, showsChevron = index == 0 && plans.size > 1)
            row.setOnClickListener {
                if (index == 0) {
                    if (plans.size > 1) toggle()
                } else {
                    selectedPlanId = plan.id
                    onPlanSelected?.invoke(plan.id)
                    toggle()
                }
            }
            plansContainer.addView(
                row,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                    if (index > 0) topMargin = 10f.dpToPx(context)
                },
            )
        }
    }

    private fun toggle() {
        (parent as? android.view.ViewGroup)?.let { TransitionManager.beginDelayedTransition(it) }
        expanded = !expanded
        renderPlans()
    }

    private fun planRow(plan: PlanOption, isSelected: Boolean, showsChevron: Boolean): View {
        val ctx = context
        val accent = if (isSelected) DSSColors.primary() else DSSColors.textSecondary()
        val strong = if (isSelected) DSSColors.textPrimary() else DSSColors.textSecondary()
        val dataBlock = LinearLayout(ctx).apply {
            orientation = VERTICAL
            addView(dssText(ctx, DSSWeight.REGULAR, 9f, DSSColors.textSecondary(), maxLines = 1).apply { text = model.dataPrefix }, wrapParams())
            addView(dssText(ctx, DSSWeight.BOLD, 16f, accent, maxLines = 1).apply { text = plan.data }, wrapParams())
        }
        val price = dssText(ctx, DSSWeight.BOLD, 15f, strong, maxLines = 1).apply { text = plan.price }
        val row = LinearLayout(ctx).apply {
            orientation = HORIZONTAL
            gravity = Gravity.BOTTOM
            isClickable = true
            isFocusable = true
            addView(dataBlock, wrapParams())
            addView(price, wrapParams().apply { marginStart = 14f.dpToPx(ctx) })
            plan.validity?.let { addView(pill(it, isSelected), wrapParams().apply { marginStart = 12f.dpToPx(ctx) }) }
            addView(View(ctx), weightParams())
            if (showsChevron) {
                val chevron = ImageView(ctx).apply {
                    setImageDrawable(ContextCompat.getDrawable(ctx, R.drawable.dss_ic_chevron_down))
                    setColorFilter(DSSColors.textPrimary())
                    rotation = if (expanded) 180f else 0f
                }
                val size = 20f.dpToPx(ctx)
                addView(chevron, LayoutParams(size, size))
            }
        }
        row.contentDescription = listOfNotNull(model.dataPrefix, plan.data, plan.price, plan.validity).joinToString(" ")
        return row
    }

    private fun pill(text: String, isSelected: Boolean): TextView {
        val ctx = context
        val color = if (isSelected) DSSColors.primary() else DSSColors.textSecondary()
        return dssText(ctx, DSSWeight.REGULAR, 10f, DSSColors.textPrimary(), maxLines = 1).apply {
            this.text = text
            background = DrawableFactory.rounded(ctx, ColorUtils.setAlphaComponent(color, 0x26), 12f)
            val h = 8f.dpToPx(ctx)
            val v = 3f.dpToPx(ctx)
            setPadding(h, v, h, v)
        }
    }

    override fun applyTheme(theme: Theme) {
        refresh()
        renderPlans()
    }

    private fun refresh() {
        background = DrawableFactory.rounded(context, DSSColors.cardBackground(), 8f)
        removeButton.setColorFilter(DSSColors.error())
    }
}
