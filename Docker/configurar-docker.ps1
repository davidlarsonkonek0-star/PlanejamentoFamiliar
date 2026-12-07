$ErrorActionPreference = 'Stop'
$arquivoEnv = Join-Path $PSScriptRoot '.env'

if (Test-Path -LiteralPath $arquivoEnv) {
    Write-Output 'O arquivo .env existe.'
    return
}

$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try {
    $senha = New-Object byte[] 24
    $jwt = New-Object byte[] 32
    $rng.GetBytes($senha)
    $rng.GetBytes($jwt)
    $senhaHex = [BitConverter]::ToString($senha).Replace('-', '').ToLowerInvariant()
    $jwtHex = [BitConverter]::ToString($jwt).Replace('-', '').ToLowerInvariant()
    @(
        "POSTGRES_PASSWORD=$senhaHex"
        "JWT_SECRET=$jwtHex"
        'LUMINOUS_BIND=127.0.0.1'
        'LUMINOUS_PORT=8080'
        'LUMINOUS_TAG=simples'
    ) | Set-Content -LiteralPath $arquivoEnv -Encoding ascii
} finally {
    $rng.Dispose()
}

Write-Output 'Arquivo .env criado.'
