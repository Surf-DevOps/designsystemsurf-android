package com.surf.surfhubds.util

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextPaint
import android.text.style.MetricAffectingSpan
import com.surf.surfhubds.font.DSSFont

/** Troca a fonte do trecho (o `StyleSpan` só engrossa a fonte atual artificialmente). */
private class FaceSpan(private val face: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(paint: TextPaint) { paint.typeface = face }
    override fun updateMeasureState(paint: TextPaint) { paint.typeface = face }
}

/** "Até o pagamento, **você e mais 3 pessoas** ficam sem internet": o que está entre `**` sai em negrito. */
fun String.dssBold(context: Context): CharSequence {
    val parts = split("**")
    if (parts.size < 3) return this
    val face = DSSFont.bold(context, 14f).typeface
    return SpannableStringBuilder().apply {
        parts.forEachIndexed { index, part ->
            val start = length
            append(part)
            if (index % 2 == 1) setSpan(FaceSpan(face), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
