package it.fido.app.data

import it.fido.app.domain.LogoChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ordine scelto dall'utente e colore della tessera. */
class CardRepositoryOrderTest {

    private var changes = 0
    private val dao = FakeCardDao()
    private val repo = CardRepository(dao, onChanged = { changes++ })

    private suspend fun names(): List<String> = repo.cards.first().map { it.name }

    private suspend fun addThree(): List<Long> = listOf("Zeta", "alfa", "Beta").mapIndexed { index, name ->
        (repo.add(name, "CODICE-$index", null) as AddResult.Added).card.id
    }

    @Test
    fun newCardsGoAtTheEndNotInAlphabeticalOrder() = runBlocking {
        addThree()

        assertEquals(listOf("Zeta", "alfa", "Beta"), names())
        assertEquals(listOf(0, 1, 2), dao.rows.map { it.position })
    }

    @Test
    fun reorderPutsCardsInTheRequestedOrder() = runBlocking {
        val (zeta, alfa, beta) = addThree()
        changes = 0

        assertTrue(repo.reorder(listOf(beta, zeta, alfa)))

        assertEquals(listOf("Beta", "Zeta", "alfa"), names())
        assertEquals(1, changes)
    }

    @Test
    fun reorderWithSameOrderChangesNothing() = runBlocking {
        val ids = addThree()
        changes = 0

        assertFalse(repo.reorder(ids))
        assertEquals(0, changes)
    }

    @Test
    fun reorderIgnoresUnknownIdsAndKeepsMissingCardsAfter() = runBlocking {
        val (zeta, alfa, beta) = addThree()

        repo.reorder(listOf(999L, beta, beta))

        // Beta in testa; Zeta e alfa, non citate, restano dopo nel loro ordine.
        assertEquals(listOf("Beta", "Zeta", "alfa"), names())
        repo.add("Nuova", "CODICE-9", null)
        assertEquals(listOf("Beta", "Zeta", "alfa", "Nuova"), names())
        assertEquals(listOf(beta, zeta, alfa), repo.cards.first().take(3).map { it.id })
    }

    @Test
    fun moveSendsACardToTheGivenIndex() = runBlocking {
        val (_, _, beta) = addThree()

        assertTrue(repo.move(beta, 0))
        assertEquals(listOf("Beta", "Zeta", "alfa"), names())

        assertTrue(repo.move(beta, 99))
        assertEquals(listOf("Zeta", "alfa", "Beta"), names())

        assertFalse(repo.move(12345L, 0))
    }

    @Test
    fun colorIsSavedOnAddAndCanBeChangedOrReset() = runBlocking {
        val red = 0xFFD7322C.toInt()
        val added = repo.add("Palestra", "CODICE-1", null, color = red) as AddResult.Added
        assertEquals(red, added.card.color)
        assertEquals(red, repo.get(added.card.id)?.color)
        changes = 0

        assertTrue(repo.updateAppearance(added.card.id, "Palestra", null, LogoChoice.Automatic))
        assertNull(repo.get(added.card.id)?.color)
        assertEquals(1, changes)

        assertFalse(repo.updateAppearance(999L, "Palestra", red, LogoChoice.Automatic))
        assertEquals(1, changes)
    }

    @Test
    fun importedCardsKeepTheFileOrderAfterExistingOnes() = runBlocking {
        repo.add("Prima", "CODICE-0", null)

        repo.addAll(listOf(NewCard("Zeta", "CODICE-1", null), NewCard("Alfa", "CODICE-2", null)))

        assertEquals(listOf("Prima", "Zeta", "Alfa"), names())
    }
}
