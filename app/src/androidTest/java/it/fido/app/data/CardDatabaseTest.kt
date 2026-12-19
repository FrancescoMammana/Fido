package it.fido.app.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.domain.CodeFormat
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Usa database Room reali su file con nomi dedicati, mai il database dell'app.
 * Ogni file viene eliminato prima e dopo il test.
 *
 * I test non usano i builder di kotlinx.coroutines: il classpath di test
 * strumentale ha una versione di kotlinx.coroutines diversa da quella del
 * dispositivo. Si usa solo la libreria standard di Kotlin (vedi [runSuspend]).
 */
@RunWith(AndroidJUnit4::class)
class CardDatabaseTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val ean13 = "4006381333931"
    private val openedDatabases = mutableListOf<FidoDatabase>()

    @Before
    fun setUp() {
        deleteAll()
    }

    @After
    fun tearDown() {
        openedDatabases.forEach { if (it.isOpen) it.close() }
        openedDatabases.clear()
        deleteAll()
    }

    @Test
    fun uniqueIndexRejectsSecondRowWithSameCode() {
        val db = open("fido-test-unique.db")
        db.openHelper.writableDatabase.execSQL("INSERT INTO cards (name, code, format) VALUES ('A', 'X1', 'CODE_128')")

        try {
            db.openHelper.writableDatabase.execSQL("INSERT INTO cards (name, code, format) VALUES ('B', 'X1', 'CODE_128')")
            fail("L'indice univoco doveva rifiutare il secondo codice uguale")
        } catch (e: SQLiteConstraintException) {
            // Atteso: il vincolo è applicato dal database.
        }
    }

    @Test
    fun daoInsertWithIgnoreReturnsMinusOneForExistingCode() {
        val dao = open("fido-test-ignore.db").cardDao()

        val first = runSuspend { dao.insert(CardEntity(name = "A", code = ean13, format = "EAN_13")) }
        val second = runSuspend { dao.insert(CardEntity(name = "B", code = ean13, format = "EAN_13")) }

        assertTrue(first > 0)
        assertEquals(-1L, second)
        assertEquals(1, runSuspend { dao.observeAll().first() }.size)
    }

    @Test
    fun cardsAreOrderedByNameIgnoringCaseThenId() {
        val repo = CardRepository(open("fido-test-order.db").cardDao())
        runSuspend { repo.add("esselunga", "1111", CodeFormat.CODE_128) }
        runSuspend { repo.add("Decathlon", "2222", CodeFormat.CODE_128) }
        runSuspend { repo.add("Bennet", "3333", CodeFormat.CODE_128) }
        runSuspend { repo.add("Esselunga", "4444", CodeFormat.CODE_128) }

        val names = runSuspend { repo.cards.first() }.map { it.name }

        assertEquals(listOf("Bennet", "Decathlon", "esselunga", "Esselunga"), names)
    }

    @Test
    fun cardsSurviveReopenAndDeletedCardsDoNotReturn() {
        val name = "fido-test-persistence.db"
        val firstDb = open(name)
        val repo = CardRepository(firstDb.cardDao())
        runSuspend { repo.add("Esselunga", ean13, CodeFormat.EAN_13) }
        val toDelete = (runSuspend { repo.add("Decathlon", "AB-12", CodeFormat.CODE_128) } as AddResult.Added).card
        assertTrue(runSuspend { repo.delete(toDelete.id) })
        firstDb.close()

        val reopened = CardRepository(open(name).cardDao())

        val cards = runSuspend { reopened.cards.first() }
        assertEquals(listOf("Esselunga"), cards.map { it.name })
        assertEquals(CodeFormat.EAN_13, cards.single().format)
        assertNull(runSuspend { reopened.get(toDelete.id) })
        assertEquals(
            AddResult.Duplicate(cards.single()),
            runSuspend { reopened.add("Nuova", ean13, null) },
        )
        // Il codice della carta cancellata è di nuovo libero dopo la riapertura.
        assertTrue(runSuspend { reopened.add("Di nuovo", "AB-12", CodeFormat.CODE_128) } is AddResult.Added)
    }

    @Test
    fun parallelAddsOfSameCodeStoreExactlyOneCard() {
        val repo = CardRepository(open("fido-test-concurrency.db").cardDao())
        val start = CyclicBarrier(PARALLEL_ADDS)
        val pool = Executors.newFixedThreadPool(PARALLEL_ADDS)
        try {
            val futures = (1..PARALLEL_ADDS).map { index ->
                pool.submit<AddResult> {
                    start.await()
                    // Spazi diversi sullo stesso codice: la normalizzazione li rende uguali.
                    val code = if (index % 2 == 0) ean13 else "4006 381 333931"
                    runSuspend { repo.add("Esselunga $index", code, null) }
                }
            }
            val results = futures.map { it.get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }

            assertEquals(1, results.count { it is AddResult.Added })
            assertEquals(PARALLEL_ADDS - 1, results.count { it is AddResult.Duplicate })
        } finally {
            pool.shutdownNow()
        }
        assertEquals(1, runSuspend { repo.cards.first() }.size)
    }

    @Test
    fun addAndDeleteWorkFromMainThread() {
        val repo = CardRepository(open("fido-test-main.db").cardDao())
        var added: AddResult? = null
        var deleted: Boolean? = null

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            added = runSuspend { repo.add("Esselunga", ean13, null) }
            deleted = runSuspend { repo.delete((added as AddResult.Added).card.id) }
        }

        assertTrue(added is AddResult.Added)
        assertEquals(true, deleted)
    }

    private fun open(name: String): FidoDatabase {
        val db = Room.databaseBuilder(context, FidoDatabase::class.java, name).build()
        openedDatabases += db
        return db
    }

    private fun deleteAll() {
        TEST_NAMES.forEach { context.deleteDatabase(it) }
    }

    /**
     * Esegue una funzione suspend e attende il risultato con la sola libreria standard.
     * Le funzioni di Room restano sicure dal main thread: riprendono sul proprio executor.
     */
    private fun <T> runSuspend(block: suspend () -> T): T {
        val done = CountDownLatch(1)
        var outcome: Result<T>? = null
        block.startCoroutine(
            Continuation(EmptyCoroutineContext) { result ->
                outcome = result
                done.countDown()
            },
        )
        check(done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "Operazione non completata in tempo" }
        return outcome!!.getOrThrow()
    }

    private companion object {
        const val PARALLEL_ADDS = 10
        const val TIMEOUT_SECONDS = 30L
        val TEST_NAMES = listOf(
            "fido-test-unique.db",
            "fido-test-ignore.db",
            "fido-test-order.db",
            "fido-test-persistence.db",
            "fido-test-concurrency.db",
            "fido-test-main.db",
        )
    }
}
