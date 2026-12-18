package com.surf.surfhubds.components

import android.graphics.Color
import androidx.annotation.ColorInt
import androidx.core.graphics.ColorUtils
import com.surf.surfhubds.theme.DSSColors
import com.surf.surfhubds.theme.ThemeManager
import com.surf.surfhubds.tokens.ColorScheme

/**
 * Cores de destaque das telas de oferta (selos, "Economia de", linha em destaque). O destaque é a
 * cor `secondary` da brand; onde ela some no fundo (brands com secondary branco), usa a `primary`
 * e, se nem ela aparece, o contraste do fundo. Nos temas escuros a exigência é maior: lá a `secondary`
 * costuma ser um tom escuro, que some no fundo preto.
 */
internal object DSSOfferColors {

    @ColorInt fun accent(@ColorInt on: Int = DSSColors.background()): Int {
        val secondary = DSSColors.secondary()
        return if (ColorUtils.calculateContrast(opaque(secondary), opaque(on)) >= minContrast()) secondary else fallback(on)
    }

    /** Fundo suave do destaque, para o texto escuro por cima. */
    @ColorInt fun accentSoft(): Int = ColorUtils.setAlphaComponent(accent(), 0x33)

    /** Fundo suave da cor principal (pílulas e botões neutros). */
    @ColorInt fun primarySoft(): Int = ColorUtils.setAlphaComponent(strong(), 0x18)

    /** Títulos e valores: `primary`, ou o texto comum quando ela não se lê no fundo. */
    @ColorInt fun strong(): Int {
        val primary = DSSColors.primary()
        return if (ColorUtils.calculateContrast(opaque(primary), opaque(DSSColors.background())) >= TEXT_CONTRAST) primary else DSSColors.textPrimary()
    }

    /**
     * Fundo do card-resumo da oferta: a `primary`. Nos temas escuros com `primary` branca (Uber, Fluxo)
     * usa o fundo dos cards neutros, para não virar um bloco branco no meio da tela preta.
     */
    @ColorInt fun summaryFill(): Int {
        val primary = opaque(DSSColors.primary())
        val glaring = ThemeManager.colorScheme != ColorScheme.LIGHT && DSSColors.contrastOn(primary) == Color.BLACK
        return if (glaring) opaque(DSSColors.cardBackground()) else primary
    }

    private fun minContrast(): Double = if (ThemeManager.colorScheme == ColorScheme.LIGHT) MIN_CONTRAST else TEXT_CONTRAST

    @ColorInt private fun fallback(@ColorInt on: Int): Int {
        val strong = strong()
        return if (ColorUtils.calculateContrast(opaque(strong), opaque(on)) >= MIN_CONTRAST) strong else DSSColors.contrastOn(opaque(on))
    }

    @ColorInt private fun opaque(@ColorInt color: Int): Int = ColorUtils.setAlphaComponent(color, 0xFF)

    private const val MIN_CONTRAST = 1.3
    private const val TEXT_CONTRAST = 3.0
}
