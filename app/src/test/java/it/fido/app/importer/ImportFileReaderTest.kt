package it.fido.app.importer

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportFileReaderTest {

    @Test
    fun fileWithinLimitIsRead() {
        val result = readImportFile({ ByteArrayInputStream(byteArrayOf(1, 2, 3)) }, maxBytes = 10)

        assertArrayEquals(byteArrayOf(1, 2, 3), (result as ReadResult.Bytes).bytes)
    }

    @Test
    fun fileOneByteOverLimitIsTooLarge() {
        val result = readImportFile({ ByteArrayInputStream(ByteArray(11)) }, maxBytes = 10)

        assertEquals(ImportFailure.TOO_LARGE, (result as ReadResult.Failed).failure)
    }

    @Test
    fun deniedPermissionIsDenied() {
        val result = readImportFile({ throw SecurityException("negato") }, maxBytes = 10)

        assertEquals(ImportFailure.DENIED, (result as ReadResult.Failed).failure)
    }

    @Test
    fun nullStreamIsNoStream() {
        val result = readImportFile({ null }, maxBytes = 10)

        assertEquals(ImportFailure.NO_STREAM, (result as ReadResult.Failed).failure)
    }

    @Test
    fun ioExceptionOnOpenIsReadError() {
        val result = readImportFile({ throw IOException("file non trovato") }, maxBytes = 10)

        assertEquals(ImportFailure.READ_ERROR, (result as ReadResult.Failed).failure)
    }

    @Test
    fun ioExceptionInTheMiddleOfReadingIsReadError() {
        val broken = object : InputStream() {
            private var calls = 0
            override fun read(): Int = throw IOException("letto male")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                calls++
                if (calls > 1) throw IOException("connessione persa")
                b[off] = 1
                return 1
            }
        }

        val result = readImportFile({ broken }, maxBytes = 1_000)

        assertEquals(ImportFailure.READ_ERROR, (result as ReadResult.Failed).failure)
    }

    @Test
    fun unexpectedRuntimeExceptionOnOpenIsUnexpected() {
        val result = readImportFile({ throw IllegalStateException("provider rotto") }, maxBytes = 10)

        assertEquals(ImportFailure.UNEXPECTED, (result as ReadResult.Failed).failure)
    }

    @Test
    fun unexpectedRuntimeExceptionWhileReadingIsUnexpected() {
        val broken = object : InputStream() {
            override fun read(): Int = throw UnsupportedOperationException("non supportato")
        }

        val result = readImportFile({ broken }, maxBytes = 10)

        assertEquals(ImportFailure.UNEXPECTED, (result as ReadResult.Failed).failure)
    }
}
