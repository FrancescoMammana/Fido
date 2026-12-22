package it.fido.app.importer

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportWriterTest {

    private val text = "{\"carte\": [] } àè 😀"

    @Test
    fun writesUtf8AndReportsSuccess() {
        val out = ByteArrayOutputStream()

        val result = writeExportFile({ out }, text)

        assertEquals(ExportWriteResult.Written, result)
        assertArrayEquals(text.toByteArray(Charsets.UTF_8), out.toByteArray())
    }

    @Test
    fun nullStreamIsNoStream() {
        assertEquals(
            ExportWriteResult.Failed(ExportFailure.NO_STREAM),
            writeExportFile({ null }, text),
        )
    }

    @Test
    fun openThrowingIsNoStream() {
        val result = writeExportFile({ throw IOException("apertura") }, text)

        assertEquals(ExportWriteResult.Failed(ExportFailure.NO_STREAM), result)
    }

    @Test
    fun securityExceptionOnOpenIsNoStream() {
        val result = writeExportFile({ throw SecurityException("negato") }, text)

        assertEquals(ExportWriteResult.Failed(ExportFailure.NO_STREAM), result)
    }

    @Test
    fun writeFailingHalfWayIsWriteError() {
        val stream = object : OutputStream() {
            private var written = 0

            override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

            override fun write(b: ByteArray, off: Int, len: Int) {
                if (written + len > 10) throw IOException("disco pieno")
                written += len
            }
        }

        val result = writeExportFile({ stream }, text)

        assertEquals(ExportWriteResult.Failed(ExportFailure.WRITE_ERROR), result)
    }

    @Test
    fun closeFailingIsWriteErrorEvenIfWriteWorked() {
        var closed = false
        val stream = object : ByteArrayOutputStream() {
            override fun close() {
                closed = true
                throw IOException("chiusura")
            }
        }

        val result = writeExportFile({ stream }, text)

        assertEquals(ExportWriteResult.Failed(ExportFailure.WRITE_ERROR), result)
        assertTrue(closed)
    }

    @Test
    fun flushFailingIsWriteError() {
        val stream = object : ByteArrayOutputStream() {
            override fun flush() {
                throw IOException("scarico")
            }
        }

        assertEquals(ExportWriteResult.Failed(ExportFailure.WRITE_ERROR), writeExportFile({ stream }, text))
    }

    @Test
    fun unexpectedRuntimeErrorIsUnexpected() {
        val stream = object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) {
                throw IllegalStateException("provider")
            }
        }

        assertEquals(ExportWriteResult.Failed(ExportFailure.UNEXPECTED), writeExportFile({ stream }, text))
    }

    @Test
    fun cancellationIsRethrown() {
        val stream = object : ByteArrayOutputStream() {
            override fun write(b: ByteArray, off: Int, len: Int) {
                throw CancellationException("annullata")
            }
        }

        assertThrows(CancellationException::class.java) { writeExportFile({ stream }, text) }
    }
}
