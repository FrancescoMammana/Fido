# Fidelity Card Widget: specifiche

## Obiettivo

App Android in Kotlin per gestire le carte fedeltà dell'utente. L'uso quotidiano avviene quasi esclusivamente dal widget sulla schermata home. L'app vera e propria serve per la configurazione iniziale e per le due schermate di aggiunta (fotocamera e inserimento manuale), che il widget richiama.

## Tipi di carta

Le carte possono avere:
- un codice a barre lineare (EAN-13, Code 128 o simili), nella maggior parte dei casi;
- un QR code, in alcuni casi.

Ogni carta ha almeno:
- un nome (es. "Esselunga", "Decathlon");
- un codice (il numero stampato sotto il codice a barre);
- un formato del codice (barcode lineare oppure QR);
- un identificativo interno.

## Il widget (funzione principale)

- Mostra tutte le carte in un elenco scorrevole, con il nome di ciascuna, in uno stile simile al widget di Klarna.
- Toccando una carta, il widget mostra subito il suo codice a barre (o QR), a schermo pieno o quasi, pronto da far leggere alla cassa.
- Ha un pulsante "Aggiungi" che apre due possibilità: aggiunta con fotocamera oppure aggiunta manuale. Ciascuna apre una schermata dell'app.
- Ogni carta può essere cancellata direttamente dal widget, con una conferma prima di eliminarla.
- Il widget si aggiorna subito dopo ogni modifica, senza bisogno di riavviare il telefono.

## App: configurazione iniziale

- Al primo avvio, l'app permette di importare un elenco di carte da un file XML o JSON.
- Ogni voce contiene almeno nome e codice.
- Il formato esatto dell'export di Klarna non è ancora noto: il parser deve essere tollerante, segnalare le voci che non riesce a leggere e importare comunque il resto.
- L'importazione non crea duplicati se una carta con lo stesso codice esiste già.
- Nella stessa schermata è possibile vedere e gestire l'elenco completo delle carte, come alternativa al widget.

## Aggiunta manuale

- L'utente inserisce nome e codice.
- L'app genera il codice a barre (Code 128 o EAN-13, a seconda della validità del codice inserito) oppure il QR code.
- Se il codice non è valido per il formato scelto, l'app lo segnala e non salva la carta.

## Aggiunta con fotocamera

- Si apre una schermata con la fotocamera.
- L'app legge il codice a barre sul retro della carta.
- Se possibile, legge anche il testo stampato vicino al codice (il numero della carta) e lo propone come codice.
- L'utente conferma o corregge nome e codice prima del salvataggio.
- Si salvano solo i dati, non l'immagine della carta.
- Al termine, il widget si aggiorna.

## Cancellazione

- Dal widget e dall'app si può cancellare una carta.
- Prima della cancellazione viene chiesta una conferma.

## Dati

- Salvataggio locale, sul dispositivo. Nessun account e nessun server.
- Persistenza con Room, oppure con un file JSON se Room risulta eccessivo per la prima versione.
- I dati non lasciano il dispositivo.

## Vincoli tecnici

- Linguaggio: Kotlin.
- Versione minima di Android: 8.0 (API 26), salvo motivi tecnici per alzarla.
- Widget: Jetpack Glance oppure AppWidgetProvider classico, a scelta motivata nel piano.
- Generazione dei codici e lettura dei barcode: libreria ZXing oppure ML Kit, a scelta motivata nel piano.
- Un widget Android non può aprire la fotocamera direttamente: la scansione avviene in una schermata dell'app, che poi aggiorna il widget.

## Fuori scope per la prima versione

- Sincronizzazione tra dispositivi o cloud.
- Notifiche, promozioni o saldo dei punti.
- Pubblicazione sul Play Store.
- Supporto a iPhone.

## Test richiesti

- Test unitari per: generazione del codice, validazione del codice, parsing di XML e JSON, regole di deduplicazione.
- Test strumentali sull'emulatore per: aggiunta manuale, cancellazione con conferma, aggiornamento del widget, visualizzazione del codice.
- Il piano deve indicare quali test girano su ogni issue.

## Criteri di accettazione

- Dal widget si apre il codice di una carta con due tocchi al massimo, senza entrare nell'app.
- Una carta aggiunta a mano o con la fotocamera compare nel widget subito.
- Un codice non valido non viene salvato.
- L'importazione da XML o JSON non si blocca su voci malformate.
- Le carte cancellate non tornano dopo un riavvio.