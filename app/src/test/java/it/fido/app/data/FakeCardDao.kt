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

    override suspend fun orderedIds(): List<Long> = sorted().map { it.id }

    override suspend fun nextPosition(): Int = (rows.maxOfOrNull { it.position } ?: -1) + 1

    override suspend fun updatePosition(id: Long, position: Int): Int = update(id) { it.copy(position = position) }

    override suspend fun updateColor(id: Long, color: Int?): Int = update(id) { it.copy(color = color) }

    override suspend fun updateAppearance(id: Long, name: String, color: Int?, logo: String?): Int =
        update(id) { it.copy(name = name, color = color, logo = logo) }

    override suspend fun updateFormat(id: Long, format: String): Int = update(id) { it.copy(format = format) }

    private fun update(id: Long, transform: (CardEntity) -> CardEntity): Int {
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return 0
        rows[index] = transform(rows[index])
        publish()
        return 1
    }

    override suspend fun getById(id: Long): CardEntity? = rows.firstOrNull { it.id == id }

    override suspend fun findByCode(code: String): CardEntity? = rows.firstOrNull { it.code == code }

    override suspend fun deleteById(id: Long): Int {
        val removed = rows.removeAll { it.id == id }
        publish()
        return if (removed) 1 else 0
    }

    private fun publish() {
        flow.value = sorted()
    }

    /** Come la query: per posizione, poi per id. */
    private fun sorted(): List<CardEntity> = rows.sortedWith(compareBy({ it.position }, { it.id }))
}
