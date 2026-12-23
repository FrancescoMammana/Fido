package it.fido.app.data

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice
import it.fido.app.importer.CardExporter
import it.fido.app.importer.CardImporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ripristino dal file esportato: colore e logo nello stesso inserimento, duplicati intatti, ordine. */
class CardRepositoryExportRestoreTest {

    @Test
    fun addAllStoresColorAndLogoInTheSameRow() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)

        val results = repo.addAll(
            listOf(NewCard("Conad", "AB-1", CodeFormat.CODE_128, color = 0xFF0A7D3B.toInt(), logo = LogoChoice.Chain("conad"))),
        )

        val added = (results.single() as AddResult.Added).card
        assertEquals(0xFF0A7D3B.toInt(), added.color)
        assertEquals(LogoChoice.Chain("conad"), added.logo)
        assertEquals(0xFF0A7D3B.toInt(), dao.rows.single().color)
        assertEquals("conad", dao.rows.single().logo)
    }

    @Test
    fun duplicateKeepsTheExistingCardUnchanged() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)
        repo.add("Vecchio", "AB-1", CodeFormat.CODE_128, color = null)

        val results = repo.addAll(
            listOf(NewCard("Nuovo", "AB-1", CodeFormat.CODE_128, color = 0xFF112233.toInt(), logo = LogoChoice.None)),
        )

        assertTrue(results.single() is AddResult.Duplicate)
        assertEquals("Vecchio", dao.rows.single().name)
        assertEquals(null, dao.rows.single().color)
        assertEquals(null, dao.rows.single().logo)
    }

    @Test
    fun restoredCardsGoAfterExistingOnesInFileOrder() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)
        repo.add("Già presente", "AB-0", CodeFormat.CODE_128)

        repo.addAll((1..3).map { NewCard("Carta $it", "AB-$it", CodeFormat.CODE_128) })

        assertEquals(listOf("Già presente", "Carta 1", "Carta 2", "Carta 3"), dao.sortedNames())
    }

    @Test
    fun exportThenRestoreOnEmptyPhoneGivesIdenticalCardsInSameOrder() = runBlocking {
        val source = CardRepository(FakeCardDao())
        source.add("Esselunga", "4006381333931", null)
        source.add("Ottica \"Rossi\"", "96385074", CodeFormat.EAN_8, color = 0xFF112233.toInt())
        source.add("Code 128 lungo", "4006381333931", CodeFormat.CODE_128, color = null)
        source.add("Conad", "AB-7", CodeFormat.CODE_128)
        val before = source.cards.first()
        val json = CardExporter.toJson(before)

        val target = CardRepository(FakeCardDao())
        val summary = CardImporter(target).importText(json)

        assertEquals(before.size, summary.added)
        assertTrue(summary.problems.isEmpty())
        assertEquals(before.map(::identity), target.cards.first().map(::identity))
    }

    private fun identity(card: Card) = listOf(card.name, card.code, card.format, card.color, card.logo)

    private fun FakeCardDao.sortedNames(): List<String> = rows.sortedBy { it.position }.map { it.name }
}
