# Fido: istruzioni per Claude

App Android in Kotlin per le carte fedeltà, con il widget sulla home come funzione principale.

## Documenti di riferimento

- Specifiche: [.claude/FIDELITY_APP.md](.claude/FIDELITY_APP.md). Valgono su tutto il resto; se una richiesta le cambia, vanno aggiornate nello stesso lavoro.
- Scelte tecniche e tabella delle issue con i test: [docs/PIANO.md](docs/PIANO.md).
- Testo delle issue: [docs/issues/](docs/issues/), un file `NN.md` per issue, con lo stesso numero della issue su GitHub.
- Subagent che sviluppa: [.claude/agents/Sviluppatore.md](.claude/agents/Sviluppatore.md) (nome `sviluppatore`).

## Metodo di sviluppo

Opus dirige, il subagent `sviluppatore` scrive il codice.

1. **Opus progetta.** Definisce la struttura (pacchetti, classi, schema del database, cosa è Kotlin puro e cosa no) e aggiorna specifiche e piano se cambiano.
2. **Opus scrive la issue**: `docs/issues/NN.md` e la issue su GitHub con lo stesso numero e lo stesso testo. Ogni issue ha le sezioni "Da fare", "Test" e "Fatto quando", come le precedenti.
3. **Il subagent sviluppa** una sola issue alla volta, seguendo la procedura del suo file: ramo `issue-<numero>-<slug>`, test, pull request con `Closes #<numero>`.
4. **Opus fa la review** del codice della pull request: correttezza, aderenza alle specifiche e alla issue, test, privacy. Le correzioni non le scrive Opus: tornano al subagent con indicazioni precise.
5. Solo con la review superata e i test verdi si passa alla issue successiva.

Opus non scrive il codice dell'app. Può scrivere documenti, issue e piccoli script di verifica fuori dal repository.

## Regole del progetto

- Tutto in italiano: interfaccia, commenti, documenti, messaggi di commit.
- I dati non lasciano il dispositivo: niente permesso `INTERNET` (è rimosso di proposito dal manifest), niente librerie che inviano dati, nessuna foto salvata.
- La logica che si può provare senza emulatore sta in Kotlin puro (pacchetti `domain`, `importer` e le parti pure di `scan`), con test unitari.
- Il database ha lo schema esportato in `app/schemas`: ogni cambio di versione porta una migrazione, un test della migrazione e il nuovo file di schema nel commit. Mai migrazioni distruttive: il backup è disattivato e perdere il database vuol dire perdere le carte.
- Mai committare file di firma (`*.jks`, `*.keystore`, `keystore.properties`) né segreti.
- Su `main` ogni modifica che non sia solo `.md` pubblica un APK e una release: si arriva a `main` solo da una pull request.

## Comandi

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

Su Linux e nelle sessioni cloud: `bash ./gradlew …`. I test strumentali richiedono un emulatore o un telefono; se non c'è, va detto e la verifica non è completa.

## Sessioni cloud

- Serve l'ambiente con `dl.google.com` raggiungibile (SDK Android e librerie Google). L'SDK va installato con `sdkmanager` e indicato in `local.properties` (`sdk.dir=…`), che è ignorato da Git.
- `gh` funziona solo con `gh api`: `gh issue view N` diventa `gh api repos/FrancescoMammana/Fido/issues/N`, `gh pr create` diventa `gh api repos/FrancescoMammana/Fido/pulls -f title=… -f head=… -f base=main -f body=…`.
- Nel cloud non c'è un emulatore (la macchina non ha KVM): i test strumentali si compilano (`assembleDebugAndroidTest`) e si eseguono nel job `test-strumentali` del workflow, su ogni pull request, con un emulatore Pixel 6 su API 26 e 36. L'esito e i test falliti si leggono dal job (`gh api repos/FrancescoMammana/Fido/actions/runs?branch=<ramo>`, poi `…/actions/jobs/<id>/logs`).
