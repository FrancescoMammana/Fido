#!/usr/bin/env bash
# Esegue Gradle con gli argomenti ricevuti e riprova, al più tre volte in tutto,
# solo se l'errore è di rete o dell'archivio delle librerie (download non riuscito,
# 429, 5xx, tempo scaduto). Ogni altro errore esce subito con il codice di Gradle.
#
# Uso: bash strumenti/gradle-con-tentativi.sh <argomenti di Gradle>
#
# Variabili per le prove (non servono nel workflow):
#   FIDO_GRADLE           comando da eseguire al posto di ./gradlew (percorso assoluto)
#   FIDO_ATTESA_SECONDI   attesa dopo il primo tentativo, poi raddoppia (predefinito 20)
set -u
set -o pipefail

TENTATIVI=3
ATTESA_BASE="${FIDO_ATTESA_SECONDI:-20}"
GRADLE="${FIDO_GRADLE:-./gradlew}"

if [ "$#" -eq 0 ]; then
    echo "Uso: $0 <argomenti di Gradle>" >&2
    exit 2
fi
case "$ATTESA_BASE" in
    ''|*[!0-9]*)
        echo "FIDO_ATTESA_SECONDI deve essere un numero intero di secondi." >&2
        exit 2
        ;;
esac

# Si lavora dalla radice del progetto, così ./gradlew funziona da qualsiasi cartella.
cd "$(dirname "$0")/.." || exit 2

LOG="$(mktemp)" || exit 2
trap 'rm -f "$LOG"' EXIT

# Vero se il log mostra un errore di rete o dell'archivio e nessun errore di codice o di test.
# Un errore di compilazione o un test fallito non si ritenta mai, anche se contiene per caso
# "429" o "timeout".
e_errore_di_rete() {
    if grep -Eiq '^e: |error:|There were failing tests|tests completed|Compilation error|Lint found' "$LOG"; then
        return 1
    fi
    grep -Eq 'status code (429|5[0-9][0-9])|(Read|Connect) timed out|Connection timed out|SocketTimeoutException|ConnectException|UnknownHostException|Connection reset|Remote host terminated the handshake|Premature end of Content-Length' "$LOG"
}

tentativo=1
while :; do
    echo "Gradle, tentativo $tentativo di $TENTATIVI: $*"
    # Con tee il codice di uscita di Gradle è quello del primo comando della pipeline.
    bash "$GRADLE" "$@" 2>&1 | tee "$LOG"
    codice=${PIPESTATUS[0]}

    if [ "$codice" -eq 0 ]; then
        exit 0
    fi
    if [ "$tentativo" -ge "$TENTATIVI" ] || ! e_errore_di_rete; then
        echo "Gradle non è riuscito (codice $codice) al tentativo $tentativo." >&2
        exit "$codice"
    fi

    attesa=$(( ATTESA_BASE * (1 << (tentativo - 1)) ))
    echo "Errore di rete o dell'archivio: nuovo tentativo tra $attesa secondi." >&2
    sleep "$attesa"
    tentativo=$(( tentativo + 1 ))
done
