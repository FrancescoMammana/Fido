package it.fido.app.scan

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.mlkit.vision.common.InputImage
import it.fido.app.barcode.CodeBitmap
import it.fido.app.barcode.CodeEncoder
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ML Kit vero, sui modelli inclusi nell'APK, su immagini generate in memoria con il nostro
 * [CodeEncoder] e [CodeBitmap]. Niente fotocamera: la scena della fotocamera virtuale non serve.
 */
@RunWith(AndroidJUnit4::class)
class MlKitReadingTest {

    private val reader = MlKitFrameReader()

    @After
    fun closeReader() {
        reader.close()
    }

    @Test
    fun readsEan13FromBarcodeImage() {
        val candidate = readBarcode("4006381333931", CodeFormat.EAN_13)

        assertEquals(ScanCandidate("4006381333931", CodeFormat.EAN_13), candidate)
    }

    @Test
    fun readsCode128FromBarcodeImage() {
        val candidate = readBarcode("FIDO-128-7741", CodeFormat.CODE_128)

        assertEquals(ScanCandidate("FIDO-128-7741", CodeFormat.CODE_128), candidate)
    }

    @Test
    fun readsQrCodeFromImage() {
        val candidate = readBarcode("FIDO-QR-2026-0042", CodeFormat.QR)

        assertEquals(ScanCandidate("FIDO-QR-2026-0042", CodeFormat.QR), candidate)
    }

    @Test
    fun ean13WithLeadingZeroIsReadAsAValidCodeOfTheSameBars() {
        val candidate = readBarcode("0036000291452", CodeFormat.EAN_13)

        // ML Kit può dare EAN-13 con lo zero o UPC-A senza: in entrambi i casi il codice deve
        // passare CodeRules e tornare alle stesse cifre.
        assertNotNull(candidate)
        assertNull(CodeRules.validate(candidate!!.code, candidate.format!!))
        assertEquals("36000291452", candidate.code.trimStart('0'))
    }

    @Test
    fun printedNumberIsReadFromTextAndProposedAfterTheRequiredFrames() {
        val bitmap = textImage("1234 5678 90")

        val proposal = ScanProposal()
        val required = ScanProposal.REQUIRED_FRAMES
        repeat(required - 1) { assertNull(proposal.offer(readFrame(bitmap))) }

        assertEquals(ScanCandidate("1234567890", null), proposal.offer(readFrame(bitmap)))
    }

    @Test
    fun blankImageGivesAnEmptyFrame() {
        val blank = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

        val frame = readFrame(blank)

        assertTrue(frame.barcodes.isEmpty())
        assertTrue(frame.textLines.none { line -> line.count { it.isDigit() } >= 8 })
    }

    private fun readBarcode(code: String, format: CodeFormat): ScanCandidate? {
        val matrix = CodeEncoder.encode(code, format)
        val limit = CodeBitmap.moduleLimit(420f, 420f, 420)
        val bitmap = checkNotNull(CodeBitmap.render(matrix, format, code, maxWidth = 900, maxHeight = 420, limit = limit)) {
            "Il codice $format non entra nell'immagine di prova"
        }
        return ScanProposal().offer(readFrame(bitmap))
    }

    private fun readFrame(bitmap: Bitmap): ScanFrame =
        reader.read(InputImage.fromBitmap(bitmap, 0), bitmap.width, bitmap.height)

    /** Immagine bianca con il numero stampato in nero, come sul retro della carta. */
    private fun textImage(text: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1200, 260, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).apply {
            drawColor(Color.WHITE)
            drawText(
                text,
                60f,
                170f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 120f
                },
            )
        }
        assertTrue("Immagine di prova troppo piccola", bitmap.width > 0 && bitmap.height > 0)
        return bitmap
    }
}
