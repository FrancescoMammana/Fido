package it.fido.app.data

import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Modifica di nome, colore e logo: [CardRepository.updateAppearance]. */
class CardRepositoryAppearanceTest {

    private val ean13 = "4006381333931"

    private fun repoWithCard(dao: FakeCardDao = FakeCardDao()): Pair<FakeCardDao, Long> = runBlocking {
        val repo = CardRepository(dao)
        val added = repo.add("Esselunga", ean13, CodeFormat.EAN_13) as AddResult.Added
        dao to added.card.id
    }

    @Test
    fun updateChangesNameColorAndLogoAndKeepsCodeFormatAndPosition() = runBlocking {
        val dao = FakeCardDao()
        val (_, id) = repoWithCard(dao)
        val before = dao.rows.single()
        val repo = CardRepository(dao)

        assertTrue(repo.updateAppearance(id, "Spesa mamma", 0xFFD7322C.toInt(), LogoChoice.Chain("coop")))

        val after = repo.get(id)!!
        assertEquals("Spesa mamma", after.name)
        assertEquals(0xFFD7322C.toInt(), after.color)
        assertEquals(LogoChoice.Chain("coop"), after.logo)
        assertEquals(before.code, after.code)
        assertEquals(CodeFormat.EAN_13, after.format)
        assertEquals(before.position, dao.rows.single().position)
    }

    @Test
    fun nameIsTrimmedAndBlankNameIsRejectedWithoutWriting() = runBlocking {
        val dao = FakeCardDao()
        val (_, id) = repoWithCard(dao)
        val repo = CardRepository(dao)

        assertTrue(repo.updateAppearance(id, "  Spesa  ", null, LogoChoice.Automatic))
        assertEquals("Spesa", repo.get(id)!!.name)

        assertFalse(repo.updateAppearance(id, "   ", null, LogoChoice.None))
        assertEquals("Spesa", repo.get(id)!!.name)
        assertEquals(LogoChoice.Automatic, repo.get(id)!!.logo)
    }

    @Test
    fun missingCardReturnsFalse() = runBlocking {
        val repo = CardRepository(FakeCardDao())

        assertFalse(repo.updateAppearance(42, "Spesa", null, LogoChoice.Automatic))
    }

    @Test
    fun automaticLogoIsStoredAsNullAndNoLogoAsDash() = runBlocking {
        val dao = FakeCardDao()
        val (_, id) = repoWithCard(dao)
        val repo = CardRepository(dao)

        repo.updateAppearance(id, "Esselunga", null, LogoChoice.None)
        assertEquals("-", dao.rows.single().logo)

        repo.updateAppearance(id, "Esselunga", null, LogoChoice.Automatic)
        assertNull(dao.rows.single().logo)
    }

    @Test
    fun changeNotifiesOnlyWhenTheCardExists() = runBlocking {
        var notified = 0
        val dao = FakeCardDao()
        val repo = CardRepository(dao, onChanged = { notified++ })
        val added = repo.add("Esselunga", ean13, null) as AddResult.Added
        notified = 0

        repo.updateAppearance(added.card.id, "Coop", null, LogoChoice.Automatic)
        assertEquals(1, notified)

        repo.updateAppearance(99, "Coop", null, LogoChoice.Automatic)
        assertEquals(1, notified)
    }
}
