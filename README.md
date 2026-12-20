# Fido

App Android per le carte fedeltà. Il widget sulla schermata home mostra tutte le carte: un tocco e il codice è a schermo intero, pronto per la cassa.

## Cosa fa

- **Widget:** elenco scorrevole delle carte, codice con un tocco, cancellazione con conferma, pulsante "Aggiungi".
- **Aggiunta con la fotocamera:** legge il codice a barre, il QR o il numero stampato, poi chiede conferma. Nessuna immagine viene salvata.
- **Aggiunta a mano:** controlla il codice e ne mostra l'anteprima.
- **Importazione da file XML o JSON:** non crea doppioni, salta le voci illeggibili e spiega il motivo di ognuna. Se il codice non torna con il formato indicato nel file, usa il formato automatico.

Formati: EAN-13, EAN-8, UPC-A, Code 128, Code 39, ITF, Codabar e QR.

## Privacy

Le carte restano sul telefono. L'app non ha il permesso di accedere a Internet e il backup è disattivato: **disinstallandola, le carte si perdono**.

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

Le scelte tecniche sono in [docs/PIANO.md](docs/PIANO.md).
