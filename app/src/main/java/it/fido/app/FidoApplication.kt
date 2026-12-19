package it.fido.app

import android.app.Application
import it.fido.app.data.CardRepository
import it.fido.app.data.FidoDatabase

class FidoApplication : Application() {

    private val database: FidoDatabase by lazy { FidoDatabase.create(this) }

    val repository: CardRepository by lazy { CardRepository(database.cardDao()) }
}
