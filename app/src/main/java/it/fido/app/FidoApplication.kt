package it.fido.app

import android.app.Application
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.room.withTransaction
import it.fido.app.data.CardRepository
import it.fido.app.data.FidoDatabase
import it.fido.app.widget.CardsWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FidoApplication : Application() {

    private val database: FidoDatabase by lazy { FidoDatabase.create(this) }

    val repository: CardRepository by lazy {
        CardRepository(
            dao = database.cardDao(),
            onChanged = { refreshWidget() },
            inTransaction = { block -> database.withTransaction(block) },
        )
    }

    /**
     * Ambito per le operazioni che devono concludersi anche se l'Activity che le ha avviate
     * viene chiusa o ricreata (per esempio una cancellazione confermata o un'importazione).
     */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * Aggiorna il widget in una coroutine a parte: il salvataggio non aspetta il widget, e un errore
     * del widget non fa fallire né rallentare la modifica già avvenuta.
     */
    fun refreshWidget() {
        applicationScope.launch {
            try {
                CardsWidget().updateAll(this@FidoApplication)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Solo il tipo di errore: il messaggio potrebbe contenere dati delle carte.
                Log.w(TAG, "Aggiornamento del widget non riuscito: ${e.javaClass.simpleName}")
            }
        }
    }

    /**
     * Salva il nuovo ordine delle carte nell'ambito dell'applicazione: si salva anche se l'Activity si
     * chiude. Un errore non fa chiudere l'app: l'elenco torna all'ordine salvato.
     */
    fun saveOrder(orderedIds: List<Long>) {
        applicationScope.launch {
            try {
                repository.reorder(orderedIds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Salvataggio dell'ordine non riuscito: ${e.javaClass.simpleName}")
            }
        }
    }

    private companion object {
        const val TAG = "FidoApplication"
    }
}
