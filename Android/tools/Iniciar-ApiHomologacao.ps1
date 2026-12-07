param(
    [Parameter(Mandatory)] [string]$BackendRoot,
    [ValidateRange(1024, 65535)] [int]$Porta = 17443,
    [string]$Python = 'python'
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$repo = (Resolve-Path -LiteralPath $BackendRoot).Path
$nome = 'luminous-android-' + [Guid]::NewGuid().ToString('N')
$pasta = (New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) $nome)).FullName
$senhaBanco = [Guid]::NewGuid().ToString('N')
$senhaCert = [Guid]::NewGuid().ToString('N')
$processo = $null
$bancoIniciado = $false
$chaves = @('ASPNETCORE_ENVIRONMENT', 'ASPNETCORE_URLS', 'ConnectionStrings__Wallet',
    'Kestrel__Certificates__Default__Path', 'Kestrel__Certificates__Default__Password', 'Wallet__KeyDirectory')
$originais = @{}
foreach ($chave in $chaves) { $originais[$chave] = [Environment]::GetEnvironmentVariable($chave) }

try {
    Copy-Item -LiteralPath "$repo/BackendApi.slnx", "$repo/global.json" -Destination $pasta
    $projeto = (New-Item -ItemType Directory -Path (Join-Path $pasta 'BackendApi')).FullName
    Get-ChildItem -LiteralPath "$repo/BackendApi" -Exclude bin,obj,*.user | Copy-Item -Destination $projeto -Recurse
    Push-Location $pasta
    try { dotnet build BackendApi.slnx --verbosity quiet } finally { Pop-Location }

    $null = docker run --rm --detach --name $nome -p '127.0.0.1::5432' -e 'POSTGRES_DB=luminous_homologacao' `
        -e 'POSTGRES_USER=luminous' -e "POSTGRES_PASSWORD=$senhaBanco" postgres:17-alpine
    $bancoIniciado = $true
    $portaBanco = [int]((docker port $nome 5432/tcp) -split ':')[-1]
    $pronto = ''
    for ($i = 0; $i -lt 40; $i++) {
        $pronto = docker exec $nome sh -c 'pg_isready -h 127.0.0.1 -U luminous -d luminous_homologacao || true'
        if ($pronto -match 'accepting connections') { break }
        Start-Sleep -Milliseconds 500
    }
    if ($pronto -notmatch 'accepting connections') { throw 'O PostgreSQL descartável não iniciou.' }

    $rsa = [Security.Cryptography.RSA]::Create(2048)
    try {
        $req = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=localhost', $rsa,
            [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.RSASignaturePadding]::Pkcs1)
        $san = [Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
        $san.AddDnsName('localhost')
        $req.CertificateExtensions.Add($san.Build())
        $req.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509BasicConstraintsExtension]::new($true, $false, 0, $true))
        $req.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509SubjectKeyIdentifierExtension]::new($req.PublicKey, $false))
        $cert = $req.CreateSelfSigned([DateTimeOffset]::UtcNow.AddMinutes(-1), [DateTimeOffset]::UtcNow.AddDays(7))
        try {
            $pfx = Join-Path $pasta 'localhost.pfx'
            $publico = Join-Path $pasta 'localhost.der'
            [IO.File]::WriteAllBytes($pfx, $cert.Export([Security.Cryptography.X509Certificates.X509ContentType]::Pfx, $senhaCert))
            [IO.File]::WriteAllBytes($publico, $cert.RawData)
            [IO.File]::WriteAllText((Join-Path $pasta 'localhost.pem'), $cert.ExportCertificatePem())
        } finally { $cert.Dispose() }
    } finally { $rsa.Dispose() }

    $env:ASPNETCORE_ENVIRONMENT = 'Development'
    $env:ASPNETCORE_URLS = "https://127.0.0.1:$Porta"
    $env:ConnectionStrings__Wallet = "Host=127.0.0.1;Port=$portaBanco;Database=luminous_homologacao;Username=luminous;Password=$senhaBanco"
    $env:Kestrel__Certificates__Default__Path = $pfx
    $env:Kestrel__Certificates__Default__Password = $senhaCert
    $env:Wallet__KeyDirectory = Join-Path $pasta 'keys'
    $dll = Join-Path $projeto 'bin/Debug/net10.0/BackendApi.dll'
    dotnet $dll --migrate-only
    $log = Join-Path $pasta 'api.log'
    $processo = Start-Process -FilePath (Get-Command dotnet).Source -ArgumentList ('"' + $dll + '"') `
        -WorkingDirectory $projeto -WindowStyle Hidden -PassThru -RedirectStandardOutput $log `
        -RedirectStandardError (Join-Path $pasta 'api.err')
    for ($i = 0; $i -lt 40; $i++) {
        if ($processo.HasExited) { throw "A API encerrou durante a inicialização. Consulte $log." }
        if ((Get-Content -Raw -LiteralPath $log) -match 'Now listening on') { break }
        Start-Sleep -Milliseconds 500
    }

    @'
import http.cookiejar, json, pathlib, ssl, sys, urllib.request, uuid

root, port = pathlib.Path(sys.argv[1]), sys.argv[2]
url = f'https://localhost:{port}'
tls = ssl.create_default_context(cafile=str(root / 'localhost.pem'))
profiles = []
for label in ('Azul', 'Verde'):
    jar = http.cookiejar.CookieJar()
    client = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar), urllib.request.HTTPSHandler(context=tls))
    token = None

    def call(path, body=None, key=None):
        headers = {'Accept': 'application/json'}
        if token:
            headers['X-CSRF-Token'] = token
        if key:
            headers['Idempotency-Key'] = key
        if body is not None:
            headers['Content-Type'] = 'application/json'
        request = urllib.request.Request(url + '/api/v1' + path, None if body is None else json.dumps(body).encode(), headers)
        with client.open(request, timeout=10) as response:
            return None if response.status == 204 else json.load(response)

    creds = {'email': f'{label.lower()}@luminous.example.test', 'senha': uuid.uuid4().hex}
    token = call('/auth/csrf')['requestToken']
    call('/auth/cadastros', creds)
    session = call('/auth/sessoes', dict(creds, nomeDispositivo='Preparacao ficticia'))
    token = call('/auth/csrf')['requestToken']
    account = call('/me/contas', {'nome': f'Conta {label}', 'tipo': 'CORRENTE', 'saldoInicialCentavos': '10000'}, str(uuid.uuid4()))['recurso']
    call(f"/me/sessoes/{session['sessaoId']}/revogar", {})
    profiles.append(dict(creds, conta=account['id'], nome=account['nome']))

(root / 'perfis-ficticios.json').write_text(json.dumps(profiles, indent=2), encoding='utf-8')
'@ | & $Python - $pasta $Porta

    Write-Host "API HTTPS em https://localhost:$Porta/"
    Write-Host "Certificado público DER: $publico"
    Write-Host "Contas fictícias: $(Join-Path $pasta 'perfis-ficticios.json')"
    Write-Host 'Pressione Ctrl+C ao terminar a homologação.'
    while (!$processo.HasExited) { Start-Sleep -Seconds 1 }
} finally {
    if ($processo -and !$processo.HasExited) { Stop-Process -Id $processo.Id; $processo.WaitForExit() }
    if ($bancoIniciado) { docker stop $nome | Out-Null }
    foreach ($chave in $chaves) { [Environment]::SetEnvironmentVariable($chave, $originais[$chave]) }
    foreach ($artefato in @('localhost.pfx','perfis-ficticios.json')) {
        $caminho = Join-Path $pasta $artefato
        if (Test-Path -LiteralPath $caminho) { Remove-Item -LiteralPath $caminho }
    }
}
