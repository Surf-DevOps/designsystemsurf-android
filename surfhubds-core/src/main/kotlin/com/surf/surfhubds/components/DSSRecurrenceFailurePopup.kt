package com.surf.surfhubds.components

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import com.surf.surfhubds.font.DSSFont
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.util.AppStrings
import com.surf.surfhubds.util.DrawableFactory
import com.surf.surfhubds.util.dpToPx

/**
 * Pop-up de insucesso na cobrança da recarga programada (DS 7737829414).
 *
 * Card central com X, a mensagem "Não foi possível renovar sua oferta programada no cartão
 * final XX." e até dois botões: "Renove sua oferta em outro cartão" e "Gerar Pix de pagamento".
 * Não fecha tocando fora; o voltar do sistema tem o mesmo efeito do X. Cada ação fecha o
 * pop-up e só então chama o callback.
 *
 * O componente não chama API: quem decide o que cada ação faz é o app.
 */
class DSSRecurrenceFailurePopup : DialogFragment() {

    var lastFour: String? = null
    var showsOtherCardButton: Boolean = true
    var showsPixButton: Boolean = true

    var onClose: (() -> Unit)? = null
    var onRenewWithOtherCard: (() -> Unit)? = null
    var onGeneratePix: (() -> Unit)? = null

    private var cardView: View? = null
    private var isClosing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = false
        // Recriado pelo sistema (rotação/processo): os callbacks foram perdidos e o app volta
        // a decidir se mostra o pop-up ao recarregar a Home. Fecha em vez de ficar sem ação.
        if (savedInstanceState != null && onClose == null) {
            dismissAllowingStateLoss()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        // Voltar = X. `isCancelable = false` impede o cancel padrão; o key listener trata o back.
        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                close(onClose)
                true
            } else {
                keyCode == KeyEvent.KEYCODE_BACK
            }
        }
        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val ctx = requireContext()

        val root = FrameLayout(ctx).apply {
            setBackgroundColor(DSSColors.overlay())
            // Toque fora não fecha (regra: só o X fecha), mas consome o toque.
            isClickable = true
        }

        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = DrawableFactory.rounded(
                context = ctx,
                backgroundColor = DSSColors.surface(),
                cornerRadiusDp = 16f,
            )
            isClickable = true
            val pad = 24f.dpToPx(ctx)
            setPadding(pad, 16f.dpToPx(ctx), pad, pad)
        }
        root.addView(
            card,
            FrameLayout.LayoutParams(320f.dpToPx(ctx), FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            },
        )
        cardView = card

        val closeButton = ImageButton(ctx).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setBackgroundColor(Color.TRANSPARENT)
            setColorFilter(DSSColors.textPrimary())
            contentDescription = AppStrings.brand(ctx, "recurrence_failure_popup_close", "Fechar")
            setOnClickListener { close(onClose) }
        }
        card.addView(
            closeButton,
            LinearLayout.LayoutParams(32f.dpToPx(ctx), 32f.dpToPx(ctx)).apply {
                gravity = Gravity.END
            },
        )

        val digits = lastFour?.trim().orEmpty()
        val message = if (digits.isNotEmpty()) {
            AppStrings.brand(
                ctx,
                "recurrence_failure_popup_message_format",
                "Não foi possível renovar sua oferta programada no cartão final %1\$s.",
                digits,
            )
        } else {
            AppStrings.brand(
                ctx,
                "recurrence_failure_popup_message",
                "Não foi possível renovar sua oferta programada.",
            )
        }
        val messageLabel = TextView(ctx).apply {
            text = message
            gravity = Gravity.CENTER
            textSize = 16f
            typeface = DSSFont.medium(ctx, 16f).typeface
            setTextColor(DSSColors.textPrimary())
        }
        card.addView(
            messageLabel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 8f.dpToPx(ctx) },
        )

        if (showsOtherCardButton) {
            val otherCard = DSSPrincipalButton(ctx).apply {
                text = AppStrings.brand(
                    ctx,
                    "recurrence_failure_popup_other_card",
                    "Renove sua oferta em outro cartão",
                )
                onTap = { close(onRenewWithOtherCard) }
            }
            card.addView(
                otherCard,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 50f.dpToPx(ctx)).apply {
                    topMargin = 24f.dpToPx(ctx)
                },
            )
        }

        if (showsPixButton) {
            val pix = DSSPrincipalButton(ctx).apply {
                text = AppStrings.brand(
                    ctx,
                    "recurrence_failure_popup_generate_pix",
                    "Gerar Pix de pagamento",
                )
                onTap = { close(onGeneratePix) }
            }
            card.addView(
                pix,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 50f.dpToPx(ctx)).apply {
                    topMargin = (if (showsOtherCardButton) 12f else 24f).dpToPx(ctx)
                },
            )
        }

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

    /** Fecha (fade-out) e chama [action] uma única vez, mesmo com toques repetidos. */
    private fun close(action: (() -> Unit)?) {
        if (isClosing) return
        isClosing = true
        val finish = {
            dismissAllowingStateLoss()
            action?.invoke()
        }
        val card = cardView
        if (card == null) {
            finish()
            return
        }
        card.animate().alpha(0f).setDuration(150L).withEndAction { finish() }.start()
    }

    companion object {
        private const val TAG = "DSSRecurrenceFailurePopup"

        /**
         * Apresenta o pop-up. Devolve `null` (sem exibir) se a activity estiver finalizando,
         * com estado já salvo ou se já houver um pop-up igual aberto.
         */
        fun present(
            activity: FragmentActivity,
            lastFour: String?,
            showsOtherCardButton: Boolean,
            showsPixButton: Boolean,
            onClose: () -> Unit,
            onRenewWithOtherCard: () -> Unit,
            onGeneratePix: () -> Unit,
        ): DSSRecurrenceFailurePopup? {
            if (activity.isFinishing || activity.isDestroyed) return null
            val fm = activity.supportFragmentManager
            if (fm.isStateSaved) return null
            if (fm.findFragmentByTag(TAG) != null) return null
            val popup = DSSRecurrenceFailurePopup().apply {
                this.lastFour = lastFour
                this.showsOtherCardButton = showsOtherCardButton
                this.showsPixButton = showsPixButton
                this.onClose = onClose
                this.onRenewWithOtherCard = onRenewWithOtherCard
                this.onGeneratePix = onGeneratePix
            }
            popup.show(fm, TAG)
            return popup
        }
    }
}
