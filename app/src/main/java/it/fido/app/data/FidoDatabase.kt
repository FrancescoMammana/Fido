package it.fido.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Database dell'app. Versione 1, schema esportato in `app/schemas`.
 * Nessuna migrazione distruttiva: una futura versione deve fornire la migrazione.
 */
@Database(entities = [CardEntity::class], version = 1, exportSchema = true)
abstract class FidoDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao

    companion object {
        const val APP_DATABASE_NAME = "fido.db"

        fun create(context: Context): FidoDatabase =
            Room.databaseBuilder(context.applicationContext, FidoDatabase::class.java, APP_DATABASE_NAME)
                .build()
    }
}
