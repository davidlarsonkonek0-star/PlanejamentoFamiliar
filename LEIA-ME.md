# Planejamento Familiar

Aplicativo para organizar o dinheiro da pessoa e da família: contas, lançamentos, compromissos da casa, metas e orçamentos.

## Pastas

| Pasta | O que é |
| --- | --- |
| `Banco` | Scripts do banco de dados (PostgreSQL). |
| `ApiDotNet` | API em .NET: regras de negócio. É a única parte que fala com o banco. |
| `ApiNode` | API em Node:Confere o login (JWT) e repassa para a API .NET. |
| `Docker` | Sobe o banco e as duas APIs juntos. |
| `Android` | App Android (Kotlin) Luminous Wallet. Fala com a ApiNode usando JWT. |
| `Wpf` | App de Windows (WPF, .NET 10, MVVM) Luminous Wallet. Fala com a ApiNode usando JWT. |
| `Web` | Dashboard web (HTML, CSS e Bootstrap) Luminous Wallet. Fala com a ApiNode usando JWT. |

## Como funciona

App ou navegador  →  ApiNode (porta 8080)  →  ApiDotNet  →  Banco (PostgreSQL)

## Como rodar

Precisa do Docker Desktop aberto. Na pasta Docker`:

O primeiro comando cria o arquivo `.env` com senhas aleatórias. Ele fica só no seu PC e não vai para o Git.

Para testar, abra http://localhost:8080/api/saude no navegador.

Para desligar: `docker compose down`.

## App Android

O app Android (`Android/`) foi o primeiro projeto do Luminous. Ele já estava quase pronto e serviu de base para as outras partes (API e app desktop). Agora ele usa a mesma API: login com JWT, contas, lançamentos, perfil e família.

Para testar no emulador, com o Docker ligado, rode na pasta `Android`:

```powershell
.\gradlew.bat :app:installRemotoDebug "-PwalletHomologacaoUrl=http://10.0.2.2:8080/"
```

`10.0.2.2` é o endereço do seu PC visto de dentro do emulador. Mais detalhes em `Android/LEIA-ME.md`.

## App desktop (WPF)

O app de Windows (`Wpf/`) junta o app desktop Luminous com as telas e o modelo de domínio do David, no padrão MVVM. Com o Docker ligado, rode na pasta `Wpf`:

```powershell
dotnet run --project Wpf.csproj
```

O menu separa a base comum, a Casa (Trabalho A) e o Planejamento (Trabalho B). Em `Wpf/LEIA-ME.md` há a tabela de cada requisito com a tela e os arquivos.

## Dashboard web

Com o Docker ligado, abra http://localhost:8080/painel/ no navegador. As telas ficam na pasta `Web/` (HTML, CSS e Bootstrap) e usam a mesma API dos apps. Mais detalhes em `Web/LEIA-ME.md`.
