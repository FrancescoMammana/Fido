package it.fido.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Database dell'app. Schema esportato in `app/schemas`.
 * Nessuna migrazione distruttiva: ogni versione nuova fornisce la propria migrazione.
 *
 * - Versione 1: nome, codice, formato.
 * - Versione 2: ordine scelto dall'utente (`position`) e colore della tessera (`color`).
 * - Versione 3: logo scelto per la carta (`logo`), automatico per le carte esistenti.
 */
@Database(entities = [CardEntity::class], version = 3, exportSchema = true)
abstract class FidoDatabase : RoomDatabase() {

    abstract fun cardDao(): CardDao

    companion object {
        const val APP_DATABASE_NAME = "fido.db"

        /**
         * Aggiunge ordine e colore. Le carte esistenti tengono l'ordine che avevano (per nome, senza
         * distinguere maiuscole, poi per id) e il colore automatico.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN position INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cards ADD COLUMN color INTEGER")
                db.execSQL(
                    """
                    UPDATE cards SET position = (
                        SELECT COUNT(*) FROM cards AS other
                        WHERE other.name < cards.name COLLATE NOCASE
                            OR (other.name = cards.name COLLATE NOCASE AND other.id < cards.id)
                    )
                    """.trimIndent(),
                )
            }
        }

        /** Aggiunge il logo scelto. Nessuna riga toccata: le carte esistenti restano con il logo automatico. */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN logo TEXT")
            }
        }

        /**
         * Tutte le migrazioni, in ordine. Unico elenco: l'app e i test le registrano da qui, così un test
         * prova le stesse migrazioni dell'app e una nuova versione non ne dimentica una.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

        fun create(context: Context): FidoDatabase =
            Room.databaseBuilder(context.applicationContext, FidoDatabase::class.java, APP_DATABASE_NAME)
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
