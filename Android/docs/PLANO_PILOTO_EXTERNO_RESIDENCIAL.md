# Plano do piloto externo do Luminous Wallet

**Situação** — Aguardando consulta à operadora, conferência do roteador e aprovação.  
**Objetivo** — Testar por 30 dias o Android e o painel web pelo 4G ou por outro Wi-Fi, com o servidor no PC de casa, poucos participantes e dados fictícios.

Em 13/11/2026 foi feita uma rodada curta com dois Cloudflare Quick Tunnels, um para a API e outro para o painel. A API e o painel de teste escutaram no loopback, com um PostgreSQL descartável separado do piloto LAN e cadastro público bloqueado. Foram confirmados o login HTTPS no painel e na API, a mesma identidade nas duas sessões, o isolamento da conta fictícia e a conexão do APK no emulador sem ADB reverse. Os endereços são temporários e dependem dos processos locais. Para a rodada de 30 dias, continua prevista uma origem estável. [Cloudflare Quick Tunnels](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)

O APK do piloto doméstico aponta para `https://192.168.1.6:17443/`. O painel atual escuta em `127.0.0.1:8083`. O piloto externo terá endereço HTTPS, banco e credenciais de teste próprios. A carteira pessoal continua usando o Room no aparelho.

O grupo Docker `luminous-piloto` foi preparado e validado localmente com início e parada manuais, duas contas fictícias e login pelo proxy. Os endereços preparados são `api-luminous.diosnei-sotelo.com` e `painel-luminous.diosnei-sotelo.com`. A ativação externa aguarda o DNS e o token do túnel gerenciado. [Guia do Docker Desktop e do túnel fixo](../deploy/piloto-docker/README.md)

## 1. Conferir a operadora e o roteador

Esta etapa é de consulta. A publicação externa começa na etapa 5, depois da aprovação.

**Mensagem para a operadora**

> Minha conexão residencial recebe um IPv4 público diretamente no roteador ou está atrás de CGNAT? Se estiver em CGNAT, há opção de IPv4 público dinâmico e qual é o custo mensal? A conexão permite receber tráfego de entrada na porta TCP 443 e fazer redirecionamento de porta para um servidor HTTPS residencial de teste?

**No roteador**

1. Abra **Status da Internet** ou **WAN** e anote localmente o IPv4 WAN.
2. No PC conectado à mesma rede, com VPN desativada para a comparação, consulte o IPv4 de saída usando o portal da operadora ou um serviço de consulta de IP. Compare os dois IPv4. Um WAN em `100.64.0.0/10`, em uma faixa privada ou diferente do IPv4 de saída indica outra camada de NAT ou outra rota. Confirme com a operadora se é CGNAT ou se há outro roteador na instalação. [IETF — endereço compartilhado para CGNAT](https://datatracker.ietf.org/doc/html/rfc6598)
3. Confira se existe **Redirecionamento de portas** e **Reserva DHCP** e se a administração remota do roteador usa a porta 443. Anote os resultados. A reserva é a forma de manter fixo o endereço local do PC que receberá o tráfego.
4. Para a decisão, basta registrar se os endereços coincidem e se o IPv4 WAN é público. Guarde o endereço completo e as credenciais do roteador para uso local.

| Resultado a preencher | Resposta |
|---|---|
| A operadora confirmou IPv4 público ou CGNAT? | |
| O IPv4 WAN coincide com o IPv4 de saída? | |
| O IPv4 público é dinâmico ou fixo? | |
| A operadora permite entrada TCP 443 e hospedagem residencial de teste? | |
| O roteador tem reserva DHCP, redirecionamento e a 443 disponível? | |
| Qual é o custo adicional para o mês, se houver? | |
| Caminho escolhido e aprovação | |

## 2. Escolher a forma de acesso

| Resultado da consulta | Caminho proposto |
|---|---|
| IPv4 público, porta 443 disponível e entrada autorizada pela operadora | **Encaminhamento direto.** Publicar os dois nomes por HTTPS na mesma porta. Usar DNS dinâmico se o IPv4 público variar. |
| CGNAT, bloqueio de entrada ou preço do IPv4 público acima do aceitável | **Cloudflare Tunnel.** O conector inicia a conexão a partir do PC. Os testadores usam o app e o navegador pelos nomes publicados. Conferir domínio, conta e custo aplicável antes de aprovar esta opção. [Cloudflare Tunnel](https://developers.cloudflare.com/tunnel/) |
| Qualquer publicação externa rejeitada | **Piloto local.** Continuar os testes no Wi-Fi de casa. |

Em ambos os caminhos externos, o PC, o Docker e a internet residencial precisam permanecer disponíveis. Compare o eventual adicional da operadora e o domínio com o orçamento de hospedagem antes de escolher.

## 3. Preparar os containers após a aprovação

1. Criar uma implantação separada do piloto LAN. Reaproveitar o `BackendApi/Dockerfile` e a estrutura de migração, segredos e volumes do `deploy/compose.yaml` da API. O Compose atual publica a porta da API e espera uma conexão PostgreSQL configurada. A implantação residencial terá um banco interno próprio e um único ponto de entrada.
2. Colocar **proxy**, **painel**, **API** e **PostgreSQL** em containers separados no mesmo projeto Compose. No caminho pelo túnel, acrescentar o conector e deixá-lo alcançar o proxy pela rede interna. No encaminhamento direto, só o proxy publica a porta 443 no PC. API, painel e PostgreSQL se comunicam pelas redes privadas do Compose, com o banco acessível à API e à migração. [Docker — redes no Compose](https://docs.docker.com/compose/how-tos/networking/)
3. Criar o banco de homologação, rodar as migrações e preparar as contas fictícias. Guardar o banco e as chaves de proteção da API em volumes persistentes. Usar segredos separados do código e preparar um backup com teste de restauração. Provisionar as contas pela rede interna e restringir o cadastro pela entrada pública durante o piloto.
4. Configurar `api.seudominio` para o Android e `web.seudominio` para o painel. O painel Java exige HTTPS para escutar fora de `localhost` e verifica a origem das operações de escrita. Preservar o `Host` público no proxy e configurar a ligação HTTPS do painel para a API. Caso o proxy termine o HTTPS da API e encaminhe por HTTP interno, usar `Wallet:TrustedProxies` com o endereço do proxy autorizado e conferir o esquema e o IP considerados pela API. [Microsoft Learn — ASP.NET Core atrás de proxy](https://learn.microsoft.com/en-us/aspnet/core/host-and-deploy/proxy-load-balancer?view=aspnetcore-10.0)
5. Subir tudo primeiro em rede de teste. Conferir a prontidão da API, migrações, login e permissões, e verificar que as portas internas ficam sem publicação no host. Confirmar que logs e respostas do ambiente externo preservam as credenciais e que os endpoints de diagnóstico usados pela equipe ficam restritos.

## 4. Preparar o APK de homologação

1. Compilar `remotoDebug` com `-PwalletHomologacaoUrl=https://api.seudominio/` e sem a variável `WALLET_HOMOLOGACAO_CA` do piloto LAN. Usar certificado de confiança pública para o nome externo e manter a validação HTTPS do Android. [Integração Android e API](INTEGRACAO_ANDROID_API.md)
2. Registrar a revisão do código e o SHA-256 do APK. Usar as contas de homologação da nova origem e confirmar que o perfil pessoal existente continua abrindo. O APK da rede de casa fica disponível para retorno.

## 5. Publicar pelo caminho aprovado

- **Encaminhamento direto.** Reservar no roteador o IPv4 local do PC. Configurar o DNS dos dois nomes e, se o endereço público for dinâmico, a atualização automática. Obter e renovar o certificado por validação DNS-01 ou TLS-ALPN-01, conforme o provedor e o proxy. Encaminhar somente TCP 443 para o proxy e permitir a entrada correspondente no firewall do PC. [Let's Encrypt — tipos de validação](https://letsencrypt.org/docs/challenge-types/)
- **Cloudflare Tunnel.** Criar um túnel nomeado e encaminhar os dois nomes para o proxy pela rede interna. Manter a validação de certificado nos trechos HTTPS e a autenticação do Luminous. Conferir que a configuração escolhida deixa o cliente Android chamar a API sem uma tela de login intermediária do navegador. [Cloudflare Tunnel — roteamento](https://developers.cloudflare.com/tunnel/concepts/routing/)

## 6. Testar e encerrar

- [ ] Desligar o Wi-Fi no celular e abrir painel e API pelo 4G com HTTPS válido. Repetir em outro Wi-Fi se disponível.
- [ ] Usar uma conta administradora e uma integrante. Enviar um pedido por busca e outro por QR em duas famílias fictícias. Aprovar um, recusar o outro e conferir a atualização automática e o acesso somente à família aprovada. [Guia de família](FAMILIA_E_DESPESAS_DA_CASA.md)
- [ ] Registrar um lançamento fictício, interromper a rede durante o envio e reenviar. Conferir o saldo no servidor e um único lançamento.
- [ ] Abrir a carteira pessoal sem internet e confirmar que seus registros locais continuam disponíveis.
- [ ] Reiniciar os containers, verificar persistência e restaurar um backup em uma instância descartável. Conferir os logs e registrar as pendências antes de convidar os demais testadores.
- [ ] No fim do mês, exportar o backup que será conservado e remover a publicação externa escolhida. No modo direto, retirar a regra da porta 443 e a exceção correspondente do firewall. No modo túnel, retirar os nomes publicados e desligar o conector. Conferir pelo 4G que o acesso externo terminou e que o piloto local segue disponível.
