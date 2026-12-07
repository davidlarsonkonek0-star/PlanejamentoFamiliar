# Planejamento Familiar

Aplicativo para organizar o dinheiro da pessoa e da família: contas, lançamentos, compromissos da casa, metas e orçamentos.

## Pastas

| Pasta | O que é |
| --- | --- |
| `Banco` | Scripts do banco de dados (PostgreSQL). |
| `ApiDotNet` | API em .NET: regras de negócio. É a única parte que fala com o banco. |
| `ApiNode` | API em Node: porta de entrada. Confere o login (JWT) e repassa para a API .NET. |
| `Docker` | Sobe o banco e as duas APIs juntos. |

## Como as partes conversam

```
App  →  ApiNode (porta 8080)  →  ApiDotNet  →  Banco (PostgreSQL)
```

## Como rodar

Precisa do **Docker Desktop** aberto. Na pasta `Docker`:

```powershell
.\configurar-docker.ps1
docker compose up -d --build
```

O primeiro comando cria o arquivo `.env` com senhas aleatórias. Ele fica só no seu PC e não vai para o Git.

Para testar, abra http://localhost:8080/api/saude no navegador.

Para desligar: `docker compose down`.
