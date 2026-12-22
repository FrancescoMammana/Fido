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

- Mostra tutte le carte in una griglia scorrevole di tessere colorate, due per riga, in uno stile simile alle carte fedeltà di Klarna. Su ogni tessera c'è il nome della carta.
- Le carte compaiono nell'ordine scelto dall'utente nell'app (vedi "Ordine delle carte").
- Toccando una tessera, il widget mostra subito il suo codice a barre (o QR), a schermo pieno o quasi, pronto da far leggere alla cassa.
- Ha un pulsante "+" che apre tre possibilità: aggiunta con fotocamera, da una foto della carta oppure manuale. Ciascuna apre una schermata dell'app.
- La cancellazione si fa dalla schermata del codice aperta dal widget (due tocchi), con una conferma prima di eliminare: sul widget non c'è il cestino, per lasciare spazio alle tessere.
- Funziona in tema chiaro e scuro.
- Il widget si aggiorna subito dopo ogni modifica, senza bisogno di riavviare il telefono.

## Schermata del codice

- I codici lineari sono mostrati vicino alla misura standard (un modulo al più 0,43 mm), non ingranditi a tutta larghezza, con bianco attorno: un codice troppo grande si legge male da vicino.
- EAN-13, EAN-8 e UPC-A hanno la forma consueta: barre di inizio, centro e fine più lunghe e cifre sotto le barre.
- Sotto il codice c'è il numero in grande, tranne per gli EAN-13, dove è già scritto sotto le barre. Se il codice non si può mostrare, il numero c'è sempre.
- In alto c'è la tessera della carta, grande, con il logo o con colore e nome; sotto, un riquadro bianco con codice e numero, in uno stile simile alle carte di Klarna. Se lo spazio non basta la tessera non si mostra: il codice ha la precedenza.
- Dalla schermata si apre "Modifica carta", dove si cambiano nome, logo e colore senza eliminare la carta. Il codice e la posizione non cambiano.
- Dalla schermata si può cambiare il formato di una carta salvata, tra quelli validi per il suo codice, senza eliminarla.

## Ordine delle carte

- L'ordine lo decide l'utente, non l'app: nell'elenco dell'app trascina una carta (dalla maniglia) nella posizione voluta. Il widget segue lo stesso ordine.
- Chi usa un lettore dello schermo ha le azioni "Sposta su", "Sposta giù" e "Sposta in cima".
- Le carte nuove, aggiunte o importate, vanno in fondo.
- All'aggiornamento dell'app le carte già salvate tengono l'ordine che avevano prima (alfabetico).

## Colore delle tessere

- Ogni tessera ha un colore. Il testo sopra è scuro o bianco, quello che si legge meglio (contrasto di almeno 4,5:1).
- Colore automatico: se il nome corrisponde a una delle catene più diffuse in Italia, il colore del marchio; altrimenti un colore di una tavolozza, sempre lo stesso per lo stesso nome.
- Il catalogo delle catene è incluso nell'app (nomi, colori e, dove possibile, il logo): nessuna richiesta in rete.
- L'utente può scegliere il colore dalla tavolozza o prenderlo da una foto del fronte della carta, quando aggiunge la carta e anche dopo, da "Modifica carta". Può sempre tornare al colore automatico.
- Il colore dalla foto è il colore principale della carta: si ignorano i bordi della foto e, se la carta è colorata, prevale il colore vivo su scritte, bianco e nero.

## Loghi delle catene

- Per le catene del catalogo di cui si trova il logo su Wikimedia Commons, su Wikipedia o sul sito dell'azienda, il logo è incluso nell'app. Si preferiscono i loghi di pubblico dominio o CC0; su scelta del proprietario dell'app sono inclusi anche loghi con licenza CC BY-SA (con l'attribuzione in `docs/LOGHI.md`), loghi caricati su Wikipedia come marchi non liberi, loghi presi dai siti delle aziende (solo da pagine pubbliche, senza aggirare blocchi) e loghi forniti da lui come immagini, ricalcati in vettoriale. Per le altre resta la tessera colorata con il nome.
- Una carta con colore automatico e logo disponibile ha la tessera bianca, in tema chiaro e scuro, con il logo al centro e il nome della carta sotto, in piccolo (serve a distinguere due carte della stessa catena).
- L'utente può scegliere il logo di ogni carta: "Automatico" (dal nome della carta), "Nessun logo" o quello di una catena del catalogo. Un logo scelto si vede sempre, qualunque siano nome e colore.
- Con il logo automatico, se l'utente sceglie un colore la tessera torna colorata con il nome; tornando al colore automatico il logo ricompare. Il colore preso dalla foto con cui si aggiunge una carta è solo una proposta: non nasconde il logo di una catena riconosciuta.
- Rinominando una carta il logo non si perde: se il nome nuovo non corrisponde a nessuna catena, resta quello mostrato prima.
- Il logo compare nel widget, nella miniatura dell'elenco e nell'anteprima della scelta del colore. Per chi usa un lettore dello schermo la tessera si legge con il nome della carta, come prima.
- I loghi sono marchi dei rispettivi titolari: si usano solo per riconoscere la propria carta. Fonte, licenza e attribuzione di ogni logo sono elencate in `docs/LOGHI.md`; un logo va tolto se il titolare lo chiede.

## App: configurazione iniziale

- Al primo avvio, l'app permette di importare un elenco di carte da un file XML o JSON.
- Ogni voce contiene almeno nome e codice.
- Il formato esatto dell'export di Klarna non è ancora noto: il parser deve essere tollerante, segnalare le voci che non riesce a leggere e importare comunque il resto.
- L'importazione non crea duplicati se una carta con lo stesso codice esiste già.
- Nella stessa schermata è possibile vedere e gestire l'elenco completo delle carte, come alternativa al widget.

## Esportazione e ripristino

- Dall'elenco l'utente può salvare tutte le carte in un file JSON, nel posto che sceglie lui con il selettore di sistema. Il file contiene nome, codice, formato, colore, logo e ordine.
- Prima di salvare, l'app avvisa che il file contiene i numeri delle carte e non è protetto da password.
- Il ripristino è l'importazione dello stesso file: su un telefono senza carte le ridà identiche e nello stesso ordine. Le carte già presenti non vengono modificate.
- Se la scrittura non riesce, l'app lo dice.

## Aggiunta manuale

- L'utente inserisce nome e codice.
- L'app genera il codice a barre (EAN-13, UPC-A o EAN-8 se lunghezza e cifra di controllo corrispondono, altrimenti Code 128) oppure il QR code.
- Se il codice non è valido per il formato scelto, l'app lo segnala e non salva la carta.
- Nello stesso modulo si sceglie il colore della tessera (vedi "Colore delle tessere").

## Aggiunta da una foto della carta

- L'utente sceglie una foto dal selettore di sistema (nessun permesso richiesto).
- Dalla foto l'app legge il codice a barre o il numero stampato, con le stesse regole della fotocamera, e prende il colore della carta.
- Si apre il modulo di aggiunta già compilato con codice e colore; l'utente aggiunge il nome e conferma. Se il codice non si legge, il modulo si apre con il solo colore e un messaggio lo spiega.
- La foto resta in memoria: non viene copiata né salvata.

## Aggiunta con fotocamera

- Si apre una schermata con la fotocamera.
- L'app legge il codice a barre sul retro della carta.
- Se possibile, legge anche il testo stampato vicino al codice (il numero della carta) e lo propone come codice.
- L'utente conferma o corregge nome e codice prima del salvataggio.
- Si salvano solo i dati, non l'immagine della carta.
- Nel modulo che segue si può fotografare il fronte della carta per prenderne il colore.
- Al termine, il widget si aggiorna.

## Cancellazione

- Si può cancellare una carta dall'elenco dell'app e dalla schermata del codice, che si apre anche dal widget.
- Prima della cancellazione viene chiesta una conferma.

## Dati

- Salvataggio locale, sul dispositivo. Nessun account e nessun server.
- Persistenza con Room, oppure con un file JSON se Room risulta eccessivo per la prima versione.
- L'app non invia dati. Le carte escono dal dispositivo solo se l'utente le esporta in un file e sceglie dove metterlo.
- Ogni cambio dello schema del database porta una migrazione che conserva le carte: il backup è disattivato, quindi un database perso vuol dire carte perse.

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

- Test unitari per: generazione del codice, validazione del codice, parsing di XML e JSON, esportazione e ripristino, regole di deduplicazione.
- Test unitari anche per: catalogo dei marchi, colore dalla foto, contrasto del testo, ordine delle carte, scelta tra logo e colore della tessera.
- Test strumentali sull'emulatore per: aggiunta manuale, cancellazione con conferma, aggiornamento del widget, visualizzazione del codice, ordine nel widget e nell'elenco, migrazione del database, colore di una carta salvata.
- Il piano deve indicare quali test girano su ogni issue.

## Criteri di accettazione

- Dal widget si apre il codice di una carta con due tocchi al massimo, senza entrare nell'app.
- Una carta aggiunta a mano o con la fotocamera compare nel widget subito.
- Un codice non valido non viene salvato.
- L'importazione da XML o JSON non si blocca su voci malformate.
- Le carte cancellate non tornano dopo un riavvio.
- Una carta spostata nell'app compare nella stessa posizione nel widget.
- Una carta di una catena con logo, con colore automatico, mostra il logo nel widget.
- Dopo l'aggiornamento dell'app nessuna carta è persa e l'ordine è quello di prima.