package it.fido.app.importer

import it.fido.app.data.CardRepository
import it.fido.app.data.FakeCardDao
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImporterTest {

    private val ean13 = "4006381333931"

    /** Un repository nuovo, con il conteggio delle notifiche di modifica. */
    private class Setup {
        var changes = 0
        val repository = CardRepository(FakeCardDao(), onChanged = { changes++ })
        val importer = CardImporter(repository)
    }

    @Test
    fun importsValidEntriesAndCountsThem() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText(
            """[{"name":"Esselunga","code":"$ean13"},{"name":"Decathlon","code":"AB-123"}]""",
        )

        assertEquals(2, summary.added)
        assertEquals(0, summary.duplicates)
        assertTrue(summary.problems.isEmpty())
        assertEquals(1, setup.changes)
    }

    @Test
    fun duplicateInsideTheFileIsCountedOnce() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText(
            """[{"name":"Esselunga","code":"$ean13"},{"name":"Esselunga bis","code":"4006 381 333931"}]""",
        )

        assertEquals(1, summary.added)
        assertEquals(1, summary.duplicates)
    }

    @Test
    fun cardAlreadySavedIsReportedAsDuplicate() = runBlocking {
        val setup = Setup()
        val text = """[{"name":"Esselunga","code":"$ean13"},{"name":"Coop","code":"AB-7"}]"""
        setup.importer.importText(text)

        val second = setup.importer.importText(text)

        assertEquals(0, second.added)
        assertEquals(2, second.duplicates)
        assertTrue(second.problems.isEmpty())
        // Il secondo import non ha cambiato nulla: nessuna notifica in più.
        assertEquals(1, setup.changes)
    }

    @Test
    fun malformedEntriesAreReportedAndTheRestIsImported() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText(
            """[
                {"name":"Esselunga","code":"$ean13"},
                {"name":"Senza codice"},
                {"code":"123"},
                {"name":"Decathlon","code":"AB-123"}
            ]""",
        )

        assertEquals(2, summary.added)
        assertEquals(listOf(2, 3), summary.problems.map { it.position })
        assertEquals(listOf(ImportReason.MISSING_CODE, ImportReason.MISSING_NAME), summary.problems.map { it.reason })
        assertEquals(listOf("Senza codice", null), summary.problems.map { it.name })
    }

    @Test
    fun invalidCodeIsReportedWithNameAndPosition() = runBlocking {
        val setup = Setup()
        val tooLong = "A".repeat(60)

        val summary = setup.importer.importText("""[{"name":"Lunga","code":"$tooLong"},{"name":"Ok","code":"AB-1"}]""")

        assertEquals(1, summary.added)
        val problem = summary.problems.single()
        assertEquals(1, problem.position)
        assertEquals(ImportReason.INVALID_CODE, problem.reason)
        assertEquals("Lunga", problem.name)
    }

    @Test
    fun unrecognizedFileGivesDedicatedProblemAndNoWrite() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText("questo non è un elenco")

        assertEquals(0, summary.added)
        assertEquals(0, summary.duplicates)
        assertEquals(listOf(ImportReason.UNRECOGNIZED_FILE), summary.problems.map { it.reason })
        assertEquals(0, summary.problems.single().position)
        assertEquals(0, setup.changes)
    }

    @Test
    fun emptyContainerIsNotAProblem() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText("[]")

        assertEquals(0, summary.added)
        assertTrue(summary.problems.isEmpty())
        assertEquals(0, setup.changes)
    }

    @Test
    fun manyCardsGiveOneNotification() = runBlocking {
        val setup = Setup()
        val text = (1..250).joinToString(prefix = "[", postfix = "]") {
            """{"name":"Carta $it","code":"CODICE-$it"}"""
        }

        val summary = setup.importer.importText(text)

        assertEquals(250, summary.added)
        assertEquals(1, setup.changes)
    }

    @Test
    fun problemsAreInDocumentOrder() = runBlocking {
        val setup = Setup()

        val summary = setup.importer.importText(
            """[{"name":"Uno"},{"name":"Due","code":"AB-2"},{"name":"Tre"}]""",
        )

        assertEquals(listOf(1, 3), summary.problems.map { it.position })
        assertEquals(1, summary.added)
    }
}
