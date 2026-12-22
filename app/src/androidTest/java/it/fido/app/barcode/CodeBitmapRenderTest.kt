package it.fido.app.barcode

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Bitmap prodotto da [CodeBitmap.render] per EAN-13, EAN-8 e UPC-A, su Android vero: il bitmap deve
 * essere mutabile (Canvas lo richiede), le barre sopra la fascia devono coincidere con [CodeBitmap.argbPixels],
 * e ogni riquadro delle cifre deve contenere pixel scuri, mentre il resto della fascia resta come il riferimento.
 */
@RunWith(AndroidJUnit4::class)
class CodeBitmapRenderTest {

    private val limit = CodeBitmap.moduleLimit(420f, 420f, 420)

    @Test
    fun ean13Ean8AndUpcARenderMutableBitmapsWithDigitsInEachBox() {
        check(CodeFormat.EAN_13, "4006381333931")
        check(CodeFormat.EAN_8, "55123457")
        check(CodeFormat.UPC_A, "036000291452")
    }

    private fun check(format: CodeFormat, code: String) {
        val maxWidth = 1080
        val maxHeight = 2400
        val matrix = CodeEncoder.encode(code, format)
        val fit = checkNotNull(CodeBitmap.fit(matrix, format, maxWidth, maxHeight, limit)) { "$format non entra" }
        val bitmap = checkNotNull(CodeBitmap.render(matrix, format, code, maxWidth, maxHeight, limit)) { "$format non si rende" }

        assertTrue("$format: bitmap mutabile", bitmap.isMutable)
        assertEquals("$format: larghezza 1:1", fit.size.width, bitmap.width)
        assertEquals("$format: altezza 1:1", fit.size.height, bitmap.height)

        val w = bitmap.width
        val h = bitmap.height
        val actual = IntArray(w * h)
        bitmap.getPixels(actual, 0, w, 0, 0, w, h)
        val expected = CodeBitmap.argbPixels(matrix, fit)

        // Sopra la fascia delle cifre: barre a pixel esatti, uguali al riferimento.
        for (y in 0 until fit.barHeight) {
            for (x in 0 until w) {
                assertEquals("$format: barra a ($x,$y)", expected[y * w + x], actual[y * w + x])
            }
        }

        // Nella fascia: ogni riquadro delle cifre ha pixel scuri; fuori dai riquadri resta come il riferimento.
        val quiet = LinearStandard.quietModules(format, matrix.width)
        val boxes = LinearStandard.digitBoxes(format, code, fit.factor, quiet, fit.barHeight, fit.digitBand)
        assertEquals("$format: un riquadro per gruppo di cifre", LinearStandard.digitGroups(format, code).size, boxes.size)
        val inBox = BooleanArray(w * h)
        for (box in boxes) {
            var dark = 0
            for (y in box.top until box.bottom) {
                for (x in box.left until box.right) {
                    inBox[y * w + x] = true
                    if (isDark(actual[y * w + x])) dark++
                }
            }
            assertTrue("$format: il riquadro di ${box.text} ha pixel scuri", dark > 0)
        }
        for (y in fit.barHeight until h) {
            for (x in 0 until w) {
                if (!inBox[y * w + x]) {
                    assertEquals("$format: fuori dalle cifre a ($x,$y)", expected[y * w + x], actual[y * w + x])
                }
            }
        }
    }

    private fun isDark(pixel: Int): Boolean =
        Color.red(pixel) < 128 && Color.green(pixel) < 128 && Color.blue(pixel) < 128
}
