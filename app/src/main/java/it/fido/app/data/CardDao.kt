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

    @Query("SELECT * FROM cards ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun getById(id: Long): CardEntity?

    @Query("SELECT * FROM cards WHERE code = :code")
    suspend fun findByCode(code: String): CardEntity?

    /** Restituisce il numero di righe cancellate. */
    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
