package it.fido.app.barcode

import com.google.zxing.common.BitMatrix
import it.fido.app.barcode.CodeBitmap.Orientation
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeLayoutTest {

    private val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
    private val ean13 = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)

    // --- altezza della tessera e soglia delle barre ---

    @Test
    fun tileHeight_isWidthOverOnePointSixWhenThatIsTheSmallerOne() {
        // 1080 / 1,6 = 675; il 30% di 3000 è 900: vince il rapporto.
        assertEquals(675, CodeLayout.tileHeightPx(1080, 3000))
    }

    @Test
    fun tileHeight_isAtMostThirtyPercentOfTheHeight() {
        // 1000 / 1,6 = 625; il 30% di 2000 è 600: vince la quota.
        assertEquals(600, CodeLayout.tileHeightPx(1000, 2000))
    }

    @Test
    fun tileHeight_isZeroWithoutSpace() {
        assertEquals(0, CodeLayout.tileHeightPx(0, 1000))
        assertEquals(0, CodeLayout.tileHeightPx(1000, 0))
    }

    @Test
    fun minBar_isOneAndAHalfCentimetreAtTheVerticalDpi() {
        // 15 mm a 420 dpi: 248,0 px, arrotondati per eccesso.
        assertEquals(249, CodeLayout.minBarPx(420f))
    }

    // --- decisione: EAN-13 ---

    @Test
    fun ean13InATallScreenHidesTheNumberAndShowsTheTile() {
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 1400)
        assertTrue(plan.showTile)
        assertEquals(420, plan.tileHeightPx)
        // EAN-13 a 7 px: barre 368 px, fascia cifre 63 px. Senza numero il riquadro ha solo il margine sotto le cifre.
        assertFalse(plan.showNumber)
        assertEquals(431, plan.codeFit!!.size.height)
        assertEquals(TOP + 431 + MARGIN, plan.frameHeightPx)
        assertEquals(TOP, plan.topGapPx)
    }

    @Test
    fun ean13InALowScreenKeepsTheCodeWholeAndGivesTheFreedSpaceToTheTile() {
        // Senza il numero lo spazio in più va alla tessera, con le regole di sempre: le barre con la tessera
        // scendono a 317 px, sopra la soglia di 1,5 cm (249 px), e la tessera si mostra a 180 px.
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 600)
        assertFalse(plan.showNumber)
        assertTrue(plan.showTile)
        assertEquals(180, plan.tileHeightPx)
        assertEquals(380, plan.codeFit!!.size.height)
        assertEquals(317, plan.codeFit.barHeight)
        assertEquals(0, plan.topGapPx)
    }

    @Test
    fun ean13WithoutTheTileKeepsTheBarsAtFullHeight() {
        // Con la tessera le barre scenderebbero a 233 px, sotto la soglia di 1,5 cm (249 px): la tessera non si mostra
        // e il codice resta intero, con le barre a 368 px come senza tessera.
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 480)
        assertFalse(plan.showTile)
        assertFalse(plan.showNumber)
        assertEquals(368, plan.codeFit!!.barHeight)
    }

    @Test
    fun topGapShrinksWhenTheSpaceIsShort() {
        // QR di 33 moduli a 32 px: 1056 px di codice. Riquadro con numero di 100 px: lo spazio è 1166. Sopra il
        // codice restano 10 px, meno dei 40 del margine pieno. Con la tessera il fattore scenderebbe: non si mostra.
        val plan = plan(BitMatrix(33, 33), CodeFormat.QR, width = 1080, height = 1166)
        assertFalse(plan.showTile)
        assertTrue(plan.showNumber)
        assertEquals(10, plan.topGapPx)
        assertEquals(1166, plan.frameHeightPx)
    }

    // --- decisione: lineari ruotati e QR ---

    @Test
    fun longCode128RotatedHidesTheTile() {
        // Senza tessera il codice è ruotato con fattore 2; con la tessera il fattore scende a 1.
        val plan = plan(BitMatrix(600, 1), CodeFormat.CODE_128, width = 1080, height = 1800)
        assertFalse(plan.showTile)
        assertEquals(Orientation.ROTATED, plan.codeFit!!.orientation)
        assertEquals(2, plan.codeFit.factor)
    }

    @Test
    fun qrThatWouldShrinkHidesTheTile() {
        // Senza tessera il fattore è 32; con la tessera lo spazio scende e il fattore diventa 27.
        val plan = plan(BitMatrix(33, 33), CodeFormat.QR, width = 1080, height = 1500)
        assertFalse(plan.showTile)
        assertEquals(32, plan.codeFit!!.factor)
    }

    @Test
    fun qrThatKeepsItsFactorShowsTheTile() {
        val plan = plan(BitMatrix(33, 33), CodeFormat.QR, width = 1080, height = 3000)
        assertTrue(plan.showTile)
        assertEquals(675, plan.tileHeightPx)
        assertEquals(32, plan.codeFit!!.factor)
    }

    // --- dimensioni previste e reali coincidono ---

    @Test
    fun codeFitIsStableWhenTheBitmapIsRenderedInItsOwnHeight() {
        // Il bitmap si genera con l'altezza del Fit scelto: ricalcolando il Fit con quell'altezza
        // si ottiene la stessa dimensione, così il riquadro e l'immagine misurano uguale.
        val cases = listOf(
            Triple(ean13, CodeFormat.EAN_13, 1400),
            Triple(ean13, CodeFormat.EAN_13, 600),
            Triple(BitMatrix(600, 1), CodeFormat.CODE_128, 1800),
            Triple(BitMatrix(33, 33), CodeFormat.QR, 3000),
        )
        for ((matrix, format, height) in cases) {
            val plan = plan(matrix, format, width = 1080, height = height)
            val fit = plan.codeFit!!
            val again = CodeBitmap.fit(matrix, format, 1080, fit.size.height, limit)!!
            assertEquals("$format a altezza $height", fit.size, again.size)
            assertEquals("$format a altezza $height", fit.orientation, again.orientation)
        }
    }

    // --- il bitmap usa il Fit del piano, non lo ricalcola ---

    @Test
    fun rotatedPlanFitGivesPixelsOfItsOwnSize() {
        // Schermo basso a bassa densità: modulo al più 2 px. Senza tessera il Code 128 di 600 moduli è
        // ruotato a fattore 2 (1200 x 1200). Ricalcolato con la stessa altezza diventerebbe orizzontale.
        val matrix = BitMatrix(600, 1)
        val lowDensity = CodeBitmap.ModuleLimit(horizontalPx = 2, rotatedPx = 2)
        val plan = CodeLayout.plan(
            matrix, CodeFormat.CODE_128, 1200, 1900, NUMBER, MARGIN, TOP, TILE_GAP, MESSAGE, lowDensity, 420f,
        )
        assertFalse(plan.showTile)
        val fit = plan.codeFit!!
        assertEquals(Orientation.ROTATED, fit.orientation)
        assertEquals(CodeBitmap.PixelSize(1200, 1200), fit.size)
        // I pixel generati dal Fit hanno le sue dimensioni.
        assertEquals(fit.size.width * fit.size.height, CodeBitmap.argbPixels(matrix, fit).size)
        // Ricalcolare con l'altezza del Fit cambia disposizione: per questo il bitmap usa il Fit.
        assertEquals(Orientation.HORIZONTAL, CodeBitmap.fit(matrix, CodeFormat.CODE_128, 1200, 1200, lowDensity)!!.orientation)
    }

    // --- numero: lo mostrano tutti i formati tranne un EAN-13 con le cifre sotto le barre ---

    @Test
    fun ean8ShowsTheNumberEvenWithItsDigitsUnderTheBars() {
        val ean8 = CodeEncoder.encode("55123457", CodeFormat.EAN_8)
        val plan = plan(ean8, CodeFormat.EAN_8, width = 1080, height = 1400)
        assertTrue(plan.codeFit!!.digitBand > 0)
        assertTrue(plan.showNumber)
        assertEquals(TOP + plan.codeFit.size.height + CHROME, plan.frameHeightPx)
    }

    @Test
    fun upcAShowsTheNumberEvenWithItsDigitsUnderTheBars() {
        val upcA = CodeEncoder.encode("036000291452", CodeFormat.UPC_A)
        val plan = plan(upcA, CodeFormat.UPC_A, width = 1080, height = 1400)
        assertTrue(plan.codeFit!!.digitBand > 0)
        assertTrue(plan.showNumber)
    }

    @Test
    fun code128HorizontalShowsTheNumber() {
        val plan = plan(BitMatrix(40, 1), CodeFormat.CODE_128, width = 1080, height = 1400)
        assertEquals(Orientation.HORIZONTAL, plan.codeFit!!.orientation)
        assertEquals(0, plan.codeFit.digitBand)
        assertTrue(plan.showNumber)
    }

    @Test
    fun code128RotatedShowsTheNumber() {
        val plan = plan(BitMatrix(600, 1), CodeFormat.CODE_128, width = 1080, height = 1800)
        assertEquals(Orientation.ROTATED, plan.codeFit!!.orientation)
        assertTrue(plan.showNumber)
    }

    @Test
    fun qrShowsTheNumber() {
        val plan = plan(BitMatrix(33, 33), CodeFormat.QR, width = 1080, height = 3000)
        assertTrue(plan.showNumber)
    }

    // --- casi limite ---

    @Test
    fun withoutAMatrixNoTileAndTheFrameShowsOnlyTheMessageAndTheNumber() {
        val plan = CodeLayout.plan(null, CodeFormat.EAN_13, 1080, 1400, NUMBER, MARGIN, TOP, TILE_GAP, MESSAGE, limit, 420f)
        assertFalse(plan.showTile)
        assertNull(plan.codeFit)
        assertTrue(plan.showNumber)
        assertEquals(MESSAGE + CHROME, plan.frameHeightPx)
    }

    @Test
    fun codeThatDoesNotFitGivesAFrameForTheMessageAndTheNumber() {
        // EAN-13 che non entra con le cifre: il numero resta, per la cassa.
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 50)
        assertFalse(plan.showTile)
        assertNull(plan.codeFit)
        assertTrue(plan.showNumber)
        assertEquals(50, plan.frameHeightPx)
    }

    private fun plan(matrix: BitMatrix, format: CodeFormat, width: Int, height: Int) =
        CodeLayout.plan(matrix, format, width, height, NUMBER, MARGIN, TOP, TILE_GAP, MESSAGE, limit, 420f)

    private companion object {
        /** Altezza del numero, margine sopra e sotto di lui, margine sopra il codice, spazio tessera-riquadro. */
        const val NUMBER = 84
        const val MARGIN = 8
        const val TOP = 40
        const val TILE_GAP = 32
        const val MESSAGE = 60

        /** Numero e margini insieme: quello che il riquadro aggiunge al codice. */
        const val CHROME = NUMBER + 2 * MARGIN
    }
}
