# Luminous Wallet (Android)

App Android em Kotlin. Foi o primeiro projeto do Luminous: já estava quase pronto e serviu de base para a API e para os outros apps. Hoje ele conversa com a mesma API do repositório (`ApiNode` → `ApiDotNet` → PostgreSQL).

## Versões do app (flavors)

| Flavor | O que faz |
| --- | --- |
| `local` | Funciona só no aparelho, sem internet (banco Room). |
| `remoto` | Liga o app à API Luminous (login, contas, lançamentos, perfil, família). |

## Rodar no emulador com a API

1. Suba a API: na pasta `Docker`, `docker compose up -d`. Teste em http://localhost:8080/api/saude.
2. Abra um emulador no Android Studio.
3. Na pasta `Android`:

```powershell
.\gradlew.bat :app:installRemotoDebug "-PwalletHomologacaoUrl=http://10.0.2.2:8080/"
```

## Coisas para saber

- **10.0.2.2** é o "localhost do PC" visto de dentro do emulador. Num celular de verdade use o IP do PC na rede.
- **JWT:** quando o endereço é `http://10.0.2.2...`, o app manda o token no cabeçalho `Authorization: Bearer ...` (veja `ApiHttp.kt`).
- **Android 17:** o app precisa da permissão "acesso à rede local" para falar com o PC. Ele pede isso ao abrir.
- O HTTP sem criptografia só é liberado para `10.0.2.2` e `localhost`.

## Testes

- Unidade: `.\gradlew.bat :app:testLocalDebugUnitTest`
- Contra a API (emulador ligado + Docker): `.\gradlew.bat :app:connectedRemotoDebugAndroidTest "-PwalletHomologacaoUrl=http://10.0.2.2:8080/"`
  - `FluxosApiLuminousAndroidTest` percorre login, perfil, contas, lançamento, família, pagamento, convite e logout.
