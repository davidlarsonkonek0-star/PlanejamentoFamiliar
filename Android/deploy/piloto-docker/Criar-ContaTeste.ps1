param(
    [Parameter(Mandatory)]
    [ValidatePattern('^[a-zA-Z0-9._+-]+@[a-zA-Z0-9.-]+\.example\.test$')]
    [string]$Email
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$senha = [guid]::NewGuid().ToString('N')
$arquivo = Join-Path $PSScriptRoot 'local/contas.txt'
$comum = @('--silent', '--show-error', '--fail', '--cacert', '/etc/luminous/origem.pem', '--max-time', '15')
Push-Location $PSScriptRoot
try {
    $entrada = @{ email = $Email; senha = $senha } | ConvertTo-Json -Compress
    $script = 'set -eu
        csrf=$(curl "$@" -c /tmp/cookies https://api:8443/api/v1/auth/csrf)
        token=$(printf "%s" "$csrf" | sed -n ''s/.*"requestToken":"\([^"]*\)".*/\1/p'')
        test -n "$token"
        curl "$@" -b /tmp/cookies -H "Content-Type: application/json" -H "X-CSRF-Token: $token" --data-binary @- https://api:8443/api/v1/auth/cadastros >/dev/null'
    $entrada | docker compose -f compose.yaml run --rm --no-deps -T --entrypoint /bin/sh cadastro -c $script -- @comum
    Add-Content -LiteralPath $arquivo -Value @("E-mail: $Email", "Senha: $senha", '')
    "Conta fictícia registrada. Credenciais salvas em $arquivo"
} finally { Pop-Location }
