param(
    [string]$BackendRoot = 'C:/Users/diosn/source/repos/BackendApi',
    [string]$WebRoot = 'C:/Users/diosn/OneDrive/Documentos/Luminous Dashboard',
    [switch]$ComTunel
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$BackendRoot = (Resolve-Path -LiteralPath $BackendRoot).Path.Replace('\', '/')
$WebRoot = (Resolve-Path -LiteralPath $WebRoot).Path.Replace('\', '/')
$DeployRoot = $PSScriptRoot.Replace('\', '/')
$local = Join-Path $PSScriptRoot 'local'
$null = New-Item -ItemType Directory -Force -Path $local
$token = Join-Path $local 'tunel.token'
if ($ComTunel -and (!(Test-Path -LiteralPath $token) -or
    [string]::IsNullOrWhiteSpace([IO.File]::ReadAllText($token)))) {
    throw "Salve o token do conector Cloudflare em $token e execute novamente com -ComTunel."
}

function Gravar([string]$Nome, [string]$Valor) {
    [IO.File]::WriteAllText((Join-Path $local $Nome), $Valor)
}

if (!(Test-Path -LiteralPath (Join-Path $local 'banco.senha'))) {
    Gravar 'banco.senha' ([guid]::NewGuid().ToString('N'))
}
$senhaBanco = [IO.File]::ReadAllText((Join-Path $local 'banco.senha'))
Gravar 'banco.conexao' "Host=banco;Database=luminous_piloto;Username=luminous;Password=$senhaBanco"

if (!(Test-Path -LiteralPath (Join-Path $local 'origem.pfx'))) {
    $senhaTls = [guid]::NewGuid().ToString('N')
    $rsa = [Security.Cryptography.RSA]::Create(2048)
    try {
        $pedido = [Security.Cryptography.X509Certificates.CertificateRequest]::new('CN=api', $rsa,
            [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.RSASignaturePadding]::Pkcs1)
        $nomes = [Security.Cryptography.X509Certificates.SubjectAlternativeNameBuilder]::new()
        $nomes.AddDnsName('api')
        $nomes.AddDnsName('painel')
        $pedido.CertificateExtensions.Add($nomes.Build())
        $pedido.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509BasicConstraintsExtension]::new($false, $false, 0, $true))
        $pedido.CertificateExtensions.Add([Security.Cryptography.X509Certificates.X509SubjectKeyIdentifierExtension]::new($pedido.PublicKey, $false))
        $cert = $pedido.CreateSelfSigned([DateTimeOffset]::UtcNow.AddMinutes(-5), [DateTimeOffset]::UtcNow.AddYears(2))
        try {
            Gravar 'origem.senha' $senhaTls
            Gravar 'origem.pem' $cert.ExportCertificatePem()
            [IO.File]::WriteAllBytes((Join-Path $local 'origem.pfx'),
                $cert.Export([Security.Cryptography.X509Certificates.X509ContentType]::Pfx, $senhaTls))
        } finally { $cert.Dispose() }
    } finally { $rsa.Dispose() }
}

[IO.File]::WriteAllLines((Join-Path $PSScriptRoot '.env'), @(
    "LUMINOUS_BACKEND_ROOT='$BackendRoot'"
    "LUMINOUS_WEB_ROOT='$WebRoot'"
    "LUMINOUS_DEPLOY_ROOT='$DeployRoot'"
    'LUMINOUS_API_HOST=api-luminous.diosnei-sotelo.com'
))

Push-Location $PSScriptRoot
try {
    $compose = @('-f', 'compose.yaml')
    if ($ComTunel) { $compose += @('-f', 'compose.tunel.yaml') }
    docker compose @compose up --build -d --wait --wait-timeout 120
} finally { Pop-Location }
