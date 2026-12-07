# Integração experimental do Android com a API

O fluxo familiar da versão 0.5 está no [guia de entrada na família e despesas da Casa](FAMILIA_E_DESPESAS_DA_CASA.md).

O [plano do piloto externo residencial](PLANO_PILOTO_EXTERNO_RESIDENCIAL.md) reúne a consulta à operadora, a implantação com Docker e os critérios de teste pelo 4G.

Verificação em 11/11/2026. O backend de referência é `BackendApi.slnx`, ASP.NET Core .NET 10. Comparei as rotas utilizadas em `BackendApi/Api/Routes.cs` com o contrato `docs/openapi-v1.json` do backend e com o OpenAPI 3.1.1 retornado por `GET /openapi/v1.json` na instância de teste. O backend de origem foi usado sem alterações.

## Execução local

No PowerShell 7, com Docker, .NET 10 e Python disponíveis, execute no projeto Android:

```powershell
pwsh -File ./tools/Iniciar-ApiHomologacao.ps1 -BackendRoot 'C:/Users/diosn/source/repos/BackendApi'
```

O script compila uma cópia temporária da API, migra um PostgreSQL 17 descartável ligado à interface de loopback e cria dois logins fictícios com uma conta de R$ 100,00 cada. O terminal informa onde consultar `perfis-ficticios.json` e o certificado público `localhost.der`. Mantenha o script em execução durante o teste. Ao encerrar com Ctrl+C, o script para a API e o banco e remove o arquivo de credenciais fictícias e o certificado com chave privada.

Em outro terminal, configure o certificado público indicado pelo script, compile a variante de teste e selecione o dispositivo ADB:

```powershell
$env:WALLET_HOMOLOGACAO_CA = '<caminho informado para localhost.der>'
$adb = "$env:LOCALAPPDATA/Android/Sdk/platform-tools/adb.exe"
$serial = '<serial exibido por adb devices>'
.\gradlew.bat :app:assembleRemotoDebug
& $adb -s $serial reverse tcp:17443 tcp:17443
& $adb -s $serial install -r app/build/outputs/apk/remoto/debug/app-remoto-debug.apk
```

Abra **Luminous Wallet Homologação**, crie um perfil pessoal fictício com senha local e acesse **Perfil → Homologação da API**. Em um perfil antigo, também é possível entrar com o PIN já cadastrado. Teste a conexão, entre com um dos logins fictícios e consulte a conta. Registre um lançamento e use **Reenviar último lançamento** para repetir o comando. Para encerrar o túnel, execute `adb -s <serial> reverse --remove tcp:17443`.

A URL padrão é `https://localhost:17443/`. Para uma origem de homologação HTTPS com cadeia pública, use `-PwalletHomologacaoUrl=https://<host>/` na compilação e remova a variável `WALLET_HOMOLOGACAO_CA`. O certificado configurado por essa variável só é aceito para `localhost`. O cliente valida o nome do host e recusa redirecionamentos. A variante `remotoDebug` tem pacote `br.com.luminous.wallet.homologacao` e concentra a tela, a permissão de Internet e o cliente. Os builds Release não incluem esses componentes. [Configuração de segurança de rede do Android](https://developer.android.com/privacy-and-security/security-config)

## Contrato usado pelo aplicativo

| Método e caminho | Uso |
|---|---|
| `GET /api/v1/auth/csrf` | Teste de conectividade e obtenção de `requestToken` com o cookie `__Host-luminous-csrf`. Uma escrita autenticada obtém o token com o cookie da sessão atual. |
| `POST /api/v1/auth/sessoes` | Login com `email`, `senha` e `nomeDispositivo`. A resposta traz a identidade, a sessão e a expiração. A credencial é o cookie HTTPS `__Host-luminous-session`. |
| `POST /api/v1/me/sessoes/{id}/revogar` | Revogação da sessão ao sair. O Android remove o cookie local mesmo quando a rede impede confirmar a revogação. |
| `GET /api/v1/me/contas?offset=…&limit=100` | Consulta paginada das contas pessoais autorizadas. Exibe o `saldoCentavos` da resposta e usa a `revision` da conta ao registrar. |
| `POST /api/v1/me/lancamentos` | Registro efetivado de despesa ou receita pessoal. Envia centavos como string, datas civis, `expectedRevision`, `X-CSRF-Token` e `Idempotency-Key` UUID. |

O script de preparação também usa `POST /api/v1/auth/cadastros` e `POST /api/v1/me/contas` para criar as amostras fictícias. A conferência de teste usa `GET /api/v1/me/lancamentos` para contar os registros do servidor.

O cliente tem timeouts de conexão de 5 s e leitura de 8 s por requisição. A tela apresenta falhas de conexão, TLS, sessão, autorização, limite de tentativas e respostas do servidor, com o identificador de correlação quando fornecido. O cookie e a expiração ficam cifrados com AES-GCM e chave do Android Keystore, em armazenamento privado fora do backup. A senha é usada na requisição de login e não é persistida. [Android Keystore e `KeyGenParameterSpec`](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec)

Antes do envio, o aplicativo grava o UUID e o corpo exato do comando em armazenamento cifrado, por identidade, perfil local e origem. O botão de reenvio repete o mesmo conteúdo e aceita o recibo correspondente. Após um resultado incerto, a tela permite resolver o comando pendente antes de criar outro. O servidor calcula os saldos. Os repositórios Room e os dados locais não participam das chamadas da integração.

## Arquivos modificados neste incremento

| Arquivo ou diretório | Alteração |
|---|---|
| `app/build.gradle.kts` | URL e certificado público configuráveis na variante de homologação e pacote separado para o sabor `remoto`. |
| `app/src/main/java/br/com/luminous/wallet/ui/fragment/MaisFragment.kt`, `app/src/main/res/layout/fragment_mais.xml` | Acesso à homologação após o desbloqueio do perfil, disponível quando o APK contém a atividade experimental. |
| `app/src/remotoDebug/AndroidManifest.xml`, `app/src/remotoDebug/res/` | Atividade interna, configuração de rede e interface. |
| `app/src/remotoDebug/java/br/com/luminous/wallet/homologacao/ApiHttp.kt` | Transporte HTTPS e apresentação de erros do contrato. |
| `app/src/remotoDebug/java/br/com/luminous/wallet/homologacao/CofreHomologacao.kt` | Armazenamento cifrado e gravação atômica. |
| `app/src/remotoDebug/java/br/com/luminous/wallet/homologacao/RepositoriosApi.kt` | Sessões, contas e lançamentos remotos. |
| `app/src/remotoDebug/java/br/com/luminous/wallet/homologacao/HomologacaoActivity.kt` | Interface da conexão, login, contas, registro e reenvio. |
| `app/src/androidTestRemotoDebug/` | Cenários instrumentados com o túnel ativo e removido. |
| `tools/Iniciar-ApiHomologacao.ps1` | Laboratório isolado com PostgreSQL, HTTPS e dados fictícios. |
| `docs/INTEGRACAO_ANDROID_API.md` | Relatório e instruções de reprodução. |

## Testes e pendências

- A solução .NET 10 compilou com 0 erros e 0 avisos. A suíte de integração existente passou em PostgreSQL 17 descartável, incluindo contrato, autenticação, antifalsificação, autorização e idempotência.
- No emulador Android 15 via `adb reverse`, os dois logins viram suas respectivas contas e a senha incorreta exibiu **Credenciais inválidas**. A despesa de R$ 12,34 deixou o saldo da Conta Azul em R$ 87,66. O reenvio retornou o mesmo registro e o saldo permaneceu R$ 87,66. Uma consulta independente à API confirmou um lançamento na Conta Azul e zero na Conta Verde, que permaneceu em R$ 100,00.
- O segundo teste instrumentado removeu o túnel e confirmou a mensagem de indisponibilidade na tela.
- O modo local passou em 60 testes unitários e em 41 testes instrumentados no celular via USB, com o APK local atualizado e o pacote de testes já instalado. As tentativas de rodar a suíte local no emulador registraram falhas do Espresso ao interagir com diálogos e itens de lista.
- Os APKs `localRelease` e `remotoRelease` foram compilados. A permissão de Internet e a atividade de homologação aparecem apenas no manifesto de `remotoDebug`.
- Na rodada P0, o APK de homologação foi instalado e aberto no celular físico via USB. O Android recusou o APK de instrumentação com `INSTALL_FAILED_USER_RESTRICTED` e bloqueou os toques enviados pelo ADB. A validação ponta a ponta no aparelho fica pendente da autorização do pacote de testes. No emulador, passaram os testes de contas por identidade, lançamento com reenvio, atalho de entrada na família e indisponibilidade sem o túnel.
- A suíte da API confirmou isolamento entre famílias, autorização por recurso, revogação de acesso e consistência após falha no commit. A execução usou uma cópia temporária do teste com o nome do PostgreSQL descartável.
- No emulador, uma despesa fictícia de R$ 3,25 ficou pendente após a interrupção da conexão TLS. O comando continuou disponível após encerrar e reabrir o aplicativo sem rede. O reenvio após reconectar baixou o saldo da Conta Verde de R$ 90,90 para R$ 87,65. Repetir o comando manteve o saldo em R$ 87,65. A consulta independente confirmou um único lançamento de R$ 3,25.
- Para a sincronização offline completa, falta publicar o contrato de consulta incremental por livro e definir a resolução de conflitos por revisão. O Android pode então manter uma fila persistente por identidade e família, com confirmação pelo recibo do servidor.
- A instância de homologação e o banco descartável foram encerrados ao concluir o teste. SHA-256 do APK testado `50894F207EF455E43FE45F2280BFC0C6C11F295BB0CE89F4ADE52B0209D4541C`. Um novo laboratório gera outro certificado e requer recompilar o APK para `localhost`.
