# Crea la chiave di firma di Fido e la salva nei segreti di GitHub.
# Non stampa mai la password. Se la chiave esiste gia', la riusa senza cambiarla.
param(
    [string]$Cartella = (Join-Path ([Environment]::GetFolderPath('UserProfile')) 'Fido-firma'),
    [switch]$SenzaGitHub
)
$ErrorActionPreference = 'Stop'

$chiave = Join-Path $Cartella 'fido.jks'
$filePassword = Join-Path $Cartella 'password.txt'

if ((Test-Path $chiave) -ne (Test-Path $filePassword)) {
    throw "In $Cartella c'e' solo uno dei due file (fido.jks, password.txt). Recupera l'altro dalla tua copia."
}

if (Test-Path $chiave) {
    Write-Host "Chiave gia' presente in ${Cartella}: la riuso."
    $password = (Get-Content $filePassword -Raw).Trim()
} else {
    $keytool = @(
        $(if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\keytool.exe' }),
        (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr\bin\keytool.exe')
    ) | Where-Object { $_ -and (Test-Path $_) } | Select-Object -First 1
    if (-not $keytool) { throw 'keytool non trovato: installa Android Studio o imposta JAVA_HOME.' }

    New-Item -ItemType Directory -Force $Cartella | Out-Null
    $byte = New-Object byte[] 24
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($byte)
    $rng.Dispose()
    $password = [BitConverter]::ToString($byte).Replace('-', '').ToLower()

    $env:FIDO_PW = $password
    try {
        # keytool scrive messaggi normali su stderr: non sono errori.
        $ErrorActionPreference = 'Continue'
        & $keytool -genkeypair -keystore $chiave -storetype PKCS12 -alias fido `
            -keyalg RSA -keysize 4096 -validity 18250 `
            -dname 'CN=Francesco Mammana, O=Fido, C=IT' -storepass:env FIDO_PW 2>&1 | Out-Null
        $esito = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = 'Stop'
        Remove-Item Env:FIDO_PW
    }
    if ($esito -ne 0 -or -not (Test-Path $chiave)) { throw "keytool non ha creato la chiave (codice $esito)." }
    Set-Content -Path $filePassword -Value $password -Encoding Ascii
    Write-Host "Chiave creata in $Cartella"
}

if (-not $SenzaGitHub) {
    $repo = 'FrancescoMammana/Fido'
    $segreti = @{
        FIDO_KEYSTORE_BASE64   = [Convert]::ToBase64String([IO.File]::ReadAllBytes($chiave))
        FIDO_KEYSTORE_PASSWORD = $password
    }
    foreach ($nome in $segreti.Keys) {
        $segreti[$nome] | gh secret set $nome --repo $repo
        if ($LASTEXITCODE -ne 0) {
            throw "GitHub ha rifiutato il segreto $nome. Dai al token il permesso 'Secrets: Read and write' e riesegui: la chiave non cambia."
        }
    }
    Write-Host 'Segreti salvati su GitHub.'
}
Write-Host "IMPORTANTE: conserva una copia di $Cartella in un posto sicuro. Senza, non potrai piu' aggiornare l'app installata."
