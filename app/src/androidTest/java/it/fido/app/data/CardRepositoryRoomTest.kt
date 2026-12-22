package it.fido.app.data

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.domain.CodeFormat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `addAll` su un database Room vero, con `withTransaction`. Il file è dedicato e viene
 * eliminato prima e dopo ogni test: mai il database dell'app.
 */
@RunWith(AndroidJUnit4::class)
class CardRepositoryRoomTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "fido-test-addall.db"
    private lateinit var db: FidoDatabase

    @Before
    fun open() {
        context.deleteDatabase(dbName)
        db = Room.databaseBuilder(context, FidoDatabase::class.java, dbName).build()
    }

    @After
    fun close() {
        db.close()
        context.deleteDatabase(dbName)
    }

    private fun repository(dao: CardDao, onChanged: suspend () -> Unit = {}) = CardRepository(
        dao = dao,
        onChanged = onChanged,
        inTransaction = { block -> db.withTransaction(block) },
    )

    private fun entries(count: Int) = (1..count).map { NewCard("Carta $it", "ROOM-%05d".format(it), CodeFormat.CODE_128) }

    @Test
    fun errorInSecondBatchRollsBackOnlyThatBatch() = runBlocking {
        var changes = 0
        // Il 250° insert (secondo blocco, a metà) lancia l'errore: quel blocco si annulla.
        val failing = FailingCardDao(db.cardDao(), failOnInsertCall = 250)
        val repo = repository(failing, onChanged = { changes++ })

        try {
            repo.addAll(entries(300))
            fail("L'errore del database doveva essere rilanciato")
        } catch (e: IllegalStateException) {
            assertEquals("Errore simulato del database", e.message)
        }

        // Il primo blocco da 200 è confermato, il secondo è stato annullato del tutto.
        assertEquals(200, db.cardDao().observeAll().first().size)
        assertEquals(1, changes)
    }

    @Test
    fun twoThousandEntriesAreSavedInTime() = runBlocking {
        var changes = 0
        val repo = repository(db.cardDao(), onChanged = { changes++ })

        val started = System.nanoTime()
        val results = repo.addAll(entries(2_000))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000

        assertEquals(2_000, results.count { it is AddResult.Added })
        assertEquals(2_000, db.cardDao().observeAll().first().size)
        assertEquals(1, changes)
        assertTrue("Importazione di 2.000 voci troppo lenta: $elapsedMs ms", elapsedMs < TIMEOUT_MS)
    }

    /** DAO che inoltra al database vero, ma lancia un errore all'insert numero [failOnInsertCall]. */
    private class FailingCardDao(
        private val delegate: CardDao,
        private val failOnInsertCall: Int,
    ) : CardDao {
        private var inserts = 0

        override suspend fun insert(card: CardEntity): Long {
            inserts++
            if (inserts == failOnInsertCall) throw IllegalStateException("Errore simulato del database")
            return delegate.insert(card)
        }

        override fun observeAll() = delegate.observeAll()

        override suspend fun getById(id: Long) = delegate.getById(id)

        override suspend fun findByCode(code: String) = delegate.findByCode(code)

        override suspend fun deleteById(id: Long) = delegate.deleteById(id)

        override suspend fun orderedIds() = delegate.orderedIds()

        override suspend fun nextPosition() = delegate.nextPosition()

        override suspend fun updatePosition(id: Long, position: Int) = delegate.updatePosition(id, position)

        override suspend fun updateColor(id: Long, color: Int?) = delegate.updateColor(id, color)

        override suspend fun updateAppearance(id: Long, name: String, color: Int?, logo: String?) =
            delegate.updateAppearance(id, name, color, logo)

        override suspend fun updateFormat(id: Long, format: String) = delegate.updateFormat(id, format)
    }

    private companion object {
        const val TIMEOUT_MS = 30_000L
    }
}
