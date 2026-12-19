package it.fido.app.data

import it.fido.app.domain.Card
import it.fido.app.domain.CodeError
import it.fido.app.domain.CodeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CardRepositoryTest {

    private val ean13 = "4006381333931"

    // --- esiti di add ---

    @Test
    fun add_validCodeIsSavedWithNormalizedValues() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)

        val result = repo.add("  Esselunga  ", " 4006 381-333931 ", CodeFormat.EAN_13)

        val added = result as AddResult.Added
        assertEquals(Card(id = 1, name = "Esselunga", code = ean13, format = CodeFormat.EAN_13), added.card)
        assertEquals(1, dao.rows.size)
    }

    @Test
    fun add_blankNameIsRejectedWithoutWriting() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)

        assertEquals(AddResult.InvalidName, repo.add("   ", ean13, null))
        assertEquals(0, dao.insertCalls)
    }

    @Test
    fun add_invalidCodeIsRejectedWithoutWriting() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao)

        // Cifra di controllo sbagliata per EAN-13.
        assertEquals(
            AddResult.InvalidCode(CodeError.WRONG_CHECKSUM),
            repo.add("Decathlon", "4006381333932", CodeFormat.EAN_13),
        )
        assertEquals(AddResult.InvalidCode(CodeError.EMPTY), repo.add("Decathlon", "  ", CodeFormat.QR))
        assertEquals(0, dao.insertCalls)
    }

    @Test
    fun add_nullFormatDetectsEan13() = runBlocking {
        val repo = CardRepository(FakeCardDao())

        val added = repo.add("Esselunga", ean13, null) as AddResult.Added

        assertEquals(CodeFormat.EAN_13, added.card.format)
    }

    @Test
    fun add_nullFormatFallsBackToCode128ForText() = runBlocking {
        val repo = CardRepository(FakeCardDao())

        val added = repo.add("Bennet", "AB-12", null) as AddResult.Added

        assertEquals(CodeFormat.CODE_128, added.card.format)
        assertEquals("AB-12", added.card.code)
    }

    @Test
    fun add_duplicateWithDifferentSpacingReturnsExisting() = runBlocking {
        val dao = FakeCardDao()
        val repo = CardRepository(dao, onChanged = {})
        val first = repo.add("Esselunga", ean13, null) as AddResult.Added

        val second = repo.add("Altro nome", "4006 381 333931", null)

        assertEquals(AddResult.Duplicate(first.card), second)
        assertEquals(1, dao.rows.size)
    }

    @Test
    fun add_duplicateIsDetectedAcrossFormats() = runBlocking {
        val repo = CardRepository(FakeCardDao())
        val first = repo.add("Esselunga", ean13, CodeFormat.EAN_13) as AddResult.Added

        // Stesso codice normalizzato, formato diverso: è comunque un duplicato.
        val second = repo.add("Esselunga 2", ean13, CodeFormat.CODE_128)

        assertEquals(AddResult.Duplicate(first.card), second)
    }

    @Test
    fun add_concurrentConflictReadsExistingCard() = runBlocking {
        val dao = FakeCardDao()
        // Un altro scrittore inserisce la stessa carta tra il controllo e l'inserimento.
        dao.conflictingWriterOnNextInsert = CardEntity(id = 7, name = "Coop", code = ean13, format = "EAN_13")
        val repo = CardRepository(dao)

        val result = repo.add("Esselunga", ean13, CodeFormat.EAN_13)

        assertEquals(AddResult.Duplicate(Card(7, "Coop", ean13, CodeFormat.EAN_13)), result)
        assertEquals(1, dao.rows.size)
    }

    // --- onChanged ---

    @Test
    fun onChanged_calledOnceAfterSuccessfulAdd() = runBlocking {
        var calls = 0
        val repo = CardRepository(FakeCardDao(), onChanged = { calls++ })

        repo.add("Esselunga", ean13, null)

        assertEquals(1, calls)
    }

    @Test
    fun onChanged_notCalledForAnyRejectedOrDuplicateAdd() = runBlocking {
        var calls = 0
        val repo = CardRepository(FakeCardDao(), onChanged = { calls++ })
        repo.add("Esselunga", ean13, null)
        calls = 0

        repo.add(" ", ean13, null)
        repo.add("Nuova", "4006381333932", CodeFormat.EAN_13)
        repo.add("Esselunga", ean13, null)

        assertEquals(0, calls)
    }

    @Test
    fun onChanged_calledOnlyWhenDeleteRemovesRow() = runBlocking {
        var calls = 0
        val repo = CardRepository(FakeCardDao(), onChanged = { calls++ })
        val id = (repo.add("Esselunga", ean13, null) as AddResult.Added).card.id
        calls = 0

        assertFalse(repo.delete(999))
        assertEquals(0, calls)

        assertTrue(repo.delete(id))
        assertEquals(1, calls)
    }

    @Test
    fun onChanged_exceptionDoesNotFailASavedAdd() = runBlocking {
        val repo = CardRepository(FakeCardDao(), onChanged = { throw IllegalStateException("widget") })

        val result = repo.add("Esselunga", ean13, null)

        assertTrue(result is AddResult.Added)
    }

    @Test
    fun onChanged_cancellationIsRethrown() {
        val repo = CardRepository(FakeCardDao(), onChanged = { throw CancellationException("annullata") })

        try {
            runBlocking { repo.add("Esselunga", ean13, null) }
            fail("La cancellazione doveva essere rilanciata")
        } catch (e: CancellationException) {
            assertEquals("annullata", e.message)
        }
    }

    // --- lettura e cancellazione ---

    @Test
    fun get_returnsCardOrNull() = runBlocking {
        val repo = CardRepository(FakeCardDao())
        val id = (repo.add("Esselunga", ean13, null) as AddResult.Added).card.id

        assertEquals("Esselunga", repo.get(id)?.name)
        assertNull(repo.get(999))
    }

    @Test
    fun cards_emitsCurrentRows() = runBlocking {
        val repo = CardRepository(FakeCardDao())
        repo.add("Esselunga", ean13, null)

        assertEquals(listOf("Esselunga"), repo.cards.first().map { it.name })
    }

    @Test
    fun toDomain_unknownFormatFallsBackToDetection() {
        val entity = CardEntity(name = "Esselunga", code = ean13, format = "FORMATO_FUTURO")

        assertEquals(CodeFormat.EAN_13, entity.toDomain().format)
    }

    // --- DAO finto in memoria ---

    private class FakeCardDao : CardDao {
        val rows = mutableListOf<CardEntity>()
        private val flow = MutableStateFlow<List<CardEntity>>(emptyList())
        private var nextId = 1L
        var insertCalls = 0

        /** Se impostata, il prossimo insert trova prima questa riga, come farebbe un altro scrittore. */
        var conflictingWriterOnNextInsert: CardEntity? = null

        override suspend fun insert(card: CardEntity): Long {
            insertCalls++
            conflictingWriterOnNextInsert?.let {
                rows.add(it)
                conflictingWriterOnNextInsert = null
                publish()
            }
            // Simula l'indice univoco su code con OnConflictStrategy.IGNORE.
            if (rows.any { it.code == card.code }) return -1L
            val id = nextId++
            rows.add(card.copy(id = id))
            publish()
            return id
        }

        override fun observeAll() = flow

        override suspend fun getById(id: Long): CardEntity? = rows.firstOrNull { it.id == id }

        override suspend fun findByCode(code: String): CardEntity? = rows.firstOrNull { it.code == code }

        override suspend fun deleteById(id: Long): Int {
            val removed = rows.removeAll { it.id == id }
            publish()
            return if (removed) 1 else 0
        }

        private fun publish() {
            flow.value = rows.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
        }
    }
}
