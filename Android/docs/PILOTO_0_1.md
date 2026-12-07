# Piloto 0.1 do Luminous Wallet

O piloto foi preparado para duas pessoas, cada uma com suas próprias contas e registros no celular. O foco é registrar receitas e despesas do dia a dia e usar cartões ocasionalmente. Cada instalação é independente e funciona offline.

## Instalação e atualização

1. Instalem o mesmo APK `LuminousWallet-piloto-0.1.apk` nos dois celulares. A versão aparece em Mais → Seu piloto.
2. O aplicativo requer Android 7.0 ou superior.
3. Se já usam a versão anterior, exportem um backup `.lwb` de cada celular em Mais antes da atualização. Instalem por cima da versão existente; não é necessário desinstalar.
4. A versão técnica do piloto é `0.1-piloto`, com código 2. O identificador do aplicativo foi mantido para preservar os dados nas atualizações assinadas com a mesma chave.

Não existe conta compartilhada ou sincronização entre os aparelhos. Restaurar um arquivo `.lwb` substitui os dados do aparelho que recebe o arquivo; não junta as duas bases.

## Começar a usar

Em uma instalação nova, Início mostra Configurar minha conta. Informem o nome da carteira ou conta bancária e o saldo de hoje, inclusive um saldo negativo quando necessário. As categorias padrão já estão disponíveis.

Em Mais → Gerenciar contas, é possível criar outras contas, renomear, mudar o tipo, arquivar e reativar. Editar uma conta preserva o saldo inicial. Para conferir um saldo incorreto, usem Ajustar saldo, que gera uma movimentação auditada. A última conta ativa não pode ser arquivada sem cadastrar outra antes.

Em Mais → Gerenciar categorias, criem categorias que façam sentido para cada pessoa. Arquivar mantém os lançamentos antigos e retira a categoria dos novos registros. Não é possível mudar o tipo de uma categoria existente entre receita e despesa.

Se a versão anterior criou uma Carteira automática, ela é preservada. Vocês podem renomeá-la e informar o saldo real pelo ajuste, ou criar outra conta e depois arquivar a antiga.

## Rotina proposta de 14 dias

| Período | O que experimentar | O que observar |
| --- | --- | --- |
| Dia 1 | Configurar contas e categorias; registrar uma receita, uma despesa e um previsto | Saldo inicial e saldo após cada operação corretos; opções fáceis de encontrar |
| Dias 2 a 6 | Registrar as movimentações reais quando acontecerem; corrigir erros com Editar | Tempo para registrar, quantidade de toques, textos confusos, campos que faltam |
| Dia 7 | Conferir saldos; exportar um backup de cada celular | Nenhum saldo sem explicação; arquivo realmente salvo no destino escolhido |
| Dias 8 a 13 | Usar busca, filtros, lixeira e cartão, quando fizerem parte da rotina | Contexto mantido ao trocar de aba; facilidade para achar e corrigir registros |
| Dia 14 | Conferir saldos e exportar as observações de cada celular | Escolher os problemas que mais atrapalharam e as melhorias para o próximo piloto |

No fim de cada dia, basta uma conferência curta dos saldos e uma anotação quando algo dificultar o uso. Não é necessário criar observações em dias sem problemas.

No cartão, registrem a compra como despesa no cartão. Ao pagar, usem Pagar fatura. O pagamento sai da conta e não vira outra despesa. Nenhuma operação bancária é iniciada pelo aplicativo.

## Corrigir e encontrar registros

- Editar permite corrigir valor, data, situação, descrição, conta/cartão e categoria de lançamentos avulsos. Transferências avulsas também podem ter valor, contas e data corrigidos.
- O tipo da movimentação é mantido na edição. Para corrigir um tipo escolhido por engano, enviem o registro incorreto à lixeira e criem o correto.
- Uma compra de cartão não pode ser reduzida ou movida se isso deixar pagamentos acima do total da fatura.
- Parcelas, recorrências e pagamentos de fatura ainda não têm edição nesse formulário. A edição por alcance fica para uma próxima etapa.
- A lixeira permite restaurar exclusões. A exclusão agora pede confirmação.
- A busca pode ser combinada com tipo/situação, conta e categoria. Os nomes de contas e categorias arquivadas continuam no histórico.
- O novo formulário guarda os dados e a chave de gravação ao recriar a tela. Erros de validação aparecem dentro do formulário, que permanece aberto para correção.

## Registrar dificuldades

Em Mais → Seu piloto → Anotar uma dificuldade, escolham a tela e o impacto e escrevam o que aconteceu e o que esperavam. Exemplos úteis:

- “Ao girar o celular, perdi o que tinha digitado.”
- “Demorei para encontrar uma despesa do começo do mês.”
- “Queria registrar uma compra com menos toques.”

As observações ficam no celular. Exportar observações do piloto salva um `.txt` no destino escolhido, sem envio automático. O diário é separado do backup financeiro; exportem também as observações antes de desinstalar ou limpar o aplicativo.

## Quando o piloto terá cumprido seu papel

- As duas pessoas conseguem registrar as movimentações que fazem parte de sua rotina.
- Os saldos conferem com as operações registradas e as diferenças são explicáveis.
- Não aparecem registros duplicados após repetir o salvamento.
- É possível localizar, corrigir, excluir e recuperar um registro sem perder o contexto.
- O backup é salvo em arquivo e cada pessoa identifica qual cópia pertence ao seu celular.
- As dificuldades ficam registradas com exemplos suficientes para decidir a próxima melhoria.

Se aparecer diferença de saldo sem explicação, registrem a observação antes de fazer um ajuste para não esconder o problema durante a avaliação.

## Limites conhecidos

O piloto concentra os novos fluxos em contas e movimentações avulsas. Recorrências completas, edição por alcance, escolha de tema, reforço da derivação do PIN e criptografia do backup continuam pendentes. O backup atual é exportado sem senha, com aviso no aplicativo. A revisão técnica anterior continua em `REVISAO_BASE_2026-11-05.md`; ela descreve o estado anterior a este piloto.

## Validação desta versão

| Verificação | Resultado |
| --- | --- |
| Build do APK | Aprovado |
| Testes unitários | 52 aprovados: 34 de regras anteriores, 13 novos de edição/cadastros, 4 de backup e 1 de exemplo |
| Android 7.0 / API 24 | 21 testes instrumentados aprovados |
| Android 17 / API 37 | Os mesmos 21 testes instrumentados aprovados, com fonte do sistema em 200% |
| Fluxos instrumentados | 12 testes Room, 8 testes de interface e 1 teste de exemplo por dispositivo |
| Lint | Zero erros e 215 avisos; não foram suprimidos |
| Inspeção visual | Capturas dos fluxos de entrada, cadastro, registro, categorias e observações revisadas |

Os cenários de tela cobrem primeira conta, rascunho/chave após recriação, correção de erro sem fechar o formulário, edição com busca preservada, categoria personalizada, observação local, registro rápido e troca de sugestões arquivadas por opções ativas. O teste do registro rápido digita o valor e aciona o botão Salvar sem pedir o fechamento prévio do teclado.

Os testes de interface usam banco em memória e preferências próprias. Não houve teste em aparelho físico de vocês nem execução de 14 dias de uso real. Ainda há avisos de lint e requisitos da documentação inicial pendentes; a aprovação desta suíte não equivale à conclusão de todos os cenários T01–T34.

O formulário de lançamento mantém Salvar visível, permite rolar os demais campos e adapta as ações para fonte ampliada. A tela de Início e os diálogos foram ajustados para evitar sobreposição com barras do sistema e compressão dos campos.

Arquivo entregue: [APK do piloto](../app/build/outputs/piloto/LuminousWallet-piloto-0.1.apk).

SHA-256: `8BA6A54EE906A388294995CBF8E458A72625FAEAAFDCE8F30350421D455F9FDE`.

A entrega é um APK debug para teste privado. A versão já validada mantém o esquema Room 2 e o formato de backup 2 da revisão anterior.

Relatórios locais: `build/piloto/validacao/api24`, `build/piloto/validacao/api37`, `app/build/reports/tests/testDebugUnitTest` e `app/build/reports/lint-results-debug.html`.
