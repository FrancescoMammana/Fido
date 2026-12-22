package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import it.fido.app.barcode.CodeBitmap.Orientation
import it.fido.app.barcode.CodeBitmap.PixelSize
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeBitmapStandardTest {

    // --- massimo per modulo: pixel per millimetro ---

    @Test
    fun maxModulePx_fourHundredDpiIsSevenPixelsUnderFortyThreeHundredthsOfAMillimetre() {
        // 420 dpi = 16,5 px/mm: 0,43 mm sono 7,1 px, quindi 7.
        assertEquals(7, CodeBitmap.maxModulePx(420f))
    }

    @Test
    fun maxModulePx_neverGoesBelowTwoPixels() {
        // 100 dpi: 0,40 mm sono 1,6 px, ma il minimo è 2.
        assertEquals(2, CodeBitmap.maxModulePx(100f))
    }

    @Test
    fun reliableDpi_xdpiFarFromDensityFallsBackToDensity() {
        assertEquals(420f, CodeBitmap.reliableDpi(1000f, 420), 0f)
        assertEquals(420f, CodeBitmap.reliableDpi(0f, 420), 0f)
        assertEquals(420f, CodeBitmap.reliableDpi(Float.NaN, 420), 0f)
    }

    @Test
    fun reliableDpi_xdpiWithinTwentyFivePercentIsUsed() {
        assertEquals(480f, CodeBitmap.reliableDpi(480f, 420), 0f)
    }

    @Test
    fun moduleLimit_xdpiUnreliableUsesDensityForHorizontal() {
        // xdpi = 1000 è fuori tolleranza: il massimo orizzontale viene da densityDpi (420 → 7).
        assertEquals(7, CodeBitmap.moduleLimit(xdpi = 1000f, ydpi = 420f, densityDpi = 420).horizontalPx)
    }

    @Test
    fun moduleLimit_rotatedUsesYdpiWhenReliable() {
        // ydpi = 350 è entro il 25% da 420: a 350 dpi 0,43 mm sono 5,9 px, quindi 5. xdpi = 420 dà 7.
        val limit = CodeBitmap.moduleLimit(xdpi = 420f, ydpi = 350f, densityDpi = 420)
        assertEquals(7, limit.horizontalPx)
        assertEquals(5, limit.rotatedPx)
    }

    @Test
    fun moduleLimit_rotatedFallsBackToDensityWhenYdpiUnreliable() {
        // ydpi = 100 è fuori tolleranza: si usa 420 (7).
        assertEquals(7, CodeBitmap.moduleLimit(xdpi = 420f, ydpi = 100f, densityDpi = 420).rotatedPx)
    }

    // --- dimensione dei lineari ---

    @Test
    fun fit_ean13At420DpiUsesFactorSevenNotEight() {
        // 117 moduli in 992 px: lo spazio darebbe 8, il massimo a 420 dpi lo porta a 7.
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 992, 1920, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        assertEquals(7, fit.factor)
        assertEquals(117 * 7, fit.size.width)
    }

    @Test
    fun fit_linearUnderTheMaximumDoesNotChange() {
        // Code 128 di 40 moduli in 200 px: fattore 5 dallo spazio, il massimo (6) non lo tocca.
        val matrix = BitMatrix(40, 1)
        val fit = CodeBitmap.fit(matrix, CodeFormat.CODE_128, 200, 300, CodeBitmap.ModuleLimit(6, 6))!!
        assertEquals(Orientation.HORIZONTAL, fit.orientation)
        assertEquals(5, fit.factor)
        assertEquals(PixelSize(200, 90), fit.size)
        assertTrue(fit.longModules.isEmpty())
    }

    @Test
    fun fit_maximumAppliesWhenRotated() {
        // 600 moduli in 1080 x 2000: ruotato con fattore 3 dallo spazio, il massimo lato ruotato (2) lo limita.
        val matrix = BitMatrix(600, 1)
        val fit = CodeBitmap.fit(matrix, CodeFormat.CODE_128, 1080, 2000, CodeBitmap.ModuleLimit(100, 2))!!
        assertEquals(Orientation.ROTATED, fit.orientation)
        assertEquals(2, fit.factor)
        assertEquals(PixelSize(1080, 1200), fit.size)
    }

    @Test
    fun fit_capNeverMakesAFittingCodeDisappearAndNeverGoesBelowTwoPixels() {
        // Massimo di 1 px, sotto il minimo: il codice entra ancora, ruotato, a 2 px per modulo.
        val matrix = BitMatrix(600, 1)
        val fit = CodeBitmap.fit(matrix, CodeFormat.CODE_128, 1080, 2000, CodeBitmap.ModuleLimit(1, 1))
        assertNotNull(fit)
        assertEquals(2, fit!!.factor)
    }

    @Test
    fun fit_ean13BarsAreFortyFivePercentOfCodeWidthEvenInAHighArea() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 2400, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        assertEquals(fit.size.width * 45 / 100, fit.barHeight)
    }

    @Test
    fun fit_ean13InASmallPreviewBarsAndDigitsFitTheBox() {
        // Anteprima di 130 dp: circa 340 px. Barre e guardie devono entrare nel riquadro.
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 340, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        assertTrue(fit.size.height <= 340)
        assertEquals(340, fit.size.height)
        assertTrue(fit.barHeight >= 1)
        assertEquals(35, fit.longExtension)
        assertEquals(63, fit.digitBand)
    }

    @Test
    fun fit_ean13BandIsNineModulesAndGuardsStopAtFive() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 2400, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        val factor = fit.factor
        // Altezza = barre normali + fascia cifre di 9 moduli; le guardie scendono solo di 5 moduli.
        assertEquals(fit.barHeight + 9 * factor, fit.size.height)
        assertEquals(5 * factor, fit.longExtension)
        val pixels = CodeBitmap.argbPixels(matrix, fit)
        val guardX = (11 + 0) * factor
        // Sotto la guardia, a 5 moduli: bianco fino in fondo al bitmap.
        for (y in fit.barHeight + 5 * factor until fit.size.height) {
            assertEquals("riga $y sotto le guardie", CodeBitmap.WHITE, pixels[y * fit.size.width + guardX])
        }
        assertEquals(CodeBitmap.BLACK, pixels[(fit.barHeight + 5 * factor - 1) * fit.size.width + guardX])
    }

    @Test
    fun digitBoxes_areAtLeastSevenModulesHighAndStartAfterOneModuleMargin() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 2400, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        val boxes = LinearStandard.digitBoxes(
            CodeFormat.EAN_13, "4006381333931", fit.factor, LinearStandard.quietModules(CodeFormat.EAN_13, matrix.width),
            fit.barHeight, fit.digitBand,
        )
        for (box in boxes) {
            assertEquals(fit.barHeight + fit.factor, box.top)
            assertTrue("riquadro di ${box.text} alto almeno 7 moduli", box.bottom - box.top >= 7 * fit.factor)
        }
    }

    @Test
    fun horizontalBarHeight_isFortyFivePercentOfTheCodeWidth() {
        assertEquals(315, CodeBitmap.horizontalBarHeight(702, 2000))
    }

    // --- forma standard: moduli lunghi ---

    @Test
    fun longModules_matchTheGuardPatternsZxingDraws() {
        val cases = listOf(
            CodeFormat.EAN_13 to "4006381333931",
            CodeFormat.EAN_8 to "55123457",
            CodeFormat.UPC_A to "036000291452",
        )
        for ((format, code) in cases) {
            val matrix = CodeEncoder.encode(code, format)
            val quiet = LinearStandard.quietModules(format, matrix.width)
            assertEquals("quiet zone di $format", 11, quiet)
            val longs = LinearStandard.longModules(format)
            // Partenza, centro (se c'è) e fine: sono le guardie 101, 01010, 101 della matrice ZXing.
            val guards = when (format) {
                CodeFormat.EAN_8 -> listOf(0..2 to "101", 31..35 to "01010", 64..66 to "101")
                else -> listOf(0..2 to "101", 45..49 to "01010", 92..94 to "101")
            }
            for ((range, pattern) in guards) {
                assertTrue("$format: $range è un modulo lungo", longs.any { range.first in it && range.last in it })
                assertEquals("$format: guardia $range", pattern, bits(matrix, quiet + range.first, range.count()))
            }
        }
    }

    @Test
    fun longModules_areEmptyForCodesWithoutStandardForm() {
        assertTrue(LinearStandard.longModules(CodeFormat.CODE_128).isEmpty())
        assertTrue(LinearStandard.longModules(CodeFormat.QR).isEmpty())
    }

    // --- forma standard: gruppi di cifre ---

    @Test
    fun digitGroups_ean13HasOuterDigitAndTwoSixDigitGroups() {
        val groups = LinearStandard.digitGroups(CodeFormat.EAN_13, "4006381333931")
        assertEquals(
            listOf(
                LinearStandard.DigitGroup("4", -11, 11),
                LinearStandard.DigitGroup("006381", 3, 42),
                LinearStandard.DigitGroup("333931", 50, 42),
            ),
            groups,
        )
    }

    @Test
    fun digitGroups_ean8HasTwoFourDigitGroups() {
        assertEquals(
            listOf(LinearStandard.DigitGroup("5512", 3, 28), LinearStandard.DigitGroup("3457", 36, 28)),
            LinearStandard.digitGroups(CodeFormat.EAN_8, "55123457"),
        )
    }

    @Test
    fun digitGroups_upcAHasOuterDigitsAndTwoFiveDigitGroups() {
        assertEquals(
            listOf(
                LinearStandard.DigitGroup("0", -11, 11),
                LinearStandard.DigitGroup("36000", 10, 35),
                LinearStandard.DigitGroup("29145", 50, 35),
                LinearStandard.DigitGroup("2", 95, 11),
            ),
            LinearStandard.digitGroups(CodeFormat.UPC_A, "036000291452"),
        )
    }

    @Test
    fun digitGroups_areEmptyForOtherFormatsOrWrongLength() {
        assertTrue(LinearStandard.digitGroups(CodeFormat.CODE_128, "ABC123").isEmpty())
        assertTrue(LinearStandard.digitGroups(CodeFormat.EAN_13, "123").isEmpty())
    }

    @Test
    fun digitBoxes_sitBelowTheNormalBarsAndNeverTouchABarOfTheCode() {
        val cases = listOf(
            CodeFormat.EAN_13 to "4006381333931",
            CodeFormat.EAN_8 to "55123457",
            CodeFormat.UPC_A to "036000291452",
        )
        for ((format, code) in cases) {
            val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
            val matrix = CodeEncoder.encode(code, format)
            val fit = CodeBitmap.fit(matrix, format, 1080, 900, limit)!!
            val pixels = CodeBitmap.argbPixels(matrix, fit)
            val boxes = LinearStandard.digitBoxes(
                format, code, fit.factor, LinearStandard.quietModules(format, matrix.width),
                fit.barHeight, fit.digitBand,
            )
            assertEquals("$format: un riquadro per gruppo", LinearStandard.digitGroups(format, code).size, boxes.size)
            for (box in boxes) {
                assertTrue("$format: sotto le barre normali", box.top >= fit.barHeight)
                assertTrue("$format: dentro il bitmap", box.bottom <= fit.size.height && box.right <= fit.size.width)
                assertTrue("$format: riquadro non vuoto", box.right > box.left && box.bottom > box.top)
                for (y in box.top until box.bottom) {
                    for (x in box.left until box.right) {
                        assertEquals("$format: pixel nero dentro il riquadro di ${box.text} a ($x,$y)",
                            CodeBitmap.WHITE, pixels[y * fit.size.width + x])
                    }
                }
            }
        }
    }

    @Test
    fun digitBoxes_areEmptyForCode128() {
        assertTrue(LinearStandard.digitBoxes(CodeFormat.CODE_128, "ABC", 3, 11, 100, 0).isEmpty())
    }

    // --- barre lunghe nei pixel ---

    @Test
    fun standardPixels_guardBarsReachFurtherDownThanNormalBars() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 2000, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        val pixels = CodeBitmap.argbPixels(matrix, fit)
        val width = fit.size.width
        val quiet = 11
        // Guardia di partenza (modulo 0 del codice): nera anche sotto le barre normali.
        val guardX = (quiet + 0) * fit.factor
        assertEquals(CodeBitmap.BLACK, pixels[(fit.barHeight + fit.longExtension - 1) * width + guardX])
        // Prima barra nera di una cifra (modulo 3..44, non lungo): sotto le barre normali è bianca.
        val module = (3..44).first { matrix.get(quiet + it, 0) }
        val x = (quiet + module) * fit.factor
        assertEquals(CodeBitmap.BLACK, pixels[(fit.barHeight - 1) * width + x])
        assertEquals(CodeBitmap.WHITE, pixels[fit.barHeight * width + x])
    }

    // --- rilettura con ZXing alla nuova dimensione ---

    @Test
    fun ean13ean8AndUpcAReadBackWithZxingAtTheNewSize() {
        val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
        val cases = listOf(
            "4006381333931" to CodeFormat.EAN_13,
            "55123457" to CodeFormat.EAN_8,
            "036000291452" to CodeFormat.UPC_A,
        )
        for ((code, format) in cases) {
            val matrix = CodeEncoder.encode(code, format)
            val fit = CodeBitmap.fit(matrix, format, 1080, 1200, limit)
            assertNotNull("$format entra", fit)
            val pixels = CodeBitmap.argbPixels(matrix, fit!!)
            val zxing = when (format) {
                CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
                CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
                else -> BarcodeFormat.UPC_A
            }
            val result = ZxingTestReader.readPixels(pixels, fit.size.width, fit.size.height, zxing)
            assertEquals(code, result.text)
        }
    }

    @Test
    fun fit_nullWhenBarsCannotFitAboveTheDigits() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
        // La fascia cifre è di 63 px (9 moduli a 7 px): con 60 px non resta spazio per le barre normali.
        assertNull(CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 60, limit))
        assertNotNull(CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 70, limit))
    }

    @Test
    fun fit_ean13At420DpiReadsBackWithZxingAtSevenPixels() {
        val code = "4006381333931"
        val matrix = CodeEncoder.encode(code, CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 2400, CodeBitmap.moduleLimit(420f, 420f, 420))!!
        assertEquals(7, fit.factor)
        val pixels = CodeBitmap.argbPixels(matrix, fit)
        val result = ZxingTestReader.readPixels(pixels, fit.size.width, fit.size.height, BarcodeFormat.EAN_13)
        assertEquals(code, result.text)
    }

    /** Bit della matrice dal modulo [start] per [count] moduli, come stringa di 0 e 1. */
    private fun bits(matrix: BitMatrix, start: Int, count: Int): String =
        (start until start + count).joinToString("") { if (matrix.get(it, 0)) "1" else "0" }
}
