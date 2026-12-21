package it.fido.app.domain

/**
 * Colore principale di una foto della carta. Kotlin puro: riceve i pixel ARGB già letti.
 *
 * - Guarda solo la parte centrale della foto ([MARGIN] tolto da ogni lato): i bordi sono spesso tavolo o mano.
 * - Raggruppa i colori simili (8 livelli per canale) e prende il gruppo più numeroso.
 * - Preferisce i colori vivi: se almeno [MIN_VIVID_SHARE] della zona è colorata, vince il gruppo colorato
 *   più numeroso, anche se il bianco o il nero sono di più (scritte, codice a barre, riflessi).
 * - Il risultato è la media dei pixel del gruppo, opaca.
 */
object DominantColor {

    /** Parte di ogni lato esclusa dall'analisi. */
    const val MARGIN = 0.1

    /** Quota minima di pixel colorati perché un colore vivo prevalga sul bianco, il grigio o il nero. */
    const val MIN_VIVID_SHARE = 0.2

    /** Pixel esaminati al massimo: la foto viene campionata a passo regolare. */
    const val MAX_SAMPLES = 16_384

    /** Saturazione e luminosità minime di un colore vivo, da 0 a 1. */
    private const val MIN_SATURATION = 0.25
    private const val MIN_VALUE = 0.2

    private class Bucket {
        var count = 0
        var red = 0L
        var green = 0L
        var blue = 0L
        var vivid = 0
    }

    /**
     * Colore principale dei [pixels] (righe da [width] pixel, [height] righe), o `null` se la foto è vuota.
     * Pixel trasparenti ignorati.
     */
    fun of(pixels: IntArray, width: Int, height: Int): Int? {
        require(width >= 0 && height >= 0 && pixels.size >= width * height) { "Dimensioni non coerenti con i pixel" }
        if (width == 0 || height == 0) return null

        val left = (width * MARGIN).toInt()
        val top = (height * MARGIN).toInt()
        val right = (width - left).coerceAtLeast(left + 1)
        val bottom = (height - top).coerceAtLeast(top + 1)
        val area = (right - left).toLong() * (bottom - top)
        var step = 1
        while (area / (step.toLong() * step) > MAX_SAMPLES) step++

        val buckets = HashMap<Int, Bucket>()
        var samples = 0
        var vividSamples = 0
        var y = top
        while (y < bottom) {
            var x = left
            while (x < right) {
                val pixel = pixels[y * width + x]
                if (pixel ushr 24 >= OPAQUE_ENOUGH) {
                    val r = pixel shr 16 and 0xFF
                    val g = pixel shr 8 and 0xFF
                    val b = pixel and 0xFF
                    val key = (r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)
                    val bucket = buckets.getOrPut(key) { Bucket() }
                    bucket.count++
                    bucket.red += r
                    bucket.green += g
                    bucket.blue += b
                    samples++
                    if (isVivid(r, g, b)) {
                        bucket.vivid++
                        vividSamples++
                    }
                }
                x += step
            }
            y += step
        }
        if (samples == 0) return null

        val preferVivid = vividSamples >= samples * MIN_VIVID_SHARE
        val chosen = if (preferVivid) {
            buckets.values.filter { it.vivid * 2 > it.count }.maxByOrNull { it.count }
        } else {
            null
        } ?: buckets.values.maxBy { it.count }

        val red = (chosen.red / chosen.count).toInt()
        val green = (chosen.green / chosen.count).toInt()
        val blue = (chosen.blue / chosen.count).toInt()
        return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
    }

    private fun isVivid(r: Int, g: Int, b: Int): Boolean {
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        if (max == 0) return false
        val saturation = (max - min).toDouble() / max
        val value = max / 255.0
        return saturation >= MIN_SATURATION && value >= MIN_VALUE
    }

    /** Alfa minimo di un pixel considerato. */
    private const val OPAQUE_ENOUGH = 128
}
