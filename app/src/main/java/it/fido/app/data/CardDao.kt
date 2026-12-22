package it.fido.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {

    /** Restituisce l'id della riga inserita, oppure -1 se il codice esiste già. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(card: CardEntity): Long

    /** Tutte le carte nell'ordine scelto dall'utente. */
    @Query("SELECT * FROM cards ORDER BY position, id")
    fun observeAll(): Flow<List<CardEntity>>

    /** Gli id nell'ordine scelto dall'utente. */
    @Query("SELECT id FROM cards ORDER BY position, id")
    suspend fun orderedIds(): List<Long>

    /** Posizione di una carta nuova: dopo l'ultima. */
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM cards")
    suspend fun nextPosition(): Int

    /** Restituisce il numero di righe aggiornate. */
    @Query("UPDATE cards SET position = :position WHERE id = :id")
    suspend fun updatePosition(id: Long, position: Int): Int

    /** Restituisce il numero di righe aggiornate. */
    @Query("UPDATE cards SET color = :color WHERE id = :id")
    suspend fun updateColor(id: Long, color: Int?): Int

    /** Restituisce il numero di righe aggiornate. */
    /** Nome, colore e logo in un'unica scrittura. Restituisce il numero di righe aggiornate. */
    @Query("UPDATE cards SET name = :name, color = :color, logo = :logo WHERE id = :id")
    suspend fun updateAppearance(id: Long, name: String, color: Int?, logo: String?): Int

    @Query("UPDATE cards SET format = :format WHERE id = :id")
    suspend fun updateFormat(id: Long, format: String): Int

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getById(id: Long): CardEntity?

    @Query("SELECT * FROM cards WHERE code = :code")
    suspend fun findByCode(code: String): CardEntity?

    /** Restituisce il numero di righe cancellate. */
    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
