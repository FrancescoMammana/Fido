package it.fido.app.importer

import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.io.OutputStream

/** Esito della scrittura del file di esportazione. */
sealed interface ExportWriteResult {
    /** Tutto il testo è stato scritto, scaricato e chiuso senza errori. */
    data object Written : ExportWriteResult

    data class Failed(val failure: ExportFailure) : ExportWriteResult
}

/** Motivo per cui il file di esportazione non è stato scritto o non è completo. */
enum class ExportFailure {
    /** Il file non si può aprire in scrittura (apertura nulla o eccezione del provider). */
    NO_STREAM,

    /** Errore di I/O in scrittura, scarico o chiusura: il file può essere incompleto. */
    WRITE_ERROR,

    /** Errore imprevisto del provider in scrittura. */
    UNEXPECTED,

    /** Nessuna app sa scegliere il file di destinazione. Non viene scritto nulla. */
    NO_PICKER,
}

/**
 * Scrive [text] in UTF-8 nello stream aperto da [open] (in Android: `openOutputStream(uri, "wt")`).
 * Un errore in scrittura, scarico o chiusura è un fallimento, non un successo: lo stream si chiude
 * sempre, e la chiusura che fallisce conta. Kotlin puro, quindi testabile su JVM.
 * [kotlinx.coroutines.CancellationException] viene rilanciata.
 */
fun writeExportFile(open: () -> OutputStream?, text: String): ExportWriteResult {
    val stream = try {
        open() ?: return ExportWriteResult.Failed(ExportFailure.NO_STREAM)
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        return ExportWriteResult.Failed(ExportFailure.NO_STREAM)
    } catch (e: RuntimeException) {
        // SecurityException e altre eccezioni del provider in apertura.
        return ExportWriteResult.Failed(ExportFailure.NO_STREAM)
    }
    return try {
        stream.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.flush()
        }
        ExportWriteResult.Written
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        ExportWriteResult.Failed(ExportFailure.WRITE_ERROR)
    } catch (e: RuntimeException) {
        ExportWriteResult.Failed(ExportFailure.UNEXPECTED)
    }
}
