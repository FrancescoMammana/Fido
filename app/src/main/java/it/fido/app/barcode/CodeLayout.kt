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

    /** Esito della pianificazione: se la tessera si mostra, la sua altezza, e l'altezza del riquadro del codice. */
    data class Plan(val showTile: Boolean, val tileHeightPx: Int, val codeHeightPx: Int)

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
     * Piano della schermata del codice nello spazio [width] x [height] (pixel). [reservedBelowCodePx] è lo
     * spazio del numero e dei margini del riquadro, [gapPx] quello tra tessera e riquadro. Con [matrix]
     * `null` (codice non codificabile) la tessera non si mostra.
     */
    fun plan(
        matrix: BitMatrix?,
        format: CodeFormat,
        width: Int,
        height: Int,
        reservedBelowCodePx: Int,
        gapPx: Int,
        limit: ModuleLimit,
        verticalDpi: Float,
    ): Plan {
        val codeWithoutTile = (height - reservedBelowCodePx).coerceAtLeast(0)
        if (matrix == null) return Plan(showTile = false, tileHeightPx = 0, codeHeightPx = codeWithoutTile)
        val tile = tileHeightPx(width, height)
        val codeWithTile = (height - tile - gapPx - reservedBelowCodePx).coerceAtLeast(0)
        val without = fitIn(matrix, format, width, codeWithoutTile, limit)
        val with = if (tile > 0) fitIn(matrix, format, width, codeWithTile, limit) else null
        return if (showTile(without, with, format, minBarPx(verticalDpi))) {
            Plan(showTile = true, tileHeightPx = tile, codeHeightPx = codeWithTile)
        } else {
            Plan(showTile = false, tileHeightPx = 0, codeHeightPx = codeWithoutTile)
        }
    }

    private fun fitIn(matrix: BitMatrix, format: CodeFormat, width: Int, height: Int, limit: ModuleLimit): Fit? =
        if (width > 0 && height > 0) CodeBitmap.fit(matrix, format, width, height, limit) else null

    private const val MM_PER_INCH = 25.4
}
