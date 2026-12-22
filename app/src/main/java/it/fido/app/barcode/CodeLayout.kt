package it.fido.app.barcode

import com.google.zxing.common.BitMatrix
import it.fido.app.barcode.CodeBitmap.Fit
import it.fido.app.barcode.CodeBitmap.ModuleLimit
import it.fido.app.barcode.CodeBitmap.Orientation
import it.fido.app.domain.CodeFormat
import kotlin.math.ceil

/**
 * Decisione sulla tessera in cima alla schermata del codice. Funzioni pure, senza Compose: la
 * tessera c'è solo se non toglie niente al codice.
 *
 * Il codice ha la precedenza: con la tessera il codice deve avere la stessa disposizione (orizzontale
 * o ruotata), lo stesso fattore intero che avrebbe senza tessera e, se è un lineare orizzontale,
 * barre alte almeno 1,5 cm oppure quanto senza tessera. Altrimenti la tessera non si mostra.
 */
object CodeLayout {

    /** Altezza minima delle barre di un lineare orizzontale con la tessera, in millimetri. */
    const val MIN_BAR_MM = 15.0

    /** Rapporto larghezza / altezza della tessera 1,6, come frazione 8/5: altezza = larghezza × 5 / 8. */
    private const val TILE_RATIO_NUMERATOR = 8
    private const val TILE_RATIO_DENOMINATOR = 5

    /** La tessera occupa al più questa quota dello spazio disponibile, in percentuale. */
    private const val TILE_MAX_PERCENT = 30

    /**
     * Esito della pianificazione: se la tessera si mostra e la sua altezza; la disposizione del codice
     * ([codeFit], `null` se non entra); il margine sopra il codice, l'altezza del riquadro e se il numero
     * grande si mostra ([showNumber]: falso solo per un EAN-13 con le cifre già sotto le barre).
     */
    data class Plan(
        val showTile: Boolean,
        val tileHeightPx: Int,
        val codeFit: Fit?,
        val topGapPx: Int,
        val frameHeightPx: Int,
        val showNumber: Boolean,
    )

    /**
     * Altezza della tessera: larghezza diviso 1,6, al più il 30% dell'altezza disponibile. Zero se non c'è spazio.
     */
    fun tileHeightPx(width: Int, height: Int): Int {
        if (width <= 0 || height <= 0) return 0
        val byRatio = width * TILE_RATIO_DENOMINATOR / TILE_RATIO_NUMERATOR
        val byShare = height * TILE_MAX_PERCENT / 100
        return minOf(byRatio, byShare)
    }

    /** Barre minime in pixel per [MIN_BAR_MM], con il dpi verticale affidabile del display. */
    fun minBarPx(verticalDpi: Float): Int = ceil(MIN_BAR_MM * verticalDpi / MM_PER_INCH).toInt()

    /**
     * Vero se la tessera non toglie niente al codice: stessa disposizione, fattore non più piccolo e,
     * per i lineari orizzontali, barre di almeno [minBarPx] oppure non più basse di quelle senza tessera.
     * [without] e [with] sono le disposizioni del codice senza e con la tessera; `null` se non entrano.
     */
    fun showTile(without: Fit?, with: Fit?, format: CodeFormat, minBarPx: Int): Boolean {
        if (without == null || with == null) return false
        if (with.orientation != without.orientation) return false
        if (with.factor < without.factor) return false
        val horizontalLinear = !format.isQr && with.orientation == Orientation.HORIZONTAL
        if (horizontalLinear) {
            return with.barHeight >= minBarPx || with.barHeight >= without.barHeight
        }
        return true
    }

    /**
     * Piano della schermata del codice nello spazio [width] x [height] (pixel).
     *
     * - [numberPx] è l'altezza del numero, [marginPx] il margine sopra e sotto di lui, dentro il riquadro.
     * - [topGapPx] è il margine bianco sopra il codice, dentro il riquadro: si riduce se lo spazio non basta.
     * - [tileGapPx] è lo spazio tra tessera e riquadro; [messagePx] l'altezza del messaggio «codice troppo
     *   grande», quando il codice non entra.
     *
     * Il numero si decide prima del resto, senza circolarità: prima si calcola il piano senza numero (il
     * riquadro ha solo il margine sotto le cifre). Se il codice è un EAN-13 orizzontale con le cifre sotto
     * le barre, il numero non si mostra e quel piano vale. Altrimenti il numero c'è e il suo spazio si toglie
     * dal calcolo, come sempre. Con [matrix] `null` la tessera non si mostra e il numero c'è.
     *
     * [Plan.codeFit] è la disposizione del codice scelta: il bitmap va generato con la sua altezza, così
     * dimensioni previste e reali coincidono. Il riquadro è alto margine + codice + numero (se c'è), e mai più
     * dello spazio.
     */
    fun plan(
        matrix: BitMatrix?,
        format: CodeFormat,
        width: Int,
        height: Int,
        numberPx: Int,
        marginPx: Int,
        topGapPx: Int,
        tileGapPx: Int,
        messagePx: Int,
        limit: ModuleLimit,
        verticalDpi: Float,
    ): Plan {
        val withoutNumber = layout(
            matrix, format, width, height, chrome = marginPx, showNumber = false,
            topGapPx = topGapPx, tileGapPx = tileGapPx, messagePx = messagePx, limit = limit, verticalDpi = verticalDpi,
        )
        val fit = withoutNumber.codeFit
        if (format == CodeFormat.EAN_13 && fit != null && fit.orientation == Orientation.HORIZONTAL && fit.digitBand > 0) {
            return withoutNumber
        }
        return layout(
            matrix, format, width, height, chrome = numberPx + 2 * marginPx, showNumber = true,
            topGapPx = topGapPx, tileGapPx = tileGapPx, messagePx = messagePx, limit = limit, verticalDpi = verticalDpi,
        )
    }

    /**
     * Piano con il riquadro alto [chrome] pixel oltre al codice: numero e suoi margini, oppure solo il margine
     * sotto le cifre quando il numero non si mostra. La regola per tessera e disposizione è la stessa.
     */
    private fun layout(
        matrix: BitMatrix?,
        format: CodeFormat,
        width: Int,
        height: Int,
        chrome: Int,
        showNumber: Boolean,
        topGapPx: Int,
        tileGapPx: Int,
        messagePx: Int,
        limit: ModuleLimit,
        verticalDpi: Float,
    ): Plan {
        val noFit = Plan(
            showTile = false,
            tileHeightPx = 0,
            codeFit = null,
            topGapPx = 0,
            frameHeightPx = minOf(messagePx + chrome, height).coerceAtLeast(0),
            showNumber = showNumber,
        )
        if (matrix == null) return noFit
        val tile = tileHeightPx(width, height)
        val spaceWithout = (height - chrome).coerceAtLeast(0)
        val spaceWith = (height - tile - tileGapPx - chrome).coerceAtLeast(0)
        val without = fitIn(matrix, format, width, spaceWithout, limit)
        val with = if (tile > 0) fitIn(matrix, format, width, spaceWith, limit) else null
        val useTile = showTile(without, with, format, minBarPx(verticalDpi))
        val fit = (if (useTile) with else without) ?: return noFit
        val space = if (useTile) spaceWith else spaceWithout
        val tileHeight = if (useTile) tile else 0
        // Il margine sopra il codice non toglie spazio al codice: si riduce, al più fino a zero.
        val top = minOf(topGapPx, space - fit.size.height).coerceAtLeast(0)
        return Plan(
            showTile = useTile,
            tileHeightPx = tileHeight,
            codeFit = fit,
            topGapPx = top,
            frameHeightPx = top + fit.size.height + chrome,
            showNumber = showNumber,
        )
    }

    private fun fitIn(matrix: BitMatrix, format: CodeFormat, width: Int, height: Int, limit: ModuleLimit): Fit? =
        if (width > 0 && height > 0) CodeBitmap.fit(matrix, format, width, height, limit) else null

    private const val MM_PER_INCH = 25.4
}
