package com.surf.surfhubds.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.appcompat.widget.AppCompatButton
import com.surf.surfhubds.font.DSSFont
import com.surf.surfhubds.security.SurfSecureStorage
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.Theme
import com.surf.surfhubds.theme.ThemeAware
import com.surf.surfhubds.theme.ThemeManager
import com.surf.surfhubds.theme.setupThemeObserver
import com.surf.surfhubds.tokens.ColorScheme
import com.surf.surfhubds.util.AppStrings
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import java.util.concurrent.TimeUnit

/**
 * Port do `DSSPixPendentCardView` do iOS.
 *
 * Card de PIX pendente com duas variantes:
 *  - `collapsible = true`: header com chevron, ao tocar expande revelando o resumo
 *    da compra e botão de copiar código.
 *  - `collapsible = false`: card simples já totalmente expandido.
 *
 * Persiste estado em `SharedPreferences` (prefix `DSSPixPendentCard_*` ou
 * `DSSPixSimpleCard_*`) para reaparecer enquanto o timer não expirar.
 */
class DSSPixPendentCardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    collapsible: Boolean = true,
) : FrameLayout(context, attrs, defStyleAttr), ThemeAware {

    /** Disparado quando o timer chega a zero. */
    var onTimeout: (() -> Unit)? = null

    /** Disparado ao tocar no card. */
    var onCardTapped: (() -> Unit)? = null

    private val collapsible: Boolean = collapsible
    private val prefsPrefix: String =
        if (collapsible) "DSSPixPendentCard" else "DSSPixSimpleCard"

    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    private val headerRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val iconImageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val titleLabel = TextView(context).apply {
        text = AppStrings.brand(context, "pix_pendent_title", "Recarga com pagamento pendente")
        maxLines = 1
    }
    private val expandButton = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
    }
    private val timeLabel = TextView(context).apply { text = "00:00:00" }
    private val subtitleLabel = TextView(context).apply {
        text = AppStrings.brand(context, "pix_pendent_finish_link", "clique aqui para finalizar sua recarga")
        textSize = 11f
        typeface = DSSFont.light(context, 11f).typeface
    }

    private val resumeCard = DSSResumeCard(context).apply {
        setCategoryLabels(
            number = AppStrings.brand(context, "resume_card_number", "Número"),
            offer = AppStrings.brand(context, "resume_card_offer", "Oferta"),
            price = AppStrings.brand(context, "resume_card_price", "Valor"),
        )
    }
    private val separator = View(context)
    private val copyButton = AppCompatButton(context).apply {
        text = AppStrings.brand(context, "pix_payment_copy_code", "Copiar código")
        textSize = 16f
        typeface = DSSFont.medium(context, 16f).typeface
        isAllCaps = false
    }

    /** Pix icon — opcionalmente injetado pela app (ImageLoader nativo). */
    var pixIcon: Drawable? = null
        set(value) { field = value; iconImageView.setImageDrawable(value) }

    var cornerRadiusDp: Float = 12f
        set(value) { field = value; refresh() }

    private var msisdn: String? = null
    private var offer: String? = null
    private var priceInCents: Int? = null
    private var pixCode: String? = null
    private var customTitle: String? = null

    // Overrides de estilo (via configureStyle) — preservados em trocas de tema.
    @ColorInt
    private var titleColorOverride: Int? = null
    @ColorInt
    private var buttonColorOverride: Int? = null

    private var targetTimestamp: Long? = null
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            updateTimer()
            if (targetTimestamp != null) handler.postDelayed(this, 1_000L)
        }
    }

    private var isExpanded: Boolean = false

    private val secure by lazy { SurfSecureStorage.get(context) }

    private val prefs: SharedPreferences by lazy {
        context.applicationContext.getSharedPreferences(prefsPrefix, Context.MODE_PRIVATE)
    }

    init {
        visibility = View.GONE
        setupView()
        refresh()
        setupThemeObserver()
        loadPersistedData()
    }

    private fun setupView() {
        addView(
            container,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
        val pad = if (collapsible) 20f.dpToPx(context) else 16f.dpToPx(context)
        container.setPadding(pad, pad, pad, pad)

        // Header row
        val iconSize = if (collapsible) 30f.dpToPx(context) else 24f.dpToPx(context)
        headerRow.addView(
            iconImageView,
            LinearLayout.LayoutParams(iconSize, iconSize).apply {
                marginEnd = (if (collapsible) 12f else 8f).dpToPx(context)
            },
        )

        titleLabel.textSize = if (collapsible) 13f else 14f
        titleLabel.typeface = DSSFont.medium(
            context,
            if (collapsible) 13f else 14f,
        ).typeface
        headerRow.addView(
            titleLabel,
            LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f,
            ),
        )

        if (collapsible) {
            expandButton.setImageResource(com.surf.surfhubds.R.drawable.dss_ic_chevron_down)
            // iOS: expandButton.tintColor = .systemGray (#8E8E93)
            expandButton.setColorFilter(SYSTEM_GRAY)
            headerRow.addView(
                expandButton,
                LinearLayout.LayoutParams(24f.dpToPx(context), 24f.dpToPx(context)).apply {
                    marginStart = 12f.dpToPx(context)
                },
            )
        }

        container.addView(
            headerRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        // Time label
        timeLabel.textSize = if (collapsible) 16f else 14f
        timeLabel.typeface = if (collapsible) {
            DSSFont.bold(context, 16f).typeface
        } else {
            DSSFont.medium(context, 14f).typeface
        }
        container.addView(
            timeLabel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                topMargin = if (collapsible) 16f.dpToPx(context) else 8f.dpToPx(context)
            },
        )

        if (collapsible) {
            container.addView(
                subtitleLabel,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = 8f.dpToPx(context) },
            )
        }

        if (!collapsible) resumeCard.borderWidthDp = 0f
        // iOS: título do resumo em medium 12 nos dois modos (collapsible e simples).
        resumeCard.titleFont = DSSFont.medium(context, 12f).typeface
        container.addView(
            resumeCard,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = if (collapsible) pad else 0 },
        )

        if (collapsible) {
            container.addView(
                separator,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    1f.dpToPx(context),
                ).apply { topMargin = pad },
            )
        }

        container.addView(
            copyButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                50f.dpToPx(context),
            ).apply { topMargin = if (collapsible) pad else 20f.dpToPx(context) },
        )

        // Gestures
        container.setOnClickListener {
            if (collapsible) toggleExpanded()
            onCardTapped?.invoke()
        }
        expandButton.setOnClickListener { toggleExpanded() }
        copyButton.setOnClickListener { onCopyTapped() }

        if (collapsible) updateExpandedState(animate = false)

        if (pixIcon == null) iconImageView.setImageDrawable(PaymentMethodImages.pixIcon(context))
    }

    /**
     * Configura o card com os dados do PIX pendente.
     * Define o tempo em segundos que será convertido para formato HH:MM:SS.
     *
     * @param showTimer espelha o parâmetro do iOS (sem efeito visual: o timer
     *   é sempre exibido em ambas as plataformas).
     */
    fun configure(
        title: String? = null,
        msisdn: String,
        offer: String,
        priceInCents: Int,
        durationInSeconds: Int,
        pixCode: String? = null,
        showTimer: Boolean = false,
    ) {
        if (durationInSeconds <= 0) {
            visibility = View.GONE
            clearPersistedData()
            return
        }
        // iOS `configure` apenas armazena o title e o repassa ao resumeCard;
        // NÃO altera o titleLabel do header (isso é feito só por configureStyle).
        this.customTitle = title
        this.msisdn = msisdn
        this.offer = offer
        this.priceInCents = priceInCents
        this.pixCode = pixCode

        resumeCard.configure(title = title, number = msisdn, offer = offer, priceInCents = priceInCents)
        targetTimestamp = System.currentTimeMillis() +
            TimeUnit.SECONDS.toMillis(durationInSeconds.toLong())

        visibility = View.VISIBLE
        savePersistedData()
        startTimer()
    }

    /** Configura o card com estilo customizado. */
    fun configureStyle(
        titleText: String? = null,
        @ColorInt titleColor: Int? = null,
        buttonTitle: String? = null,
        @ColorInt buttonColor: Int? = null,
    ) {
        titleText?.let { titleLabel.text = it }
        titleColor?.let {
            titleColorOverride = it
            titleLabel.setTextColor(it)
        }
        buttonTitle?.let { copyButton.text = it }
        buttonColor?.let {
            buttonColorOverride = it
            copyButton.setTextColor(it)
            copyButton.background = DrawableFactory.rounded(
                context = context,
                backgroundColor = Color.TRANSPARENT,
                cornerRadiusDp = 25f,
                strokeColor = it,
                strokeWidthDp = 2f,
            )
        }
    }

    fun setCopyButtonVisible(visible: Boolean) {
        copyButton.visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun setResumeCardVisible(visible: Boolean) {
        resumeCard.visibility = if (visible) View.VISIBLE else View.GONE
    }

    /** Expande o card (apenas se [collapsible]). */
    fun expand() { if (collapsible && !isExpanded) toggleExpanded() }

    /** Colapsa o card. */
    fun collapse() { if (collapsible && isExpanded) toggleExpanded() }

    fun hasPendingPix(): Boolean = prefs.getBoolean(KEY_IS_PENDING, false)

    fun clearData() {
        // iOS clearData() apenas limpa os dados persistidos; não esconde a view.
        clearPersistedData()
    }

    fun stopTimer() {
        handler.removeCallbacks(tick)
        targetTimestamp = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        handler.removeCallbacks(tick)
    }

    override fun applyTheme(theme: Theme) { refresh() }

    private fun toggleExpanded() {
        if (!collapsible) return
        isExpanded = !isExpanded
        updateExpandedState(animate = true)
    }

    private fun updateExpandedState(animate: Boolean) {
        if (!collapsible) return
        val show = isExpanded
        separator.visibility = if (show) View.VISIBLE else View.GONE
        resumeCard.visibility = if (show) View.VISIBLE else View.GONE
        copyButton.visibility = if (show) View.VISIBLE else View.GONE

        if (animate) {
            expandButton.animate().rotation(if (show) 180f else 0f).setDuration(300).start()
        } else {
            expandButton.rotation = if (show) 180f else 0f
        }
    }

    private fun refresh() {
        // Espelha setupContainerView() do iOS: backgroundColor = .systemBackground
        // (branco/preto), cornerRadius 12 e sombra (offset 0,2 / opacity 0.1 / radius 4)
        // — SEM borda. A sombra vira elevation no Android.
        val isDark = ThemeManager.colorScheme == ColorScheme.DARK ||
            ThemeManager.colorScheme == ColorScheme.BLACK
        background = DrawableFactory.rounded(
            context = context,
            backgroundColor = if (isDark) Color.BLACK else Color.WHITE,
            cornerRadiusDp = cornerRadiusDp,
            // Borda sutil systemGray4 (light #D1D1D6 / dark #3A3A3C), 1pt.
            strokeColor = if (isDark) SYSTEM_GRAY4_DARK else SYSTEM_GRAY4_LIGHT,
            strokeWidthDp = 1f,
        )
        elevation = 2f.dpToPx(context).toFloat()

        // iOS: título e botão usam o vermelho fixo UIColor(0.65, 0.16, 0.16) — não o
        // token error da brand.
        titleLabel.setTextColor(titleColorOverride ?: PENDING_RED)
        // iOS: timeLabel é textPrimary no collapsible e .black no modo simples.
        timeLabel.setTextColor(if (collapsible) DSSColors.textPrimary() else Color.BLACK)
        subtitleLabel.setTextColor(DSSColors.textSecondary())
        // iOS: separator = .systemGray5.
        separator.setBackgroundColor(if (isDark) SYSTEM_GRAY5_DARK else SYSTEM_GRAY5_LIGHT)

        val buttonColor = buttonColorOverride ?: PENDING_RED
        copyButton.setTextColor(buttonColor)
        copyButton.background = DrawableFactory.rounded(
            context = context,
            backgroundColor = Color.TRANSPARENT,
            cornerRadiusDp = 25f,
            strokeColor = buttonColor,
            strokeWidthDp = 2f,
        )
    }

    private fun startTimer() {
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun updateTimer() {
        val target = targetTimestamp ?: return
        val now = System.currentTimeMillis()
        val remaining = target - now
        if (remaining <= 0) {
            handler.removeCallbacks(tick)
            targetTimestamp = null
            timeLabel.text = "00:00:00"
            visibility = View.GONE
            clearPersistedData()
            onTimeout?.invoke()
        } else {
            val totalSeconds = remaining / 1000
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            timeLabel.text = String.format("%02d:%02d:%02d", hours, minutes, seconds)
        }
    }

    private fun onCopyTapped() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Pix", pixCode ?: AppStrings.brand(context, "pix_code_copied_clipboard_label", "Código PIX copiado")))

        val originalText = copyButton.text
        copyButton.text = AppStrings.brand(context, "pix_copied", "Pix copiado")
        copyButton.isEnabled = false
        handler.postDelayed({
            copyButton.text = originalText
            copyButton.isEnabled = true
        }, 2_000L)
    }

    // MARK: Persistence

    private fun savePersistedData() {
        secure.putString(prefs, KEY_MSISDN, msisdn)
        secure.putString(prefs, KEY_OFFER, offer)
        secure.putString(prefs, KEY_PIX_CODE, pixCode)
        prefs.edit().apply {
            putBoolean(KEY_IS_PENDING, true)
            putLong(KEY_TARGET, targetTimestamp ?: 0L)
            putInt(KEY_PRICE, priceInCents ?: 0)
            apply()
        }
    }

    private fun loadPersistedData() {
        if (!prefs.getBoolean(KEY_IS_PENDING, false)) return
        val savedTarget = prefs.getLong(KEY_TARGET, 0L)
        if (savedTarget <= System.currentTimeMillis()) {
            clearPersistedData()
            return
        }
        targetTimestamp = savedTarget
        msisdn = secure.getString(prefs, KEY_MSISDN)
        offer = secure.getString(prefs, KEY_OFFER)
        priceInCents = prefs.getInt(KEY_PRICE, 0)
        pixCode = secure.getString(prefs, KEY_PIX_CODE)

        val m = msisdn
        val o = offer
        val p = priceInCents
        if (m != null && o != null && p != null) {
            resumeCard.configure(title = customTitle ?: "", number = m, offer = o, priceInCents = p)
            visibility = View.VISIBLE
            startTimer()
        } else {
            clearPersistedData()
        }
    }

    private fun clearPersistedData() {
        secure.putString(prefs, KEY_MSISDN, null)
        secure.putString(prefs, KEY_OFFER, null)
        secure.putString(prefs, KEY_PIX_CODE, null)
        prefs.edit().clear().apply()
        targetTimestamp = null
        msisdn = null
        offer = null
        priceInCents = null
        pixCode = null
    }

    /**
     * Configura usando dados persistidos quando existirem.
     * Se já há dados persistidos válidos, mantém o estado.
     */
    fun configureWithPersistence(
        msisdn: String? = null,
        offer: String? = null,
        priceInCents: Int? = null,
        durationInSeconds: Int? = null,
        pixCode: String? = null,
    ) {
        if (hasPendingPix()) return
        if (msisdn == null || offer == null || priceInCents == null) return
        val duration = durationInSeconds ?: (6 * 60 * 60)
        if (duration <= 0) {
            visibility = View.GONE
            return
        }
        configure(
            msisdn = msisdn,
            offer = offer,
            priceInCents = priceInCents,
            durationInSeconds = duration,
            pixCode = pixCode,
        )
    }

    companion object {
        /** iOS: UIColor(red: 0.65, green: 0.16, blue: 0.16) — vermelho do PIX pendente. */
        private const val PENDING_RED = 0xFFA62929.toInt()

        /** iOS: UIColor.systemGray (#8E8E93) — tint do chevron. */
        private const val SYSTEM_GRAY = 0xFF8E8E93.toInt()

        /** iOS: UIColor.systemGray5 (light #E5E5EA / dark #2C2C2E). */
        private const val SYSTEM_GRAY5_LIGHT = 0xFFE5E5EA.toInt()
        private const val SYSTEM_GRAY5_DARK = 0xFF2C2C2E.toInt()

        /** iOS: UIColor.systemGray4 (light #D1D1D6 / dark #3A3A3C) — borda sutil do card. */
        private const val SYSTEM_GRAY4_LIGHT = 0xFFD1D1D6.toInt()
        private const val SYSTEM_GRAY4_DARK = 0xFF3A3A3C.toInt()

        private const val KEY_IS_PENDING = "isPixPending"
        private const val KEY_TARGET = "targetDate"
        private const val KEY_MSISDN = "msisdn"
        private const val KEY_OFFER = "offer"
        private const val KEY_PRICE = "priceInCents"
        private const val KEY_PIX_CODE = "pixCode"

        @JvmStatic
        fun defaultStyle(context: Context, collapsible: Boolean = false): DSSPixPendentCardView {
            return DSSPixPendentCardView(context, collapsible = collapsible).apply {
                cornerRadiusDp = 12f
            }
        }
    }
}
