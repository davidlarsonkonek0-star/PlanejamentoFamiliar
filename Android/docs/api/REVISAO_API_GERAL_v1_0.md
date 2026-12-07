# Revisão histórica do contrato inicial do Luminous Wallet

A revisão de 05/11/2026 analisou os contratos, as regras e as amostras da proposta inicial para a API e o web do Luminous Wallet. Os quatro achados abaixo registram lacunas da versão 1.0. Para os fluxos do piloto atual, consulte o [guia de integração Android e API](../INTEGRACAO_ANDROID_API.md) e o contrato publicado pelo BackendApi.

As [evidências selecionadas da revisão](EVIDENCIAS_REVISAO_API_v1_0.json) registram as verificações e sondagens pertinentes ao Luminous Wallet.

## O que está bem definido

O contrato distingue a identidade remota do proprietário local, os comandos das projeções e o backup da sincronização. As áreas pessoais têm identidades próprias, mesmo quando duas instalações usam o mesmo identificador local padrão.

Centavos em strings decimais preservam o transporte pelo JavaScript; cálculo no domínio continua em inteiro exato. Transferência e pagamento de fatura possuem comandos próprios, sem duplicar receita/despesa. Idempotência é durável, verificada antes de rejeitar uma repetição por versão antiga. Dados, auditoria, recibo e changelog pertencem à mesma transação.

A preocupação com ordem de commit do changelog e fotografia consistente é pertinente: sequências PostgreSQL não são revertidas com a transação, e consultas independentes em READ COMMITTED podem observar estados diferentes. A solução proposta de contador por área sob lock e snapshot consistente precisa ser comprovada em integração. [PostgreSQL — isolamento](https://www.postgresql.org/docs/current/transaction-iso.html), [locks](https://www.postgresql.org/docs/current/explicit-locking.html).

Android com navegador externo/PKCE e web com BFF, cookie protegido e CSRF são boas bases. O PIN local não é credencial remota. As referências RFC 8252 e RFC 10017 citadas existem e correspondem a esses canais. [OAuth para apps nativos](https://www.rfc-editor.org/rfc/rfc8252.html), [OAuth para aplicações no navegador](https://www.rfc-editor.org/rfc/rfc10017.html).

OpenAPI 3.1.1 é uma versão válida para fixar compatibilidade; não há necessidade de trocá-la só por existir versão posterior. .NET 10 aparece como LTS ativo, com suporte até 14/11/2028 na política oficial consultada. Confirmar patch e bibliotecas no início da implementação. [OpenAPI 3.1.1](https://spec.openapis.org/oas/v3.1.1.html), [suporte .NET](https://dotnet.microsoft.com/en-us/platform/support/policy/dotnet-core).

## Correções antes de fechar o contrato

P1 significa prioridade alta **antes da funcionalidade indicada**, não impedimento para criar a solução, componentes ou telas com dados fictícios. As falhas de representação foram reproduzidas contra o schema; as lacunas de protocolo são inferências fundamentadas na ausência dos campos/rotas necessários. Não são relatos de falhas de um backend existente.

| ID | Prioridade | Ponto | Resolver antes de |
|---|---|---|---|
| A01 | P1 | Meta arquivada não existe no DTO de saída | Metas e migração Wallet |
| A02 | P1 | Identidade dos recursos gerados offline incompleta | Fila dependente de parcelas, faturas e recorrências |
| A03 | P1 | Geração de previstos sem início/âncora temporal | Recorrências e reprodução offline |
| A05 | P1 | Transferência de escrita não permite descobrir a solicitação pendente | Alternância Android/web |

### A01 — Preservar `Meta.arquivada` na leitura e na réplica

Evidência: `contratos/openapi.json#/components/schemas/EditarMeta` exige `arquivada`. O schema `Meta` não declara esse campo e usa `additionalProperties: false`. `PaginaMeta`, `Mudanca` e o pacote de migração usam o DTO `Meta`. O modelo Android já contém `Meta.arquivada`.

Reprodução: um DTO Meta normal é aceito. O mesmo DTO com `"arquivada": true` é recusado como propriedade adicional. Portanto, não existe representação tipada da diferença entre meta ativa e arquivada. O exportador seria obrigado a omitir um estado que a origem mantém; o web não consegue recuperar esse estado pela leitura.

Correção: acrescentar `arquivada: boolean` ao DTO de saída e aos fixtures; preservar o valor na migração e no pull. Documentar se a listagem inclui arquivadas e disponibilizar filtro quando necessário. Não substituir o valor histórico por `false` durante a carga.

Aceite: arquivar uma meta, consultar, exportar, aplicar a réplica em outra base e verificar `arquivada=true` em todas as etapas; desarquivar preserva ID, aportes e histórico.

### A02 — Definir UUIDs de parcelas, ocorrências e faturas geradas

Evidência: `CriarParcelamento` recebe somente o UUID do plano, sem IDs das parcelas ou faturas novas. `GerarPrevistos` também não identifica os lançamentos resultantes. `RegistrarLancamento` não permite informar o UUID de uma nova fatura. O protocolo precisa definir IDs estáveis para esses recursos. `ReciboOperacao` contém um único `entidadeId`, sem mapa de filhos.

Na origem, `Lancamento` e `Fatura` têm UUID aleatório por padrão; o parcelamento cria esses objetos localmente. Exemplo: offline o plano P cria a parcela L; um segundo comando efetiva L. Se o servidor gerar outro UUID para a primeira parcela de P, o segundo comando não encontrará L. O mesmo ocorre quando se compra no cartão e se paga a fatura recém-criada ainda offline. Retornar IDs novos depois não resolve dependências já enviadas com corpo imutável.

Correção: escolher e especificar uma estratégia única. Opções viáveis são UUIDs de filhos enviados pelo cliente com validação de unicidade/referências, ou derivação determinística com namespace e chave natural documentados e vetores idênticos em Kotlin/C#. Uma estratégia de mapeamento também precisa explicar quando é aplicada sem modificar pedidos de confirmação desconhecida. Preservar UUIDs existentes da migração. A unicidade `(cartão, mês)` deve continuar protegida.

Aceite: criar plano e efetivar uma parcela; criar recorrência e efetivar uma ocorrência; comprar no cartão e pagar a fatura nova — tudo offline, seguido de lote único, repetição após timeout e pull. IDs e referências devem coincidir e nenhum efeito pode duplicar.

### A03 — Tornar o intervalo de geração de previstos reproduzível

Evidência: `GerarPrevistos` contém `ateData`, mas não `dataBase`/início ou instante de referência. Seu texto apenas limita a geração a 12 meses à frente. O Android atual recebe `dataBase`, usa esse valor como início e calcula o limite a partir dele.

Exemplo: o app gera em 05/11 e envia em 20/11. Começar em “hoje no servidor” omite ocorrências de 05 a 19/11; começar sempre em `Recorrencia.dataInicio` pode criar ocorrências anteriores ao intervalo original. A documentação não escolhe uma dessas semânticas nem permite comunicar o intervalo exato escolhido offline. Idempotência não resolve a primeira execução divergente.

Correção: definir início e fim explícitos ou âncora temporal equivalente, fuso da área, inclusão dos extremos, comportamento para datas passadas e validação do horizonte. A regra de proteção de tamanho não deve impedir o replay autorizado de uma operação registrada offline dias antes. Associar a regra à política/versão do cliente quando necessário.

Aceite: registrar o mesmo comando em 05/11, executá-lo pela primeira vez em 20/11 e conferir o mesmo conjunto de datas; repetir para dia 31, fevereiro e recorrência anual de 29/02. Executar em processo com fuso diferente do da área.

### A05 — Completar a descoberta e retomada da transferência de escrita

Evidência: existem POST para solicitar e POST `/{id}/confirmacao`, além de GET `controle-escrita`. Não há GET da solicitação pendente nem listagem. `ControleEscrita` informa apenas responsável atual, geração, situação e última confirmação. `TransferenciaEscrita` também não expõe origem/destino como campos próprios.

Cenário: a sessão web solicita assumir a gestão. O Android responsável consulta o controle e vê `TRANSFERENCIA_PENDENTE`, mas não consegue descobrir pela API o ID que precisa confirmar nem o destino que deve apresentar ao usuário. O protocolo não define outro canal de entrega. A retomada após reinício da origem fica igualmente incompleta.

Correção: incluir a solicitação pendente no controle ou fornecer consulta autenticada que retorne ID, origem, destino, situação e geração esperada. Definir quem pode solicitar, confirmar e cancelar, e o que ocorre quando o solicitante abandona a sessão. Não introduzir tomada automática por timeout, pois contrariaria a política offline proposta.

Aceite: web solicita; Android é encerrado e reaberto; descobre e apresenta o destino correto; envia fila, aplica pull e confirma; web retoma e observa conclusão. Pedido concorrente e cancelamento têm resultado definido. A origem antiga perde escrita imediatamente após a troca atômica.

## Ajustes de prioridade menor e obrigações da implementação

| Tema | Constatação e encaminhamento |
|---|---|
| Busca no Wallet | `listarLancamentos` não declara busca textual, tipo ou cartão, enquanto o piloto tem busca/filtros e o web prevê essa jornada. Definir o conjunto de filtros antes de construir a lista definitiva. Filtrar apenas a página carregada produz resultado incompleto. |
| Poupança sem receita | A nova regra retorna `null`; o Android atual retorna `0.0`. A proposta é razoável, mas deve entrar como diferença intencional no teste de paridade e no adaptador/UI, exibindo “não definida”. Não exigir igualdade cega com o legado. |
| Percentuais | Fixar representação decimal, escala e arredondamento de `taxaPoupancaPercentual` na implementação e nas amostras. |
| Transporte e domínio | O schema aceita `"9223372036854775808"`, embora ultrapasse Int64, e lançamento com conta/cartão ambos nulos. Os documentos já delegam limite exato e invariantes ao domínio. Isso não é falha estrutural OpenAPI, mas exige validação checked e testes de recusa no handler. |
| Vínculo de sessão | A documentação corretamente proíbe confiar apenas em `dispositivoId`. Ao escolher OIDC, especificar como a sessão autenticada se vincula à instalação ou sessão BFF, sua revogação e renovação. Um cadastro com UUID fornecido não prova que o chamador é o responsável financeiro. |
| Contrato de réplica | `LUMINOUS_REPLICA_1` está descrito em prosa, sem schema formal do manifesto equivalente ao de migração. Acrescentar schema, fixture completa e teste de rebase com fila preservada antes de P4. |
| Respostas de escrita | Várias respostas retornam apenas entidade/versão, sem a revisão financeira da área. Definir como REST/BFF obtém a revisão necessária ao próximo comando, por metadado consistente ou leitura explícita. Não confundir versão da entidade com revisão financeira. |

## Caminho recomendado para começar API e web

A sequência proposta para o piloto começa por contas, despesas, receitas e áreas pessoais independentes. Cartões e sincronização entram após a verificação dos fluxos básicos.

| Incremento | Entrega concreta | Critério para avançar |
|---|---|---|
| 0 — Contrato revisado | Adendo/versão corrigida com A01, A02, A03 e A05, filtros mínimos, fixtures e decisões de sessão/escrita | Tipos gerados e testes de contrato representam os estados necessários; nenhuma pendência alta na função a iniciar |
| 1 — Fundação | Solução API modular .NET 10/PostgreSQL, migrações, OIDC de homologação, área, dispositivo/sessão, BFF e login web | Dois usuários fictícios não consultam nem alteram os dados um do outro; primeira concessão funciona sem concessão anterior |
| 2 — Primeiro fluxo Wallet | Conta → receita → despesa → lista/detalhe → resumo mensal no web | Conta começa com `100000`, recebe `200000`, gasta `45050`: saldo `254950`; repetir a despesa após timeout não altera novamente o saldo |
| 3 — Confiabilidade e cartão | Transferência, previsto/efetivação, edição, lixeira, fatura e pagamento; transações e auditoria | Rollback com falha injetada, idempotência concorrente, referências cruzadas, datas e totais testados em PostgreSQL real |
| 4 — Android conectado | Migração, outbox Room, recibos, lotes, pull, fotografia, gerações e alternância de escrita | A02, A03 e A05 resolvidos; atraso offline, reinício, resposta perdida e rebase comprovados com massas fictícias |
| 5 — Piloto remoto | Áreas separadas, recuperação ensaiada, retenção definida e operação monitorada | Aceites de segurança/recuperação cumpridos e origem dos dados reais conferida |

O trabalho de componentes, layout, navegação e formulários web pode avançar com fixtures. A fundação pode começar após registrar as escolhas técnicas. Não tratar os schemas 1.0 como contrato congelado nem conectar bases reais do Wallet antes dos aceites de integração.

OIDC, hospedagem/região, política de escrita exclusiva e retenção continuam pendências declaradas de P0. É possível preparar código e testes locais antes de contratar serviços; escolher provedor não é necessário para concluir esta revisão. A política de escritor único merece decisão explícita porque alternar Android/web exige uma transferência e o celular atual não pode estar perdido/offline na transferência normal.
