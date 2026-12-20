package it.fido.app.importer

import java.io.IOException
import java.io.InputStream

/** Esito della lettura di un file di importazione. */
sealed interface ReadResult {
    data class Bytes(val bytes: ByteArray) : ReadResult

    data class Failed(val failure: ImportFailure) : ReadResult
}

/**
 * Legge il file aperto da [open] (in Android: il ContentResolver), con il limite di [maxBytes].
 * Kotlin puro, quindi testabile su JVM. Ogni eccezione del provider diventa un esito:
 * nessuna esce da qui.
 */
fun readImportFile(open: () -> InputStream?, maxBytes: Int): ReadResult =
    try {
        val stream = open() ?: return ReadResult.Failed(ImportFailure.NO_STREAM)
        val bytes = stream.use { readAtMost(it, maxBytes) }
            ?: return ReadResult.Failed(ImportFailure.TOO_LARGE)
        ReadResult.Bytes(bytes)
    } catch (e: SecurityException) {
        ReadResult.Failed(ImportFailure.DENIED)
    } catch (e: IOException) {
        ReadResult.Failed(ImportFailure.READ_ERROR)
    } catch (e: RuntimeException) {
        // IllegalArgumentException, IllegalStateException, UnsupportedOperationException... dei provider.
        ReadResult.Failed(ImportFailure.UNEXPECTED)
    }
