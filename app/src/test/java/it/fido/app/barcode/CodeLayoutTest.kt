package it.fido.app.barcode

import com.google.zxing.common.BitMatrix
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeLayoutTest {

    private val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
    private val ean13 = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)

    // --- altezza della tessera ---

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
    fun ean13InATallScreenShowsTheTile() {
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 1400)
        assertTrue(plan.showTile)
        assertEquals(420, plan.tileHeightPx)
        assertEquals(1400 - 420 - GAP - RESERVED, plan.codeHeightPx)
    }

    @Test
    fun ean13InALowScreenHidesTheTileAndKeepsTheCodeSpace() {
        // Con la tessera le barre scendono sotto 1,5 cm: il codice ha la precedenza.
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 600)
        assertFalse(plan.showTile)
        assertEquals(0, plan.tileHeightPx)
        assertEquals(600 - RESERVED, plan.codeHeightPx)
    }

    // --- decisione: lineari ruotati e QR ---

    @Test
    fun longCode128RotatedHidesTheTile() {
        // Senza tessera il codice è ruotato con fattore 2; con la tessera il fattore scende a 1.
        val matrix = BitMatrix(600, 1)
        val plan = plan(matrix, CodeFormat.CODE_128, width = 1080, height = 1800)
        assertFalse(plan.showTile)
    }

    @Test
    fun qrThatWouldShrinkHidesTheTile() {
        // Senza tessera il fattore è 32; con la tessera lo spazio scende e il fattore diventa 27.
        val matrix = BitMatrix(33, 33)
        val plan = plan(matrix, CodeFormat.QR, width = 1080, height = 1500)
        assertFalse(plan.showTile)
    }

    @Test
    fun qrThatKeepsItsFactorShowsTheTile() {
        val matrix = BitMatrix(33, 33)
        val plan = plan(matrix, CodeFormat.QR, width = 1080, height = 3000)
        assertTrue(plan.showTile)
        assertEquals(675, plan.tileHeightPx)
    }

    // --- casi limite ---

    @Test
    fun withoutAMatrixNoTileAndTheWholeSpaceIsForTheCode() {
        val plan = CodeLayout.plan(null, CodeFormat.EAN_13, 1080, 1400, RESERVED, GAP, limit, 420f)
        assertFalse(plan.showTile)
        assertEquals(1400 - RESERVED, plan.codeHeightPx)
    }

    @Test
    fun reservedSpaceLargerThanTheScreenGivesNoCodeSpace() {
        val plan = plan(ean13, CodeFormat.EAN_13, width = 1080, height = 50)
        assertFalse(plan.showTile)
        assertEquals(0, plan.codeHeightPx)
    }

    private fun plan(matrix: BitMatrix, format: CodeFormat, width: Int, height: Int) =
        CodeLayout.plan(matrix, format, width, height, RESERVED, GAP, limit, 420f)

    private companion object {
        /** Spazio del numero e dei margini nel test. */
        const val RESERVED = 100

        /** Spazio tra tessera e riquadro nel test. */
        const val GAP = 32
    }
}
