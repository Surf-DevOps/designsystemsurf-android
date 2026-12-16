package com.surf.surfhubds.components

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import com.surf.surfhubds.font.DSSFont
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.util.AppStrings
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx
import java.text.NumberFormat
import java.util.Locale

/**
 * Pop-up "Detalhes da recarga" de uma recarga paga com cupom de desconto.
 *
 * Card central com o tipo da recarga, o selo "Pagamento aprovado", o valor cheio, o desconto
 * aplicado, o total pago, o quanto o cliente economizou e, quando o app sabe, a forma de
 * pagamento. Fecha pelo botão "Fechar", tocando fora ou pelo voltar do sistema.
 *
 * Aberto pelo [DSSRechargeHistoryView] no link "Ver detalhes da recarga"; o app também pode
 * abrir direto com [present].
 */
class DSSRechargeDetailsPopup : DialogFragment() {

    /** Dados exibidos. Todos os valores em reais. */
    data class Model(
        /** Subtítulo: "Recarga" ou "Renovação de programada". */
        val subtitle: String,
        /** Valor cheio da recarga, antes do cupom. */
        val grossValue: Double,
        /** Soma dos descontos aplicados. */
        val discountValue: Double,
        /** O que o cliente pagou. */
        val paidValue: Double,
        /** Ex.: "Cartão de crédito • Final 0000". `null` esconde a seção. */
        val paymentMethod: String? = null,
    )

    var model: Model? = null

    private var cardView: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Recriado pelo sistema sem o modelo (rotação/processo): fecha em vez de abrir vazio.
        if (savedInstanceState != null && model == null) dismissAllowingStateLoss()
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog =
        super.onCreateDialog(savedInstanceState).apply { setCanceledOnTouchOutside(true) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()
        val m = model ?: return View(ctx)

        val root = FrameLayout(ctx).apply {
            setBackgroundColor(DSSColors.overlay())
            setOnClickListener { dismissAllowingStateLoss() }
        }

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = DrawableFactory.rounded(
                context = ctx,
                backgroundColor = DSSColors.surface(),
                cornerRadiusDp = 16f,
            )
            // Consome o toque para não fechar ao tocar no card.
            isClickable = true
            val pad = 20f.dpToPx(ctx)
            setPadding(pad, 24f.dpToPx(ctx), pad, pad)
        }
        root.addView(
            card,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
                val side = 24f.dpToPx(ctx)
                setMargins(side, 0, side, 0)
            },
        )
        cardView = card

        val primary = DSSColors.textPrimary()
        val secondary = DSSColors.textSecondary()
        val success = DSSColors.success()

        card.addView(
            text(ctx, AppStrings.brand(ctx, "recharge_details_title", "Detalhes da recarga"), 18f, primary, bold = true),
            matchWrap(),
        )
        card.addView(text(ctx, m.subtitle, 13f, secondary), matchWrap(top = 4f, ctx = ctx))

        val badge = text(
            ctx,
            AppStrings.brand(ctx, "recharge_details_status_approved", "Pagamento aprovado"),
            12f,
            success,
            medium = true,
        ).apply {
            background = DrawableFactory.rounded(
                context = ctx,
                backgroundColor = ColorUtils.setAlphaComponent(success, 0x26),
                cornerRadiusDp = 12f,
            )
            val h = 10f.dpToPx(ctx)
            val v = 4f.dpToPx(ctx)
            setPadding(h, v, h, v)
        }
        card.addView(
            badge,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = 8f.dpToPx(ctx) },
        )

        card.addView(
            valueRow(ctx, AppStrings.brand(ctx, "recharge_details_value", "Valor da recarga"), brl(m.grossValue), primary),
            matchWrap(top = 20f, ctx = ctx),
        )
        card.addView(
            valueRow(
                ctx,
                AppStrings.brand(ctx, "recharge_details_discount", "Desconto aplicado"),
                "− " + brl(m.discountValue),
                success,
            ),
            matchWrap(top = 12f, ctx = ctx),
        )

        card.addView(
            View(ctx).apply { setBackgroundColor(DSSColors.divider()) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1f.dpToPx(ctx).coerceAtLeast(1))
                .apply { topMargin = 16f.dpToPx(ctx) },
        )

        val totalRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                text(ctx, AppStrings.brand(ctx, "recharge_details_total_paid", "Total pago"), 15f, primary, medium = true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(text(ctx, brl(m.paidValue), 22f, primary, bold = true))
        }
        card.addView(totalRow, matchWrap(top = 16f, ctx = ctx))

        val savedText = text(
            ctx,
            AppStrings.brand(
                ctx,
                "recharge_details_saved_format",
                "Você economizou %1\$s nesta compra.",
                brl(m.discountValue),
            ),
            12f,
            success,
        ).apply {
            background = DrawableFactory.rounded(
                context = ctx,
                backgroundColor = ColorUtils.setAlphaComponent(success, 0x1A),
                cornerRadiusDp = 8f,
            )
            val p = 12f.dpToPx(ctx)
            setPadding(p, p, p, p)
        }
        card.addView(savedText, matchWrap(top = 20f, ctx = ctx))

        m.paymentMethod?.takeIf { it.isNotBlank() }?.let { method ->
            card.addView(
                text(ctx, AppStrings.brand(ctx, "recharge_details_payment_method", "Forma de pagamento"), 12f, secondary),
                matchWrap(top = 20f, ctx = ctx),
            )
            card.addView(text(ctx, method, 13f, primary, medium = true), matchWrap(top = 4f, ctx = ctx))
        }

        val closeButton = DSSPrincipalButton(ctx).apply {
            text = AppStrings.brand(ctx, "recharge_details_close", "Fechar")
            onTap = { dismissAllowingStateLoss() }
        }
        card.addView(
            closeButton,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 50f.dpToPx(ctx))
                .apply { topMargin = 20f.dpToPx(ctx) },
        )

        return root
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.let { win ->
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        cardView?.let { card ->
            card.alpha = 0f
            card.scaleX = 0.95f
            card.scaleY = 0.95f
            card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180L).start()
        }
    }

    override fun onDestroyView() {
        cardView?.animate()?.cancel()
        cardView = null
        super.onDestroyView()
    }

    private fun valueRow(ctx: android.content.Context, label: String, value: String, color: Int): View =
        LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text(ctx, label, 13f, color), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(text(ctx, value, 13f, color, medium = true))
        }

    private fun text(
        ctx: android.content.Context,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false,
        medium: Boolean = false,
    ): TextView = TextView(ctx).apply {
        text = value
        textSize = size
        typeface = when {
            bold -> DSSFont.bold(ctx, size).typeface
            medium -> DSSFont.medium(ctx, size).typeface
            else -> DSSFont.regular(ctx, size).typeface
        }
        setTextColor(color)
    }

    private fun matchWrap(top: Float = 0f, ctx: android.content.Context? = null) =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            if (ctx != null) topMargin = top.dpToPx(ctx)
        }

    companion object {
        private const val TAG = "DSSRechargeDetailsPopup"

        private val currency = NumberFormat.getCurrencyInstance(Locale("pt", "BR")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

        internal fun brl(value: Double): String = currency.format(value)

        /**
         * Apresenta o pop-up. Devolve `null` (sem exibir) se a activity estiver finalizando,
         * com estado já salvo ou se já houver um pop-up igual aberto.
         */
        fun present(activity: FragmentActivity, model: Model): DSSRechargeDetailsPopup? {
            if (activity.isFinishing || activity.isDestroyed) return null
            val fm = activity.supportFragmentManager
            if (fm.isStateSaved) return null
            if (fm.findFragmentByTag(TAG) != null) return null
            val popup = DSSRechargeDetailsPopup().apply { this.model = model }
            popup.show(fm, TAG)
            return popup
        }
    }
}
