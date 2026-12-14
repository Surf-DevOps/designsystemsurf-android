package com.surf.surfhubds.components

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import androidx.core.content.ContextCompat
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
 * Seleção compacta (Figma do Grupo de Recarga, "Alterar plano padrão: [Não ⌄]"): caixa com
 * borda na cor da marca, o valor escolhido e a seta. Tocar abre a lista logo abaixo, na mesma
 * largura (ou na de [minListWidthDp], se maior); tocar numa opção escolhe e fecha.
 */
class DSSDropdownField @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    data class Option(val id: String, val title: String)

    /** Opção escolhida pelo usuário (não dispara em [select]). */
    var onSelect: ((Option) -> Unit)? = null

    /** Largura mínima da lista aberta, para nomes maiores que a caixa. */
    var minListWidthDp: Float = 0f

    var options: List<Option> = emptyList()
        private set
    var selected: Option? = null
        private set

    private val valueLabel = dssText(context, DSSWeight.REGULAR, 14f, DSSColors.textPrimary(), maxLines = 1)
    private val chevron = ImageView(context).apply {
        setImageDrawable(ContextCompat.getDrawable(context, R.drawable.dss_ic_chevron_down))
    }
    private var popup: PopupWindow? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val h = 10f.dpToPx(context)
        setPadding(h, 6f.dpToPx(context), 8f.dpToPx(context), 6f.dpToPx(context))
        minimumHeight = 36f.dpToPx(context)
        addView(valueLabel, weightParams())
        val size = 18f.dpToPx(context)
        addView(chevron, LayoutParams(size, size).apply { marginStart = 6f.dpToPx(context) })
        isClickable = true
        isFocusable = true
        setOnClickListener { toggle() }
        refresh()
        setupThemeObserver()
    }

    fun configure(options: List<Option>, selectedId: String? = null) {
        this.options = options
        select(selectedId)
    }

    /** Escolhe sem avisar [onSelect]; id desconhecido fica na primeira opção. */
    fun select(id: String?) {
        selected = options.firstOrNull { it.id == id } ?: options.firstOrNull()
        valueLabel.text = selected?.title.orEmpty()
        contentDescription = selected?.title
    }

    private fun toggle() {
        popup?.let { it.dismiss(); return }
        if (options.isEmpty()) return
        val ctx = context
        val list = LinearLayout(ctx).apply {
            orientation = VERTICAL
            val p = 4f.dpToPx(ctx)
            setPadding(0, p, 0, p)
        }
        options.forEach { option ->
            val isSelected = option.id == selected?.id
            val row = dssText(ctx, if (isSelected) DSSWeight.BOLD else DSSWeight.REGULAR, 14f, DSSColors.textPrimary(), maxLines = 1).apply {
                text = option.title
                val h = 10f.dpToPx(ctx)
                val v = 8f.dpToPx(ctx)
                setPadding(h, v, h, v)
                setOnClickListener {
                    select(option.id)
                    popup?.dismiss()
                    onSelect?.invoke(option)
                }
            }
            list.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        val container = ScrollView(ctx).apply {
            addView(list)
            background = DrawableFactory.rounded(ctx, DSSColors.background(), 6f, DSSColors.primary(), 1f)
        }
        val width = maxOf(this.width, minListWidthDp.dpToPx(ctx))
        val maxHeight = 240f.dpToPx(ctx)
        container.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST),
        )
        popup = PopupWindow(container, width, minOf(container.measuredHeight, maxHeight), true).apply {
            elevation = 6f.dpToPx(ctx).toFloat()
            isOutsideTouchable = true
            setOnDismissListener {
                popup = null
                chevron.rotation = 0f
            }
            showAsDropDown(this@DSSDropdownField, this@DSSDropdownField.width - width, 4f.dpToPx(ctx))
        }
        chevron.rotation = 180f
    }

    override fun onDetachedFromWindow() {
        popup?.dismiss()
        super.onDetachedFromWindow()
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        background = DrawableFactory.rounded(context, DSSColors.background(), 6f, DSSColors.primary(), 1f)
        valueLabel.setTextColor(DSSColors.textPrimary())
        chevron.setColorFilter(DSSColors.textPrimary())
    }
}
