package it.fido.app

import android.app.Application
import androidx.room.withTransaction
import it.fido.app.data.CardRepository
import it.fido.app.data.FidoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FidoApplication : Application() {

    private val database: FidoDatabase by lazy { FidoDatabase.create(this) }

    val repository: CardRepository by lazy {
        CardRepository(
            dao = database.cardDao(),
            inTransaction = { block -> database.withTransaction(block) },
        )
    }

    /**
     * Ambito per le operazioni che devono concludersi anche se l'Activity che le ha avviate
     * viene chiusa o ricreata (per esempio una cancellazione confermata o un'importazione).
     */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
