package it.fido.app.data

import kotlinx.coroutines.flow.MutableStateFlow

/** DAO finto in memoria, condiviso dai test del repository e dell'importazione. */
internal class FakeCardDao : CardDao {
    val rows = mutableListOf<CardEntity>()
    private val flow = MutableStateFlow<List<CardEntity>>(emptyList())
    private var nextId = 1L
    var insertCalls = 0

    /** Se impostata, il prossimo insert trova prima questa riga, come farebbe un altro scrittore. */
    var conflictingWriterOnNextInsert: CardEntity? = null

    /** Se impostato, l'insert con questo numero (contando da 1) lancia un errore, come il database. */
    var failOnInsertCall: Int? = null

    override suspend fun insert(card: CardEntity): Long {
        insertCalls++
        if (insertCalls == failOnInsertCall) throw IllegalStateException("Errore simulato del database")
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
