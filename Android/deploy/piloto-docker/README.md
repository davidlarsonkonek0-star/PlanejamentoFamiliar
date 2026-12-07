# Luminous Wallet no Docker Desktop

O projeto `luminous-piloto` agrupa PostgreSQL, API, painel web, proxy e o conector do túnel. O banco e as chaves da API usam volumes próprios. Os serviços usam partida manual e nenhuma porta é publicada no Windows ou no roteador.

## Endereços preparados

| Endereço externo | Serviço cadastrado no Cloudflare Tunnel |
| --- | --- |
| `https://api-luminous.diosnei-sotelo.com` | HTTP → `proxy:8080` |
| `https://painel-luminous.diosnei-sotelo.com` | HTTP → `proxy:8081` |

O conector e o proxy se comunicam pela rede Docker de entrada. O proxy valida o certificado HTTPS dos serviços internos. O APK foi preparado para a URL fixa da API.

## Preparar o domínio e o conector uma vez

1. O domínio usa os servidores DNS da Vercel. Para usar a configuração completa de DNS da Cloudflare, adicione o domínio à sua conta e compare os registros importados com os da Vercel. Preserve os registros do domínio principal, `www`, e-mail e demais verificações em uso antes de alterar os nameservers no registrador. Confira que o site principal continua respondendo após a troca. [Configuração completa de DNS](https://developers.cloudflare.com/dns/zone-setups/full-setup/setup/)
2. Quando a zona estiver ativa, abra **Networking → Tunnels** na conta Cloudflare, crie um túnel gerenciado chamado `luminous-piloto` e adicione as duas rotas da tabela como aplicações publicadas. Mantenha o cabeçalho Host original nas duas rotas. [Criar túnel](https://developers.cloudflare.com/tunnel/get-started/) · [Rotas publicadas](https://developers.cloudflare.com/tunnel/concepts/routing/)
3. Salve somente o token do conector em `deploy/piloto-docker/local/tunel.token`. A pasta `local` fica fora do Git. [Token do túnel](https://developers.cloudflare.com/tunnel/reference/tunnel-tokens/)
4. Execute uma vez na raiz do projeto.

   ```powershell
   pwsh -File .\deploy\piloto-docker\Preparar-Piloto.ps1 -ComTunel
   ```

5. Compare o estado do conector no Docker Desktop com o estado **Healthy** na Cloudflare. Com o Wi-Fi do celular desligado, abra o painel e faça login no app pelo endereço fixo. Use contas fictícias. O cadastro público é bloqueado pelo proxy.

## Operação diária

No **Docker Desktop → Containers**, localize **luminous-piloto** e use **Start** ou **Stop** na linha do grupo. A opção Stop preserva os volumes. Enquanto o projeto estiver parado, a carteira local do Android continua disponível. [Controles do Docker Desktop](https://docs.docker.com/desktop/use-desktop/container/)

Para atualizar a API ou o painel depois de mudar os fontes, execute novamente `Preparar-Piloto.ps1 -ComTunel`.

## Cadastro interno de contas fictícias

Com o grupo iniciado, execute uma vez por e-mail de teste. A senha aleatória é armazenada em `local/contas.txt`.

```powershell
pwsh -File .\deploy\piloto-docker\Criar-ContaTeste.ps1 -Email 'azul@luminous.example.test'
```
