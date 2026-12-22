package it.fido.app.data

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice
import it.fido.app.importer.CardExporter
import it.fido.app.importer.CardImporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Esporta, svuota e importa su un database Room dedicato: il file ridà le stesse carte per nome,
 * codice, formato, colore, logo e ordine. Il file del database è eliminato prima e dopo il test.
 */
@RunWith(AndroidJUnit4::class)
class ExportRestoreRoomTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "fido-test-export-restore.db"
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

    private fun repository() = CardRepository(
        dao = db.cardDao(),
        inTransaction = { block -> db.withTransaction(block) },
    )

    @Test
    fun exportClearAndImportRestoresCardsIdentically() = runBlocking {
        val repo = repository()
        repo.add("Esselunga", "4006381333931", null)
        repo.add("Zeri iniziali", "000123", CodeFormat.CODE_128)
        repo.add("Code 128 lungo", "4006381333948", CodeFormat.CODE_128, color = 0xFF112233.toInt())
        val conad = (repo.add("Conad", "AB-7", CodeFormat.CODE_128) as it.fido.app.data.AddResult.Added).card
        repo.updateAppearance(conad.id, "Conad", 0xFF0A7D3B.toInt(), LogoChoice.Chain("conad"))
        val senzaLogo = (repo.add("Senza logo", "AB-8", CodeFormat.CODE_128) as it.fido.app.data.AddResult.Added).card
        repo.updateAppearance(senzaLogo.id, "Senza logo", null, LogoChoice.None)
        val before = repo.cards.first()
        assertEquals(5, before.size)
        assertEquals(CodeFormat.EAN_13, before.first { it.name == "Esselunga" }.format)
        assertEquals(CodeFormat.CODE_128, before.first { it.name == "Code 128 lungo" }.format)
        val json = CardExporter.toJson(before)

        before.forEach { repo.delete(it.id) }
        assertTrue(repo.cards.first().isEmpty())

        val summary = CardImporter(repo).importText(json)

        assertEquals(5, summary.added)
        assertTrue(summary.problems.isEmpty())
        val restored = repo.cards.first()
        assertEquals(before.map(::identity), restored.map(::identity))
        assertEquals(CodeFormat.EAN_13, restored.first { it.name == "Esselunga" }.format)
        assertEquals(CodeFormat.CODE_128, restored.first { it.name == "Code 128 lungo" }.format)
    }

    private fun identity(card: Card) = listOf(card.name, card.code, card.format, card.color, card.logo)
}
