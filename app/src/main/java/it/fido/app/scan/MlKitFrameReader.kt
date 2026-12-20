package it.fido.app.scan

import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import it.fido.app.domain.CodeFormat
import kotlin.math.hypot

/**
 * Legge un fotogramma con ML Kit: barcode (limitati ai formati di [CodeFormat]) e testo.
 * I modelli sono inclusi nell'APK, la lettura avviene tutta sul dispositivo.
 *
 * [read] è bloccante e ritorna solo quando entrambi i riconoscitori hanno finito, anche se uno
 * dei due fallisce: così il chiamante può chiudere l'immagine senza che ML Kit la stia ancora usando.
 */
class MlKitFrameReader internal constructor(
    private val barcodes: BarcodeScanner,
    private val text: TextRecognizer,
) : AutoCloseable {

    constructor() : this(
        barcodes = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    SUPPORTED_ML_KIT_FORMATS.first(),
                    *SUPPORTED_ML_KIT_FORMATS.drop(1).toIntArray(),
                )
                .build(),
        ),
        text = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS),
    )

    /**
     * Legge [image]. [uprightWidth] e [uprightHeight] sono le dimensioni del fotogramma ruotato
     * nel verso giusto, quelle in cui ML Kit dà i riquadri dei codici.
     */
    fun read(image: InputImage, uprightWidth: Int, uprightHeight: Int): ScanFrame {
        val barcodeTask = start { barcodes.process(image) }
        val textTask = start { text.process(image) }
        val barcodeResult = await(barcodeTask)
        val textResult = await(textTask)
        return ScanFrame(
            barcodes = barcodeResult.orEmpty().mapNotNull { it.toScanBarcode(uprightWidth, uprightHeight) },
            textLines = textResult?.textBlocks.orEmpty().flatMap { block -> block.lines.map { it.text } },
        )
    }

    override fun close() {
        barcodes.close()
        text.close()
    }

    private fun <T> start(block: () -> Task<T>): Task<T>? =
        try {
            block()
        } catch (e: Exception) {
            null
        }

    /** Il risultato, o `null` se il riconoscitore non è partito o è fallito. Attende sempre la fine. */
    private fun <T> await(task: Task<T>?): T? {
        if (task == null) return null
        return try {
            Tasks.await(task)
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        /** Formati dei barcode letti: quelli di [CodeFormat] che ML Kit sa riconoscere. */
        val SUPPORTED_ML_KIT_FORMATS = intArrayOf(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_CODE_128,
            Barcode.FORMAT_CODE_39,
            Barcode.FORMAT_ITF,
            Barcode.FORMAT_CODABAR,
            Barcode.FORMAT_QR_CODE,
        )
    }
}

/** Formato di [CodeFormat] per un formato ML Kit, o `null` se non è previsto. */
internal fun Int.toCodeFormat(): CodeFormat? = when (this) {
    Barcode.FORMAT_EAN_13 -> CodeFormat.EAN_13
    Barcode.FORMAT_EAN_8 -> CodeFormat.EAN_8
    Barcode.FORMAT_UPC_A -> CodeFormat.UPC_A
    Barcode.FORMAT_CODE_128 -> CodeFormat.CODE_128
    Barcode.FORMAT_CODE_39 -> CodeFormat.CODE_39
    Barcode.FORMAT_ITF -> CodeFormat.ITF
    Barcode.FORMAT_CODABAR -> CodeFormat.CODABAR
    Barcode.FORMAT_QR_CODE -> CodeFormat.QR
    else -> null
}

/**
 * Barcode di ML Kit come dato semplice. Senza valore letto il codice non serve. La distanza è
 * normalizzata rispetto al centro del fotogramma; senza riquadro vale infinito, quindi per ultimo.
 */
private fun Barcode.toScanBarcode(uprightWidth: Int, uprightHeight: Int): ScanBarcode? {
    val value = rawValue ?: return null
    val box = boundingBox
    val centerX = uprightWidth / 2.0
    val centerY = uprightHeight / 2.0
    val maxDistance = hypot(centerX, centerY)
    val distance = if (box == null || maxDistance == 0.0) {
        Double.POSITIVE_INFINITY
    } else {
        hypot(box.exactCenterX() - centerX, box.exactCenterY() - centerY) / maxDistance
    }
    return ScanBarcode(value = value, format = format.toCodeFormat(), distanceToCenter = distance)
}
