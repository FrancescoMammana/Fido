package it.fido.app.data

import it.fido.app.domain.CodeFormat
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CardRepositoryAddAllTest {

    private val ean13 = "4006381333931"

    @Test
    fun addAll_returnsOneResultPerEntryInOrder() = runBlocking {
        val repo = CardRepository(FakeCardDao())

        val results = repo.addAll(
            listOf(
                NewCard("Esselunga", ean13, CodeFormat.EAN_13),
                NewCard("   ", "AB-1", null),
                NewCard("Duplicata", "4006 381 333931", null),
                NewCard("Decathlon", "AB-2", CodeFormat.CODE_128),
            ),
        )

        assertEquals(4, results.size)
        assertTrue(results[0] is AddResult.Added)
        assertEquals(AddResult.InvalidName, results[1])
        assertTrue(results[2] is AddResult.Duplicate)
        assertTrue(results[3] is AddResult.Added)
    }

    @Test
    fun addAll_notifiesOnceForWholeBatch() = runBlocking {
        var calls = 0
        val repo = CardRepository(FakeCardDao(), onChanged = { calls++ })

        repo.addAll((1..30).map { NewCard("Carta $it", "CODICE-$it", null) })

        assertEquals(1, calls)
    }

    @Test
    fun addAll_doesNotNotifyWhenNothingAdded() = runBlocking {
        var calls = 0
        val repo = CardRepository(FakeCardDao(), onChanged = { calls++ })

        repo.addAll(listOf(NewCard(" ", "AB", null), NewCard("X", "", null)))

        assertEquals(0, calls)
    }

    @Test
    fun addAll_emptyListDoesNothing() = runBlocking {
        var calls = 0
        val dao = FakeCardDao()
        val repo = CardRepository(dao, onChanged = { calls++ })

        assertEquals(emptyList<AddResult>(), repo.addAll(emptyList()))
        assertEquals(0, calls)
        assertEquals(0, dao.insertCalls)
    }

    @Test
    fun addAll_usesOneTransactionEveryBatch() = runBlocking {
        var transactions = 0
        val repo = CardRepository(
            FakeCardDao(),
            inTransaction = { block ->
                transactions++
                block()
            },
        )

        repo.addAll((1..450).map { NewCard("Carta $it", "CODICE-$it", null) })

        assertEquals(3, transactions)
    }

    @Test
    fun addAll_errorMidWayRethrowsAndNotifiesOnceIfSomethingWasAdded() = runBlocking {
        var calls = 0
        val dao = FakeCardDao()
        // Il primo blocco da 200 è confermato; l'errore arriva nel secondo.
        dao.failOnInsertCall = 250
        val repo = CardRepository(dao, onChanged = { calls++ })

        try {
            repo.addAll((1..300).map { NewCard("Carta $it", "CODICE-$it", null) })
            fail("L'errore del database doveva essere rilanciato")
        } catch (e: IllegalStateException) {
            assertEquals("Errore simulato del database", e.message)
        }

        assertEquals(1, calls)
        assertTrue(dao.rows.size >= 200)
    }

    @Test
    fun addAll_errorBeforeAnyAddDoesNotNotify() = runBlocking {
        var calls = 0
        val dao = FakeCardDao()
        dao.failOnInsertCall = 1
        val repo = CardRepository(dao, onChanged = { calls++ })

        try {
            repo.addAll(listOf(NewCard("Prima", "CODICE-1", null)))
            fail("L'errore doveva essere rilanciato")
        } catch (e: IllegalStateException) {
            // Atteso.
        }

        assertEquals(0, calls)
    }
}
