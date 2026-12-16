package com.surf.surfhubds.components

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.surf.surfhubds.font.DSSFont
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.ThemeManager
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.tokens.ColorScheme
import com.surf.surfhubds.util.AppStrings
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

/**
 * Port do `DSSRechargeHistoryView.swift` (iOS) — histórico de recargas agrupado por mês,
 * com seletor de mês (anterior/próximo) e lista de transações via RecyclerView.
 */
class DSSRechargeHistoryView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr), ThemeAware {

    // MARK: - Modelos públicos

    data class Transacao(
        val tipo: String = "",
        val vlCredito: Double = 0.0,
        val dtExecucao: String = "",
        /** `plano.coPlano` do `recarga/relatorio` — chave de lookup da validade no catálogo. */
        val coPlano: Int? = null,
        /** `plano.noPlano`: nome de catálogo da oferta recarregada. */
        val noPlano: String? = null,
        /** Rótulo do canal (parceiro); só entra quando o join com `tb_plano` não trouxe nome. */
        val noProduto: String? = null,
        /**
         * `desconto.vlPago` do relatório v2: o que o cliente pagou depois do cupom.
         * `null` quando a recarga não teve cupom (ou quando o app ainda usa a v1) — aí a
         * linha mostra [vlCredito], como sempre mostrou.
         */
        val vlPago: Double? = null,
        /** `desconto.vlBruto` do relatório v2: valor cheio, antes do cupom. */
        val vlBruto: Double? = null,
        /**
         * `desconto.vlDesconto` do relatório v2. Maior que zero, junto de [vlBruto] e
         * [vlPago], a linha vira a de recarga com desconto ("Pago R$ X - Desconto R$ Y") e
         * ganha o link "Ver detalhes da recarga". Cupom estornado volta com zero.
         */
        val vlDesconto: Double? = null,
        /**
         * Forma de pagamento mostrada no pop-up de detalhes (ex.: "Cartão de crédito • Final
         * 0000"). O relatório não traz o cartão; `null` esconde a seção.
         */
        val formaPagamento: String? = null,
    ) {
        /** `true` quando a recarga teve desconto vigente e o relatório trouxe os três valores. */
        val hasDiscount: Boolean
            get() = (vlDesconto ?: 0.0) > 0.0 && vlBruto != null && vlPago != null
    }

    data class MonthGroup(
        val mes: String,
        val transacoes: List<Transacao> = emptyList(),
    )

    /**
     * Evento da recarga programada (`GET /recorrencias/{id}/eventos`). O histórico mostra só
     * troca de cartão (`CARD_CHANGED`) e troca de data (`BILLING_DAY_CHANGED`); renovações já
     * aparecem como recarga ("Renovação de programada"), e os demais tipos são ignorados.
     */
    data class RecurrenceEvent(
        val eventType: String,
        val description: String,
        val createdAt: String,
    )

    /** Linha do histórico: uma recarga do relatório ou um evento da programada. */
    private sealed class HistoryItem {
        data class Recharge(val transacao: Transacao) : HistoryItem()
        data class Event(val event: RecurrenceEvent, val date: Date) : HistoryItem()
    }

    /** Mês exibido no seletor. `key` = ano * 12 + mês (null quando não há data legível). */
    private data class Section(
        val key: Int?,
        val mes: String,
        val title: String,
        val items: List<HistoryItem>,
    )

    /** Callback equivalente ao delegate `didChangeMonth`. */
    var onMonthChange: ((month: String) -> Unit)? = null

    /**
     * Decide, por transação, se a linha mostra o valor da recarga. Quando devolve `false`,
     * a linha diz só que o plano foi renovado e a validade. O padrão mostra sempre, mantendo
     * o texto de sempre para as marcas que não optam.
     */
    var showsValueFor: (Transacao) -> Boolean = { true }
        set(value) {
            field = value
            adapter.notifyDataSetChanged()
        }

    /**
     * Toque em "Ver detalhes da recarga" (só nas linhas com desconto). `null` (padrão) abre o
     * [DSSRechargeDetailsPopup] na activity da view.
     */
    var onDetailsTap: ((Transacao) -> Unit)? = null

    /**
     * Validade (em dias) de cada plano, indexada por `coPlano`.
     *
     * O `recarga/relatorio` não devolve validade nenhuma, só o `coPlano` da oferta
     * recarregada. Quem monta esse mapa é o app, a partir do catálogo — o DS não tem
     * como alcançar o cache. Plano ausente cai no [FALLBACK_VALIDITY_DAYS].
     */
    private var validityDaysByPlan: Map<Int, Int> = emptyMap()

    // MARK: - Estado

    private var monthGroups: List<MonthGroup> = emptyList()
    private var recurrenceEvents: List<RecurrenceEvent> = emptyList()
    private var sections: List<Section> = emptyList()
    private var currentIndex: Int = 0

    // MARK: - UI

    private val titleLabel = TextView(context).apply {
        text = AppStrings.brand(context, "recharge_history_title", "Histórico")
        textSize = 22f
        typeface = DSSFont.bold(context, 22f).typeface
    }

    private val monthHeaderView = MonthHeaderView(context)

    private val recyclerView = RecyclerView(context).apply {
        layoutManager = LinearLayoutManager(context)
        isNestedScrollingEnabled = true
        overScrollMode = View.OVER_SCROLL_ALWAYS
    }

    private val emptyStateLabel = TextView(context).apply {
        text = AppStrings.brand(context, "recharge_history_empty", "Sem recargas neste mês")
        textSize = 14f
        typeface = DSSFont.regular(context, 14f).typeface
        gravity = Gravity.CENTER
        visibility = View.GONE
    }

    private val adapter = HistoryAdapter()

    init {
        orientation = VERTICAL
        setBackgroundColor(Color.TRANSPARENT)

        addView(
            titleLabel,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        addView(
            monthHeaderView,
            LayoutParams(LayoutParams.MATCH_PARENT, 44f.dpToPx(context)).apply {
                topMargin = 16f.dpToPx(context)
            },
        )
        addView(
            emptyStateLabel,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = 16f.dpToPx(context) + 24f.dpToPx(context)
            },
        )
        addView(
            recyclerView,
            LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = 16f.dpToPx(context)
            },
        )

        recyclerView.adapter = adapter

        monthHeaderView.onPrevious = { shiftMonth(1) }
        monthHeaderView.onNext = { shiftMonth(-1) }

        renderCurrentMonth()
        refresh()
        setupThemeObserver()
    }

    // MARK: - API pública

    @JvmOverloads
    fun configure(items: List<MonthGroup>, validityDaysByPlan: Map<Int, Int> = emptyMap()) {
        monthGroups = items
        this.validityDaysByPlan = validityDaysByPlan
        sections = buildSections()
        currentIndex = 0
        renderCurrentMonth()
    }

    /**
     * Mescla os eventos da programada aos meses do histórico, por `createdAt`. Eventos de
     * tipo não exibido ou com data ilegível são ignorados. Lista vazia volta ao histórico só
     * de recargas. Mantém o mês que está na tela, quando ele continua existindo.
     */
    fun setRecurrenceEvents(events: List<RecurrenceEvent>) {
        val shownKey = sections.getOrNull(currentIndex)?.key
        recurrenceEvents = events
        sections = buildSections()
        val keep = shownKey?.let { key -> sections.indexOfFirst { it.key == key } } ?: -1
        currentIndex = if (keep >= 0) keep else 0
        renderCurrentMonth()
    }

    /** `true` quando há algo para mostrar (recargas ou eventos exibíveis). */
    val hasContent: Boolean
        get() = sections.any { it.items.isNotEmpty() }

    private fun validityDays(item: Transacao): Int {
        val coPlano = item.coPlano ?: return FALLBACK_VALIDITY_DAYS
        return validityDaysByPlan[coPlano] ?: FALLBACK_VALIDITY_DAYS
    }

    companion object {
        /**
         * Usado só quando o plano da transação não está no catálogo (oferta antiga, já fora
         * do portfólio). Mantém o comportamento anterior em vez de esconder a linha.
         */
        const val FALLBACK_VALIDITY_DAYS = 30

        private const val EVENT_CARD_CHANGED = "CARD_CHANGED"
        private const val EVENT_BILLING_DAY_CHANGED = "BILLING_DAY_CHANGED"
        private val SUPPORTED_EVENT_TYPES = setOf(EVENT_CARD_CHANGED, EVENT_BILLING_DAY_CHANGED)
    }

    // MARK: - Lógica de mês

    private fun shiftMonth(offset: Int) {
        val candidate = currentIndex + offset
        if (candidate < 0 || candidate >= sections.size) return
        currentIndex = candidate
        renderCurrentMonth()
        onMonthChange?.invoke(sections[currentIndex].mes)
    }

    private fun renderCurrentMonth() {
        if (sections.isEmpty()) {
            monthHeaderView.setTitle("")
            monthHeaderView.setPreviousEnabled(false)
            monthHeaderView.setNextEnabled(false)
            rebuildList(emptyList())
            return
        }

        currentIndex = currentIndex.coerceIn(0, sections.size - 1)
        val section = sections[currentIndex]
        monthHeaderView.setTitle(section.title)
        monthHeaderView.setPreviousEnabled(currentIndex < sections.size - 1)
        monthHeaderView.setNextEnabled(currentIndex > 0)
        rebuildList(section.items)
    }

    /**
     * Sem eventos, as seções são exatamente os meses do relatório, na ordem dele (o
     * comportamento de antes). Com eventos, cada evento entra no mês da sua data (criando o
     * mês se preciso), os meses ficam em ordem decrescente e os itens de um mês que recebeu
     * eventos ficam ordenados por data decrescente.
     */
    private fun buildSections(): List<Section> {
        val base = mutableListOf<Section>()
        var lastKey: Int? = null
        for (group in monthGroups) {
            val key = monthKey(group) ?: lastKey
            if (key != null) lastKey = key
            base += Section(
                key = key,
                mes = group.mes,
                title = monthTitle(group),
                items = group.transacoes.map { HistoryItem.Recharge(it) },
            )
        }

        val events = recurrenceEvents.mapNotNull { event ->
            if (event.eventType.uppercase(Locale.ROOT) !in SUPPORTED_EVENT_TYPES) return@mapNotNull null
            val date = DateParser.parse(event.createdAt) ?: return@mapNotNull null
            HistoryItem.Event(event, date)
        }
        if (events.isEmpty()) return base

        val byKey = events.groupBy { keyOf(it.date) }
        val merged = base.map { section ->
            val extra = section.key?.let { byKey[it] }.orEmpty()
            if (extra.isEmpty()) section else section.copy(items = sortByDateDesc(section.items + extra))
        }.toMutableList()
        // Um mês com várias seções do relatório (raro) recebe os eventos só na primeira.
        val usedKeys = merged.mapNotNull { it.key }.toSet()
        byKey.filterKeys { it !in usedKeys }.forEach { (key, items) ->
            val date = items.first().date
            merged += Section(
                key = key,
                mes = monthName(date),
                title = monthTitle(date),
                items = sortByDateDesc(items),
            )
        }
        return dedupeEvents(merged).sortedByDescending { it.key ?: Int.MAX_VALUE }
    }

    /** Garante que nenhum evento apareça em dois meses com a mesma chave. */
    private fun dedupeEvents(list: List<Section>): List<Section> {
        val seen = mutableSetOf<Int>()
        return list.map { section ->
            val key = section.key ?: return@map section
            if (seen.add(key)) section
            else section.copy(items = section.items.filterIsInstance<HistoryItem.Recharge>())
        }
    }

    private fun sortByDateDesc(items: List<HistoryItem>): List<HistoryItem> =
        items.sortedByDescending { item ->
            when (item) {
                is HistoryItem.Event -> item.date.time
                is HistoryItem.Recharge -> DateParser.parse(item.transacao.dtExecucao)?.time ?: Long.MIN_VALUE
            }
        }

    private fun monthKey(group: MonthGroup): Int? =
        group.transacoes.firstNotNullOfOrNull { DateParser.parse(it.dtExecucao) }?.let { keyOf(it) }

    private fun keyOf(date: Date): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).apply { time = date }
        return cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
    }

    private fun monthName(date: Date): String =
        SimpleDateFormat("MMMM", Locale("pt", "BR"))
            .apply { timeZone = TimeZone.getTimeZone("America/Sao_Paulo") }
            .format(date)

    private fun monthTitle(date: Date): String {
        val name = monthName(date)
        val capitalized = if (name.isEmpty()) name else name.substring(0, 1).uppercase(Locale("pt", "BR")) + name.substring(1)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo")).apply { time = date }
        return "$capitalized/${String.format(Locale.getDefault(), "%02d", cal.get(Calendar.YEAR) % 100)}"
    }

    private fun rebuildList(items: List<HistoryItem>) {
        if (items.isEmpty()) {
            emptyStateLabel.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
            adapter.submit(emptyList())
            return
        }
        emptyStateLabel.visibility = View.GONE
        recyclerView.visibility = View.VISIBLE
        adapter.submit(items)
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun refresh() {
        val scheme = ThemeManager.colorScheme
        val isDark = scheme == ColorScheme.DARK || scheme == ColorScheme.BLACK
        // iOS: titleLabel.textColor = isDark ? .white : DSSColors.textPrimary
        titleLabel.setTextColor(if (isDark) Color.WHITE else DSSColors.textPrimary())
        // iOS: emptyStateLabel.textColor = isDark ? .lightGray : DSSColors.textSecondary
        emptyStateLabel.setTextColor(if (isDark) Color.LTGRAY else DSSColors.textSecondary())
        adapter.notifyDataSetChanged()
    }

    // MARK: - Adapter

    private inner class HistoryAdapter : RecyclerView.Adapter<RowViewHolder>() {

        private var items: List<HistoryItem> = emptyList()

        fun submit(newItems: List<HistoryItem>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
            val row = RechargeHistoryItemRowView(parent.context)
            row.layoutParams = RecyclerView.LayoutParams(
                RecyclerView.LayoutParams.MATCH_PARENT,
                RecyclerView.LayoutParams.WRAP_CONTENT,
            )
            return RowViewHolder(row)
        }

        override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
            val topMargin = if (position == 0) 0 else 12f.dpToPx(holder.itemView.context)
            (holder.itemView.layoutParams as? RecyclerView.LayoutParams)?.topMargin = topMargin
            when (val item = items[position]) {
                is HistoryItem.Recharge -> {
                    val transacao = item.transacao
                    holder.row.configure(transacao, validityDays(transacao), showsValueFor(transacao))
                    holder.row.onDetailsTap = { showDetails(transacao) }
                }
                is HistoryItem.Event -> holder.row.configure(item.event, item.date)
            }
        }

        override fun getItemCount(): Int = items.size
    }

    private fun showDetails(item: Transacao) {
        onDetailsTap?.let { return it(item) }
        val activity = findActivity(context) ?: return
        DSSRechargeDetailsPopup.present(
            activity,
            DSSRechargeDetailsPopup.Model(
                subtitle = RechargeHistoryItemPresenter.title(context, item),
                grossValue = item.vlBruto ?: item.vlCredito,
                discountValue = item.vlDesconto ?: 0.0,
                paidValue = item.vlPago ?: item.vlCredito,
                paymentMethod = item.formaPagamento,
            ),
        )
    }

    private fun findActivity(ctx: Context): androidx.fragment.app.FragmentActivity? {
        var c: Context? = ctx
        while (c is android.content.ContextWrapper) {
            if (c is androidx.fragment.app.FragmentActivity) return c
            c = c.baseContext
        }
        return null
    }

    private class RowViewHolder(val row: RechargeHistoryItemRowView) : RecyclerView.ViewHolder(row)

    // MARK: - Cabeçalho de mês

    private class MonthHeaderView(context: Context) : ConstraintLayout(context), ThemeAware {

        var onPrevious: (() -> Unit)? = null
        var onNext: (() -> Unit)? = null

        // Padding interno nos botões: sem ele, o drawable de 24dp era esticado para preencher
        // os 44dp inteiros do ImageView, ficando bem mais grosso que o glifo do iOS. O glifo do
        // ic_chevron_back/right só ocupa ~50% da altura do seu viewBox, então o padding precisa
        // ser pequeno para a seta ficar só ligeiramente maior que o texto (16sp) ao lado.
        private val iconPadding = 7f.dpToPx(context)

        private val previousButton = ImageView(context).apply {
            id = View.generateViewId()
            scaleType = ImageView.ScaleType.FIT_CENTER
            isClickable = true
            isFocusable = true
            setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
        }
        private val nextButton = ImageView(context).apply {
            id = View.generateViewId()
            scaleType = ImageView.ScaleType.FIT_CENTER
            isClickable = true
            isFocusable = true
            setPadding(iconPadding, iconPadding, iconPadding, iconPadding)
        }
        private val titleLabel = TextView(context).apply {
            id = View.generateViewId()
            textSize = 16f
            typeface = DSSFont.medium(context, 16f).typeface
            gravity = Gravity.CENTER
        }

        init {
            // O drawable de "voltar" é nomeado `ic_chevron_back` nas brands/app (não `ic_chevron_left`),
            // então sem o fallback o botão anterior ficava sem imagem (seta da esquerda some).
            previousButton.setImageDrawable(loadDrawable("ic_chevron_back", "ic_chevron_left"))
            nextButton.setImageDrawable(loadDrawable("ic_chevron_right"))

            addView(titleLabel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            addView(previousButton, LayoutParams(44f.dpToPx(context), 44f.dpToPx(context)))
            addView(nextButton, LayoutParams(44f.dpToPx(context), 44f.dpToPx(context)))

            // Mesma relação do iOS: a seta fica a uma distância fixa (16pt) da borda do texto,
            // não da borda do container — por isso usa ConstraintLayout em vez de gravity/margin
            // num FrameLayout, que ancorava as setas nas bordas da tela.
            val gap = 16f.dpToPx(context)
            ConstraintSet().apply {
                clone(this@MonthHeaderView)
                connect(titleLabel.id, ConstraintSet.START, ConstraintSet.PARENT_ID, ConstraintSet.START)
                connect(titleLabel.id, ConstraintSet.END, ConstraintSet.PARENT_ID, ConstraintSet.END)
                connect(titleLabel.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                connect(titleLabel.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)

                connect(previousButton.id, ConstraintSet.END, titleLabel.id, ConstraintSet.START, gap)
                connect(previousButton.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                connect(previousButton.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)

                connect(nextButton.id, ConstraintSet.START, titleLabel.id, ConstraintSet.END, gap)
                connect(nextButton.id, ConstraintSet.TOP, ConstraintSet.PARENT_ID, ConstraintSet.TOP)
                connect(nextButton.id, ConstraintSet.BOTTOM, ConstraintSet.PARENT_ID, ConstraintSet.BOTTOM)
                applyTo(this@MonthHeaderView)
            }

            previousButton.setOnClickListener { onPrevious?.invoke() }
            nextButton.setOnClickListener { onNext?.invoke() }

            refresh()
            setupThemeObserver()
        }

        fun setTitle(text: String) { titleLabel.text = text }

        // iOS mantém a seta sempre visível e só reduz a opacidade quando a navegação não é
        // possível (não some): no mês vigente (mais recente) a seta da direita fica esmaecida;
        // no mês mais antigo, a da esquerda.
        fun setPreviousEnabled(enabled: Boolean) {
            previousButton.isEnabled = enabled
            previousButton.alpha = if (enabled) 1f else 0.35f
        }

        fun setNextEnabled(enabled: Boolean) {
            nextButton.isEnabled = enabled
            nextButton.alpha = if (enabled) 1f else 0.35f
        }

        override fun applyTheme(theme: Theme) { refresh() }

        private fun refresh() {
            val scheme = ThemeManager.colorScheme
            val isDark = scheme == ColorScheme.DARK || scheme == ColorScheme.BLACK
            // iOS: primaryColor = isDark ? .white : DSSColors.textPrimary (título + tint dos chevrons)
            val primary = if (isDark) Color.WHITE else DSSColors.textPrimary()
            titleLabel.setTextColor(primary)
            previousButton.setColorFilter(primary, PorterDuff.Mode.SRC_IN)
            nextButton.setColorFilter(primary, PorterDuff.Mode.SRC_IN)
        }

        private fun loadDrawable(vararg names: String): android.graphics.drawable.Drawable? {
            for (name in names) {
                val resId = resources.getIdentifier(name, "drawable", context.packageName)
                if (resId != 0) return AppCompatResources.getDrawable(context, resId)
            }
            return null
        }
    }

    // MARK: - Célula

    private class RechargeHistoryItemRowView(context: Context) : FrameLayout(context), ThemeAware {

        private val container = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        private val iconContainer = FrameLayout(context)
        private val iconImageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(loadDrawable(context, "ic_arrow_up"))
        }
        private val titleLabel = TextView(context).apply {
            textSize = 15f
            typeface = DSSFont.medium(context, 15f).typeface
        }
        private val relativeTimeLabel = TextView(context).apply {
            textSize = 12f
            typeface = DSSFont.regular(context, 12f).typeface
            gravity = Gravity.END
        }
        private val descriptionLabel = TextView(context).apply {
            textSize = 13f
            typeface = DSSFont.regular(context, 13f).typeface
            setSingleLine(false)
        }
        private val validityLabel = TextView(context).apply {
            textSize = 13f
            typeface = DSSFont.regular(context, 13f).typeface
            setSingleLine(false)
        }
        private val detailsLink = TextView(context).apply {
            textSize = 13f
            typeface = DSSFont.medium(context, 13f).typeface
            paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
            text = AppStrings.brand(context, "recharge_history_details_link", "Ver detalhes da recarga")
            isClickable = true
            isFocusable = true
            visibility = View.GONE
        }

        /** Toque no link de detalhes; o adapter troca a cada bind. */
        var onDetailsTap: (() -> Unit)? = null

        /** Linha atual é de recarga com desconto: descrição em verde. */
        private var discounted = false

        init {
            val pad = 16f.dpToPx(context)

            iconContainer.addView(
                iconImageView,
                LayoutParams(16f.dpToPx(context), 16f.dpToPx(context)).apply {
                    gravity = Gravity.CENTER
                },
            )
            container.addView(
                iconContainer,
                LinearLayout.LayoutParams(40f.dpToPx(context), 40f.dpToPx(context)),
            )

            val topRow = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(
                titleLabel,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            topRow.addView(
                relativeTimeLabel,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { marginStart = 8f.dpToPx(context) },
            )

            val textStack = LinearLayout(context).apply { orientation = VERTICAL }
            textStack.addView(
                topRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            textStack.addView(
                descriptionLabel,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = 4f.dpToPx(context) },
            )
            textStack.addView(
                validityLabel,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = 4f.dpToPx(context) },
            )
            textStack.addView(
                detailsLink,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = 4f.dpToPx(context) },
            )
            detailsLink.setOnClickListener { onDetailsTap?.invoke() }
            container.addView(
                textStack,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = 12f.dpToPx(context)
                },
            )

            container.setPadding(pad, pad, pad, pad)
            addView(
                container,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
            )

            refresh()
            setupThemeObserver()
        }

        fun configure(item: Transacao, validityDays: Int, showsValue: Boolean) {
            // A view é reciclada: uma linha que mostrou evento volta ao ícone de recarga.
            iconImageView.setImageDrawable(loadDrawable(context, "ic_arrow_up"))
            relativeTimeLabel.text = RechargeHistoryItemPresenter.relativeTime(item)
            discounted = item.hasDiscount
            if (discounted) {
                // Recarga com cupom: título com o valor cheio, "Pago R$ X - Desconto R$ Y" em
                // verde e o link para o pop-up de detalhes, no lugar da validade.
                titleLabel.text = RechargeHistoryItemPresenter.discountTitle(context, item)
                descriptionLabel.text = RechargeHistoryItemPresenter.discountDescription(context, item)
                validityLabel.text = ""
                validityLabel.visibility = View.GONE
                detailsLink.visibility = View.VISIBLE
            } else {
                titleLabel.text = RechargeHistoryItemPresenter.title(context, item)
                descriptionLabel.text = RechargeHistoryItemPresenter.description(context, item, showsValue)
                validityLabel.text = RechargeHistoryItemPresenter.validity(context, item, validityDays)
                validityLabel.visibility = View.VISIBLE
                detailsLink.visibility = View.GONE
            }
            refresh()
        }

        fun configure(event: RecurrenceEvent, date: Date) {
            val isCardChange = event.eventType.uppercase(Locale.ROOT) == EVENT_CARD_CHANGED
            iconImageView.setImageDrawable(
                loadDrawable(context, if (isCardChange) "dss_creditcard" else "dss_ic_calendar_clock"),
            )
            titleLabel.text = if (isCardChange) {
                AppStrings.brand(context, "recurrence_history_card_changed_title", "Alteração de cartão da programada")
            } else {
                AppStrings.brand(context, "recurrence_history_billing_day_changed_title", "Alteração de data da programada")
            }
            descriptionLabel.text = if (isCardChange) {
                AppStrings.brand(
                    context,
                    "recurrence_history_card_changed_description",
                    "A cobrança da sua programada passou para outro cartão.",
                )
            } else {
                event.description
            }
            relativeTimeLabel.text = RechargeHistoryItemPresenter.relativeTime(date)
            validityLabel.text = ""
            validityLabel.visibility = View.GONE
            detailsLink.visibility = View.GONE
            discounted = false
            refresh()
        }

        override fun applyTheme(theme: Theme) { refresh() }

        private fun refresh() {
            val scheme = ThemeManager.colorScheme
            val isBlack = scheme == ColorScheme.BLACK
            val isDark = scheme == ColorScheme.DARK || isBlack

            // iOS: containerView.backgroundColor = .black ? .black : (isDark ? .secondarySystemBackground : DSSColors.surface)
            val containerBg = when {
                isBlack -> Color.BLACK
                isDark -> Color.rgb(28, 28, 30) // secondarySystemBackground (dark)
                else -> DSSColors.surface()
            }
            // iOS: borderColor = isDark ? systemGray4 : DSSColors.borderDefault
            val borderColor = if (isDark) {
                Color.rgb(58, 58, 60) // systemGray4 (dark)
            } else {
                DSSColors.borderDefault()
            }
            container.background = DrawableFactory.rounded(
                context = context,
                backgroundColor = containerBg,
                cornerRadiusDp = 12f,
                strokeColor = borderColor,
                strokeWidthDp = 1f,
            )
            iconContainer.background = DrawableFactory.rounded(
                context = context,
                backgroundColor = withAlpha(DSSColors.success(), 0.15f),
                cornerRadiusDp = 20f,
            )
            iconImageView.setColorFilter(DSSColors.success(), PorterDuff.Mode.SRC_IN)

            // iOS: primaryColor = isDark ? .white : DSSColors.textPrimary ; secondaryColor = isDark ? .lightGray : DSSColors.textSecondary
            val primary = if (isDark) Color.WHITE else DSSColors.textPrimary()
            val secondary = if (isDark) Color.LTGRAY else DSSColors.textSecondary()
            titleLabel.setTextColor(primary)
            descriptionLabel.setTextColor(if (discounted) DSSColors.success() else primary)
            validityLabel.setTextColor(primary)
            detailsLink.setTextColor(primary)
            relativeTimeLabel.setTextColor(secondary)
        }

        private fun withAlpha(color: Int, alpha: Float): Int {
            val a = (alpha * 255).toInt().coerceIn(0, 255)
            return (a shl 24) or (color and 0x00FFFFFF)
        }

        private fun loadDrawable(context: Context, name: String): android.graphics.drawable.Drawable? {
            val resId = resources.getIdentifier(name, "drawable", context.packageName)
            return if (resId != 0) AppCompatResources.getDrawable(context, resId) else null
        }
    }

    // MARK: - Apresentador (composição de texto)

    private object RechargeHistoryItemPresenter {

        fun title(context: Context, item: Transacao): String = when (item.tipo.uppercase(Locale.getDefault())) {
            "RENOVACAO", "RENOVAÇÃO" -> AppStrings.brand(context, "recharge_history_renewal_type", "Renovação de programada")
            else -> AppStrings.brand(context, "menu_recharge", "Recarga")
        }

        fun description(context: Context, item: Transacao, showsValue: Boolean): String {
            if (!showsValue) return descriptionWithoutValue(context, item)
            // Com cupom, o que interessa ao cliente é o que ele pagou (`vlPago`), não o
            // crédito concedido (`vlCredito`). Sem cupom — ou na v1, que nem devolve o bloco —
            // `vlPago` é null e o valor segue sendo o de sempre. Cupom estornado volta com
            // `vlPago == vlBruto`, então também cai no valor cheio.
            val value = CurrencyFormatter.brl(item.vlPago ?: item.vlCredito)
            val planName = planName(item)
                ?: return AppStrings.brand(context, "recharge_history_renewed_format", "Seu plano no valor de %1\$s foi renovado!", value)
            // Boa parte dos nomes de catálogo já começa com "Plano" ("Plano 40 - Mensal Uber"),
            // e o template padrão produziria "Seu plano Plano 40...". Nesse caso usa a variante
            // sem o substantivo, preservando o nome do catálogo como ele é.
            return if (startsWithPlanNoun(planName)) {
                AppStrings.brand(context, "recharge_history_renewed_named_format", "Seu %1\$s no valor de %2\$s foi renovado!", planName, value)
            } else {
                AppStrings.brand(context, "recharge_history_renewed_with_plan_format", "Seu plano %1\$s no valor de %2\$s foi renovado!", planName, value)
            }
        }

        /** Título da linha com desconto: "Recarga de R$ 40,00" (valor cheio). */
        fun discountTitle(context: Context, item: Transacao): String =
            AppStrings.brand(
                context,
                "recharge_history_discount_title_format",
                "Recarga de %1\$s",
                CurrencyFormatter.brl(item.vlBruto ?: item.vlCredito),
            )

        /** "Pago R$ 35,00 - Desconto R$ 5,00". */
        fun discountDescription(context: Context, item: Transacao): String =
            AppStrings.brand(
                context,
                "recharge_history_discount_description_format",
                "Pago %1\$s - Desconto %2\$s",
                CurrencyFormatter.brl(item.vlPago ?: item.vlCredito),
                CurrencyFormatter.brl(item.vlDesconto ?: 0.0),
            )

        /** Variante de [description] sem o valor, para transações em que `showsValueFor` devolve `false`. */
        private fun descriptionWithoutValue(context: Context, item: Transacao): String {
            val planName = planName(item)
                ?: return AppStrings.brand(context, "recharge_history_renewed_no_value", "Seu plano foi renovado!")
            return if (startsWithPlanNoun(planName)) {
                AppStrings.brand(context, "recharge_history_renewed_named_no_value_format", "Seu %1\$s foi renovado!", planName)
            } else {
                AppStrings.brand(context, "recharge_history_renewed_with_plan_no_value_format", "Seu plano %1\$s foi renovado!", planName)
            }
        }

        /**
         * Nome da oferta recarregada. `noPlano` é o nome de catálogo; `noProduto` é o rótulo
         * do canal (parceiro) e só entra quando o join com `tb_plano` não trouxe nome.
         */
        private fun planName(item: Transacao): String? =
            listOfNotNull(item.noPlano, item.noProduto)
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }

        /**
         * `true` quando o nome já abre com o substantivo "plano" — ignorando caixa e acento,
         * e só como palavra inteira, para não pegar algo como "Planalto".
         */
        private fun startsWithPlanNoun(name: String): Boolean {
            val normalized = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .lowercase(Locale.getDefault())
            if (!normalized.startsWith("plano")) return false
            val next = normalized.getOrNull("plano".length)
            return next == null || next == ' ' || next == 's'
        }

        fun validity(context: Context, item: Transacao, validityDays: Int): String {
            val executionDate = DateParser.parse(item.dtExecucao) ?: return ""
            val cal = Calendar.getInstance().apply {
                time = executionDate
                add(Calendar.DAY_OF_MONTH, validityDays)
            }
            return AppStrings.brand(context, "recharge_history_valid_until_format", "plano válido até %1\$s", DateFormatters.shortBR.format(cal.time))
        }

        fun relativeTime(item: Transacao): String {
            val executionDate = DateParser.parse(item.dtExecucao) ?: return ""
            return relativeTime(executionDate)
        }

        fun relativeTime(executionDate: Date): String {
            val nowMillis = Calendar.getInstance().timeInMillis
            val diffMillis = max(0L, nowMillis - executionDate.time)

            val days = diffMillis / (1000L * 60 * 60 * 24)
            // Acima de 30 dias: mostra em meses ("há 2M").
            if (days >= 30) return "há ${days / 30}M"
            // Entre 1 e 29 dias: mostra em dias ("há 3D").
            if (days >= 1) return "há ${days}D"

            // Menos de um dia: mostra as horas decorridas desde a recarga até agora ("há 5H").
            val hours = diffMillis / (1000L * 60 * 60)
            if (hours >= 1) return "há ${hours}H"

            // Menos de uma hora: mostra os minutos ("há 12min" / "agora").
            val minutes = diffMillis / (1000L * 60)
            return if (minutes >= 1) "há ${minutes}min" else "agora"
        }
    }

    // MARK: - Helpers

    private object DateParser {
        private val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
        )

        private val formatters: List<SimpleDateFormat> = formats.map { fmt ->
            SimpleDateFormat(fmt, Locale("en", "US")).apply {
                timeZone = TimeZone.getTimeZone("America/Sao_Paulo")
                // iOS DateFormatter usa isLenient = true por padrão
                isLenient = true
            }
        }

        fun parse(string: String): Date? {
            if (string.isBlank()) return null
            for (formatter in formatters) {
                try {
                    return formatter.parse(string)
                } catch (_: Exception) {
                    // tenta o próximo formato
                }
            }
            return null
        }
    }

    private object CurrencyFormatter {
        private val formatter = java.text.NumberFormat.getCurrencyInstance(Locale("pt", "BR")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        fun brl(value: Double): String = try {
            formatter.format(value)
        } catch (_: Exception) {
            "R$ $value"
        }
    }

    private object DateFormatters {
        val shortBR: SimpleDateFormat =
            SimpleDateFormat("dd/MM/yy", Locale("pt", "BR"))
    }

    private fun monthTitle(group: MonthGroup): String {
        val mes = group.mes
        val monthName = if (mes.isEmpty()) {
            mes
        } else {
            mes.substring(0, 1).uppercase(Locale.getDefault()) + mes.substring(1)
        }
        val year = yearSuffix(group) ?: return monthName
        return "$monthName/$year"
    }

    private fun yearSuffix(group: MonthGroup): String? {
        for (transacao in group.transacoes) {
            val date = DateParser.parse(transacao.dtExecucao) ?: continue
            val cal = Calendar.getInstance().apply { time = date }
            val year = cal.get(Calendar.YEAR)
            return String.format(Locale.getDefault(), "%02d", year % 100)
        }
        return null
    }
}
