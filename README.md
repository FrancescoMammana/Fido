# Fido

App Android per le carte fedeltà. Il widget sulla schermata home mostra tutte le carte: un tocco e il codice è a schermo intero, pronto per la cassa.

## Cosa fa

- **Widget:** griglia scorrevole di tessere colorate, due per riga, nell'ordine scelto da te. Un tocco su una tessera mostra il codice; "+" aggiunge una carta. Per eliminare una carta: tocco sulla tessera, poi "Elimina" e conferma. Tema chiaro e scuro.
- **Ordine delle carte:** nell'app trascini la maniglia ≡ di una carta per spostarla; il widget segue lo stesso ordine. Le carte nuove vanno in fondo.
- **Colore delle tessere:** automatico per 70 catene e servizi diffusi in Italia (colori inclusi nell'app, nessuna richiesta in rete), altrimenti da una tavolozza. Puoi sceglierlo tu o prenderlo da una foto della carta, anche dopo, dal pulsante "Modifica" della schermata del codice.
- **Loghi:** per tutte le 70 catene la tessera con colore automatico mostra il logo, su fondo bianco. I loghi vengono da Wikimedia Commons, da Wikipedia, dai siti delle aziende e da immagini raccolte a mano; fonte, licenza e attribuzione di ognuno sono in [docs/LOGHI.md](docs/LOGHI.md). Molti sono marchi senza licenza libera. Dal pulsante "Modifica" puoi scegliere un altro logo, toglierlo o rinominare la carta.
- **Aggiunta con la fotocamera:** legge il codice a barre, il QR o il numero stampato, poi chiede conferma. Nessuna immagine viene salvata.
- **Aggiunta da una foto della carta:** scegli una foto dalla galleria; l'app legge il codice e prende il colore della carta. La foto non viene copiata né salvata.
- **Aggiunta a mano:** controlla il codice e ne mostra l'anteprima.
- **Importazione da file XML o JSON:** non crea doppioni, salta le voci illeggibili e spiega il motivo di ognuna. Se il codice non torna con il formato indicato nel file, usa il formato automatico.
- **Esportazione:** dal menu ⋮ salvi tutte le carte in un file, con ordine, colori e loghi. Per ripristinarle, anche su un altro telefono, importa quel file. Il file non è protetto da password: conservalo in un posto sicuro.

Formati: EAN-13, EAN-8, UPC-A, Code 128, Code 39, ITF, Codabar e QR.

## Privacy

Le carte restano sul telefono. Le foto servono solo a leggere codice e colore, in memoria. L'app non ha il permesso di accedere a Internet e il backup è disattivato: **disinstallandola, le carte si perdono**, a meno che tu non le abbia esportate in un file.

## Installazione

Servono Android 8.0 o successivo, il JDK 17 o successivo e l'SDK Android 37. Con il telefono collegato e il debug USB attivo:

```powershell
.\gradlew.bat installDebug
```

Poi tieni premuto sulla schermata home, scegli "Widget", cerca "Fido" e trascina "Carte Fido".

## APK automatico

A ogni modifica su `main` (esclusi i file `.md`) GitHub esegue i test unitari e pubblica l'APK firmato tra le [Release](https://github.com/FrancescoMammana/Fido/releases).

Per ricevere gli aggiornamenti sul telefono con [Obtainium](https://github.com/ImranR98/Obtainium): "Aggiungi app", incolla `https://github.com/FrancescoMammana/Fido` e conferma.

La chiave di firma si crea una volta sola, con `strumenti/crea-firma.ps1`, e resta fuori dal repository. Va conservata: senza, l'app installata non si può più aggiornare. Gli APK firmati e quelli di `installDebug` hanno firme diverse: per passare dagli uni agli altri bisogna disinstallare l'app, perdendo le carte.

## File da importare

I nomi dei campi sono flessibili. Un esempio:

```json
{
  "carte": [
    { "nome": "Supermercato", "codice": "4006381333931" },
    { "nome": "Palestra", "codice": "https://example.com/tessera/42", "formato": "QR" }
  ]
}
```

## Test

```powershell
.\gradlew.bat testDebugUnitTest
```

Con un emulatore acceso o un telefono collegato (al termine Gradle disinstalla l'app, carte comprese: meglio un emulatore):

```powershell
.\gradlew.bat connectedDebugAndroidTest
```
