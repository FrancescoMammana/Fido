package it.fido.app.barcode

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import kotlin.math.min

/**
 * Disegna le cifre stampate sotto le barre dentro i riquadri già calcolati da [LinearStandard].
 * È l'unica parte del bitmap che usa Canvas: il testo sta solo nei riquadri, mai sulle barre.
 */
internal object CodeDigits {

    /** Dimensione di prova del testo, per misurare il rapporto tra larghezza e altezza. */
    private const val PROBE_SIZE = 100f

    /** Margine di sicurezza sulla dimensione, perché le misure del testo sono arrotondate. */
    private const val FIT_MARGIN = 0.95f

    fun draw(bitmap: Bitmap, boxes: List<LinearStandard.DigitBox>) {
        if (boxes.isEmpty()) return
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.LEFT
        }
        val ink = Rect()
        for (box in boxes) {
            val boxWidth = box.right - box.left
            val boxHeight = box.bottom - box.top
            if (box.text.isEmpty() || boxWidth <= 0 || boxHeight <= 0) continue

            // Il testo si riduce finché sta nel riquadro in larghezza e in altezza.
            paint.textSize = PROBE_SIZE
            paint.getTextBounds(box.text, 0, box.text.length, ink)
            val probeWidth = paint.measureText(box.text)
            val probeHeight = ink.height().coerceAtLeast(1)
            paint.textSize = FIT_MARGIN * min(
                PROBE_SIZE * boxWidth / probeWidth,
                PROBE_SIZE * boxHeight / probeHeight,
            )

            paint.getTextBounds(box.text, 0, box.text.length, ink)
            val width = paint.measureText(box.text)
            val x = box.left + (boxWidth - width) / 2f
            // Le cifre si centrano nel riquadro in altezza, misurando solo l'inchiostro.
            val y = box.top + (boxHeight - ink.height()) / 2f - ink.top
            canvas.drawText(box.text, x, y, paint)
        }
    }
}
