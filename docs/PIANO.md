# Piano di sviluppo

## Scelte tecniche

| Tema | Scelta | Motivo |
|---|---|---|
| Widget | Jetpack Glance, griglia a due colonne (`LazyVerticalGrid`) | Griglia scorrevole e aggiornamento da un `Flow` con poco codice, senza `RemoteViewsService`. Le tessere sono un drawable bianco colorato con un filtro: angoli arrotondati anche prima di Android 12. |
| Codice dal widget | Activity dedicata a schermo pieno (`CodeActivity`) | Un widget non può occupare tutto lo schermo né alzare la luminosità. Si apre con un tocco, fuori dal task dell'app. |
| Persistenza | Room | Indice univoco sul codice (niente duplicati anche in caso di scritture concorrenti) e `Flow` osservabile. |
| Generazione codici | ZXing `core` | ML Kit legge soltanto. ZXing è puro JVM, quindi testabile senza emulatore. |
| Lettura codici e testo | ML Kit con modelli inclusi nell'APK | Legge codice e numero stampato, tutto in locale. |
| Colore delle tessere | Catalogo dei marchi incluso nell'app, colore principale calcolato in Kotlin puro dai pixel della foto | Nessuna richiesta in rete; la scelta del colore si prova senza emulatore. |
| Ordine delle carte | Colonna `position` (database versione 2, migrazione dalla 1 che conserva l'ordine alfabetico di prima) | Il widget e l'elenco leggono lo stesso ordine. |
| Privacy | Permesso `INTERNET` e componenti di telemetria rimossi dal manifest, backup disattivato | L'app non può inviare dati. L'unica uscita è il file che l'utente esporta dove vuole lui (issue 52). |
| Dipendenze | Contenitore manuale in `FidoApplication` | L'app è piccola, un framework di DI sarebbe eccessivo. |

`minSdk` resta 26, come da specifiche.

## Pacchetti (`it.fido.app`)

- `domain`: modelli, validazione, riconoscimento del formato. Kotlin puro, nessun import Android.
- `barcode`: da codice a matrice (ZXing) e da matrice a bitmap.
- `data`: Room e `CardRepository`, unico punto di scrittura delle carte.
- `importer`: parser XML e JSON. Kotlin puro.
- `ui`: schermate Compose, una cartella per funzione.
- `scan`: fotocamera e ML Kit.
- `widget`: widget Glance.

## Issue e test

Le issue si svolgono in ordine, una alla volta. Le scrive Opus, le sviluppa il subagent `sviluppatore`, Opus fa la review: il metodo è in [CLAUDE.md](../CLAUDE.md).

| # | Issue | Test unitari | Test strumentali |
|---|---|---|---|
| 1 | Dominio, validazione e generazione dei codici | validazione, formato automatico, generazione (con rilettura ZXing) | nessuno |
| 2 | Persistenza e deduplicazione | regole di deduplicazione | DAO, persistenza dopo riapertura |
| 3 | Parser di importazione XML e JSON | parsing, voci malformate, duplicati nel file | nessuno |
| 4 | Visualizzazione del codice e cancellazione con conferma | nessuno | codice mostrato e leggibile, conferma e annullamento |
| 5 | Elenco carte e importazione nell'app | esito dell'importazione | elenco, importazione, cancellazione |
| 6 | Aggiunta manuale | stato del modulo | carta valida, codice non valido, duplicato |
| 7 | Widget | nessuno | aggiornamento, apertura del codice, cancellazione, aggiunta |
| 8 | Aggiunta con fotocamera | scelta della proposta da codice e testo | riconoscimento da immagine, conferma e salvataggio |
| 9 | Widget a tessere, ordine, colori e aggiunta da foto | catalogo, colore dalla foto, contrasto, riordino, codice da una foto, colore nel modulo | migrazione 1→2, ordine nel widget, riordino nell'elenco, colore di una carta salvata, scelta «Da una foto» |
| 10 | Completamento della issue 9: test strumentali | nessuno nuovo | tutti, eseguiti sull'emulatore |
| 12 | Lint verde: API sperimentale della fotocamera dichiarata | nessuno nuovo | scansione con la fotocamera (invariata); `lintDebug` senza errori |
| 14 | Test strumentali su GitHub Actions con l'emulatore | nessuno nuovo | tutti, eseguiti dal job `test-strumentali` su API 26 e una recente |
| 16 | Test strumentali verdi su API 26 | nessuno nuovo | tutti verdi su API 36; su API 26 tutti tranne quelli del widget, che si eseguono da API 29 |
| 19 | Test della issue 9: maniglia di trascinamento e ordine nella griglia | nessuno nuovo | trascinamento nell'elenco, ordine nel widget (in ordine di lettura) |
| 21 | Test del codice stabili: cattura ripetuta | nessuno nuovo | rilettura di EAN-13, QR e Code 128 stabile su API 26 e 36 |
| 23 | Focus della finestra perso su API 36: finestre ANR delle app di sistema dell'emulatore | nessuno nuovo | elenco, importazione e codice stabili su API 36 (tre esecuzioni verdi) |
| 25 | Loghi delle catene nelle tessere | chiavi dei loghi e risorse, scelta tra logo e colore | logo nel widget (da API 29) e nella miniatura dell'elenco |
| 30 | Loghi di altre nove catene | 37 chiavi con risorsa, logo di MediaWorld e IP | nessuno nuovo |
| 33 | Loghi senza licenza permissiva | 44 chiavi con risorsa, logo di Conad e Pam | nessuno nuovo |
| 36 | Loghi dai siti delle aziende e nuove catene | 59 chiavi con risorsa, nuove catene riconosciute | nessuno nuovo |
| 40 | Loghi vettoriali per tutte le catene | 70 catene, tutte con logo e risorsa; cinque catene nuove riconosciute | ogni logo si carica e si disegna |
| 42 | Codice a barre più facile da leggere in cassa | dimensione massima, guardie e cifre EAN/UPC, riconoscimento EAN-8 e UPC-A, cambio di formato | rilettura di EAN-13, EAN-8 e UPC-A, cambio di formato |
| 44 | Logo a scelta e nome modificabile | scelta del logo, rinomina, ricerca nel catalogo, colore proposto dalla foto, aggiornamento della carta | migrazioni 2→3 e 1→3, modifica di nome e logo, logo scelto nel widget |
| 45 | Schermata del codice con la tessera del logo | dimensione e altezza delle barre, quando mostrare la tessera | tessera con logo e senza, rilettura dei codici |
| 48 | Numero non ripetuto sotto un EAN-13 | quando mostrare il numero, altezza del riquadro | EAN-13 senza numero ripetuto, altri formati con il numero |
| 50 | Pipeline di rilascio più sicura e robusta | script dei nuovi tentativi con un finto Gradle, `actionlint` | nessuno nuovo |
| 52 | Esportazione e ripristino delle carte | andata e ritorno del file, colore e logo importati, errori di scrittura | esporta, svuota e importa con Room; menu, avviso ed esito |
