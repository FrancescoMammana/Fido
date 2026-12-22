package it.fido.app.data

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Usa database Room reali su file con nomi dedicati, mai il database dell'app.
 * Ogni file viene eliminato prima e dopo il test.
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

        val first = runBlocking { dao.insert(CardEntity(name = "A", code = ean13, format = "EAN_13")) }
        val second = runBlocking { dao.insert(CardEntity(name = "B", code = ean13, format = "EAN_13")) }

        assertTrue(first > 0)
        assertEquals(-1L, second)
        assertEquals(1, runBlocking { dao.observeAll().first() }.size)
    }

    @Test
    fun cardsKeepTheOrderTheyWereAddedInAndCanBeReordered() {
        val repo = CardRepository(open("fido-test-order.db").cardDao())
        runBlocking { repo.add("esselunga", "1111", CodeFormat.CODE_128) }
        runBlocking { repo.add("Decathlon", "2222", CodeFormat.CODE_128) }
        val bennet = runBlocking { repo.add("Bennet", "3333", CodeFormat.CODE_128) } as AddResult.Added

        assertEquals(listOf("esselunga", "Decathlon", "Bennet"), runBlocking { repo.cards.first() }.map { it.name })

        assertTrue(runBlocking { repo.move(bennet.card.id, 0) })
        assertEquals(listOf("Bennet", "esselunga", "Decathlon"), runBlocking { repo.cards.first() }.map { it.name })
    }

    // --- migrazione dalla versione 1: nessuna carta persa, ordine di prima ---

    @Test
    fun migrationFromVersionOneKeepsCardsInTheirPreviousOrder() {
        val name = "fido-test-migration.db"
        createVersionOne(name, listOf("zeta" to "Z1", "Alfa" to "A1", "beta" to "B1", "alfa" to "A2"))

        val db = Room.databaseBuilder(context, FidoDatabase::class.java, name)
            .addMigrations(FidoDatabase.MIGRATION_1_2)
            .build()
            .also { openedDatabases += it }
        val repo = CardRepository(db.cardDao())

        val cards = runBlocking { repo.cards.first() }
        // Ordine della versione 1: per nome senza maiuscole, a parità per id.
        assertEquals(listOf("Alfa", "alfa", "beta", "zeta"), cards.map { it.name })
        assertEquals(listOf("A1", "A2", "B1", "Z1"), cards.map { it.code })
        assertTrue(cards.all { it.color == null })

        // Una carta nuova va in fondo.
        runBlocking { repo.add("Nuova", "N1", CodeFormat.CODE_128) }
        assertEquals("Nuova", runBlocking { repo.cards.first() }.last().name)
    }

    // --- migrazione dalla versione 2: il logo resta automatico, nessuna carta persa ---

    @Test
    fun migrationFromVersionTwoKeepsCardsAndTheirAutomaticLogo() {
        val name = "fido-test-migration-2.db"
        createVersionTwo(name, listOf("Esselunga" to "V1", "Spesa" to "V2"))

        val db = Room.databaseBuilder(context, FidoDatabase::class.java, name)
            .addMigrations(FidoDatabase.MIGRATION_1_2, FidoDatabase.MIGRATION_2_3)
            .build()
            .also { openedDatabases += it }
        val repo = CardRepository(db.cardDao())

        val cards = runBlocking { repo.cards.first() }
        assertEquals(listOf("Esselunga", "Spesa"), cards.map { it.name })
        assertEquals(listOf("V1", "V2"), cards.map { it.code })
        assertTrue(cards.all { it.logo == LogoChoice.Automatic })

        // Il logo scelto si salva e si rilegge dopo la riapertura.
        assertTrue(runBlocking { repo.updateAppearance(cards.first().id, "Spesa mamma", null, LogoChoice.Chain("coop")) })
        assertEquals(LogoChoice.Chain("coop"), runBlocking { repo.get(cards.first().id) }?.logo)
    }

    @Test
    fun migrationFromVersionOneReachesTheLatestVersion() {
        val name = "fido-test-migration-1-3.db"
        createVersionOne(name, listOf("Esselunga" to "Z9"))

        val db = Room.databaseBuilder(context, FidoDatabase::class.java, name)
            .addMigrations(FidoDatabase.MIGRATION_1_2, FidoDatabase.MIGRATION_2_3)
            .build()
            .also { openedDatabases += it }

        val cards = runBlocking { CardRepository(db.cardDao()).cards.first() }
        assertEquals(listOf("Esselunga"), cards.map { it.name })
        assertEquals(listOf(LogoChoice.Automatic), cards.map { it.logo })
    }

    /**
     * Crea un database come lo lasciava la versione 2 dell'app: stessa tabella di `2.json`, con le carte
     * date (nome, codice) e posizioni in ordine.
     */
    private fun createVersionTwo(name: String, rows: List<Pair<String, String>>) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `code` TEXT NOT NULL, `format` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL DEFAULT 0, `color` INTEGER)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cards_code` ON `cards` (`code`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$VERSION_TWO_HASH')")
            rows.forEachIndexed { index, (cardName, code) ->
                db.execSQL(
                    "INSERT INTO cards (name, code, format, position) VALUES (?, ?, 'CODE_128', ?)",
                    arrayOf<Any>(cardName, code, index),
                )
            }
            db.version = 2
        }
    }

    /** Crea un database come lo lasciava la versione 1 dell'app, con le carte date (nome, codice). */
    private fun createVersionOne(name: String, rows: List<Pair<String, String>>) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `cards` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `code` TEXT NOT NULL, `format` TEXT NOT NULL)",
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_cards_code` ON `cards` (`code`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$VERSION_ONE_HASH')")
            rows.forEach { (cardName, code) ->
                db.execSQL("INSERT INTO cards (name, code, format) VALUES (?, ?, 'CODE_128')", arrayOf(cardName, code))
            }
            db.version = 1
        }
    }

    @Test
    fun cardsSurviveReopenAndDeletedCardsDoNotReturn() {
        val name = "fido-test-persistence.db"
        val firstDb = open(name)
        val repo = CardRepository(firstDb.cardDao())
        runBlocking { repo.add("Esselunga", ean13, CodeFormat.EAN_13) }
        val toDelete = (runBlocking { repo.add("Decathlon", "AB-12", CodeFormat.CODE_128) } as AddResult.Added).card
        assertTrue(runBlocking { repo.delete(toDelete.id) })
        firstDb.close()

        val reopened = CardRepository(open(name).cardDao())

        val cards = runBlocking { reopened.cards.first() }
        assertEquals(listOf("Esselunga"), cards.map { it.name })
        assertEquals(CodeFormat.EAN_13, cards.single().format)
        assertNull(runBlocking { reopened.get(toDelete.id) })
        assertEquals(
            AddResult.Duplicate(cards.single()),
            runBlocking { reopened.add("Nuova", ean13, null) },
        )
        // Il codice della carta cancellata è di nuovo libero dopo la riapertura.
        assertTrue(runBlocking { reopened.add("Di nuovo", "AB-12", CodeFormat.CODE_128) } is AddResult.Added)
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
                    runBlocking { repo.add("Esselunga $index", code, null) }
                }
            }
            val results = futures.map { it.get(TIMEOUT_SECONDS, TimeUnit.SECONDS) }

            assertEquals(1, results.count { it is AddResult.Added })
            assertEquals(PARALLEL_ADDS - 1, results.count { it is AddResult.Duplicate })
        } finally {
            pool.shutdownNow()
        }
        assertEquals(1, runBlocking { repo.cards.first() }.size)
    }

    @Test
    fun addAndDeleteWorkFromMainThread() {
        val repo = CardRepository(open("fido-test-main.db").cardDao())
        var added: AddResult? = null
        var deleted: Boolean? = null

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            added = runBlocking { repo.add("Esselunga", ean13, null) }
            deleted = runBlocking { repo.delete((added as AddResult.Added).card.id) }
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
            "fido-test-migration.db",
            "fido-test-migration-2.db",
            "fido-test-migration-1-3.db",
        )

        /** Impronta dello schema della versione 1, da `app/schemas/.../1.json`. */
        const val VERSION_ONE_HASH = "893326e2bc891896ccf64302d7896bc3"

        /** Impronta dello schema della versione 2, da `app/schemas/.../2.json`. */
        const val VERSION_TWO_HASH = "2c7fe427ddb6aed4f5dcbd4263ba34a2"
    }
}
