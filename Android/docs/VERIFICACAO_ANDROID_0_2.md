# Verificação do Luminous Wallet para Android

## Resultado e condições de teste

Execução em 11/11/2026. Piloto local 0.2, variante `localDebug`, código de versão 3 e Room 5. Aparelho 23053RN02L com Android 15, resolução de 1080 × 2460, tema claro nas capturas e conexão ADB por USB. Os testes de interface usam o banco em memória do `PilotoTestApplication`, perfis fictícios e ações dentro das views porque o aparelho bloqueia a injeção de toques. A instalação foi feita com atualização do APK e preservou a base do aplicativo. Os testes de migração abrem bancos fictícios das versões 1 a 4 com a cadeia real até a versão 5.

A aceitação integral depende de uma API com identidade, autorização e sincronização, e de requisitos locais ainda abertos. O inventário é uma verificação do piloto local. Um caso parcialmente entregue aparece como **NÃO IMPLEMENTADO** quando falta parte do aceite. **BLOQUEADO** indica um cenário que requer uma dependência ou execução adicional.

Dos 54 itens, 22 estão OK, 25 aguardam parte ou toda a implementação e 7 estão bloqueados. Passaram 59 testes unitários e 32 instrumentados. O APK 0.2 abriu no aparelho após a suíte.

## Matriz de aceitação

| ID | Severidade | Status | Cenário, evidência e pendência |
|---|---|---|---|
| AND-001 | P0 | NÃO IMPLEMENTADO | O primeiro acesso cria um PIN local. Login por e-mail, autorização do dispositivo e tokens dependem da API de identidade. |
| AND-002 | P0 | OK | `primeiroAcessoETrocaDePerfilIsolamDados` cadastra Mãe, verifica ausência de contas, lançamentos e orçamentos de Pai e testa PIN incorreto e correto na troca. A autorização remota dos integrantes pertence a AND-001. |
| AND-003 | P1 | NÃO IMPLEMENTADO | `bloqueioProgressivoIsolaTentativasPorPerfil` verifica bloqueio crescente, isolamento das tentativas e desbloqueio após o prazo. Redefinição pelo titular requer identidade remota. |
| AND-004 | P0 | NÃO IMPLEMENTADO | Os perfis locais são isolados. Múltiplos vínculos familiares, papéis e segregação do livro doméstico dependem da API. |
| AND-005 | P0 | NÃO IMPLEMENTADO | Convites, saída da família e preservação de obrigações domésticas exigem vínculo persistente no servidor. |
| AND-006 | P0 | NÃO IMPLEMENTADO | Listagem de dispositivos, sessões e revogação dependem da API. |
| AND-007 | P0 | OK | `t01`, `t02`, `t03`, `t20` e `consultasAgregadasRespeitamStatusCartaoEExclusao` reconciliam saldo inicial, efetivados, previstos, exclusões, compras e ajustes. |
| AND-008 | P1 | OK | `registroRapidoPermiteSalvarLogoAposDigitarValor`, `rascunhoEChaveSobrevivemRecriacaoESalvamUmaVez` e `t01–t03` cobrem cadastro, persistência e situação. |
| AND-009 | P0 | OK | `editarAtualizaSaldoEPreservaBuscaAposTrocarAbaERecriar`, `falhaNaAuditoriaDaEdicaoPreservaValorOrigemEFaturas` e testes de lixeira verificam saldo, atualização e restauração lógica. |
| AND-010 | P0 | OK | `transferenciaComTaxaDebitaUmaVezEmRoom` reenvia uma transferência de R$ 100 com R$ 2 de taxa. Origem termina em −R$ 2, destino em R$ 100 e existe um único registro. O formulário mostra o débito total antes da confirmação. |
| AND-011 | P2 | OK | O teste anterior confirma saldo negativo permitido. O aviso aparece em Início quando há conta ativa negativa. Perfil identifica individualmente a conta negativa. |
| AND-012 | P0 | OK | `tarifaAjusteECompetenciaNaoDuplicamSaidaDeCaixa` confirma motivo no evento e a exclusão do ajuste das receitas operacionais. O ajuste permanece no saldo efetivo. |
| AND-013 | P2 | OK | `editarAtualizaSaldoEPreservaBuscaAposTrocarAbaERecriar` verifica busca e filtro de conta. Movimento oferece seleção de mês, categoria, chips e limpeza dos filtros. |
| AND-014 | P2 | BLOQUEADO | A observação continua editável. Comentários locais são eventos com autor e data no menu do lançamento. O roteiro automatizado ainda precisa cobrir publicação e leitura do comentário após reabrir. |
| AND-015 | P0 | BLOQUEADO | O cadastro de cartão está isolado por titular. O cenário de vínculo doméstico depende do livro Casa e da autorização da API. |
| AND-016 | P0 | OK | `t07`, `t13` e `vencimentoExplicitoPreveMesmoCicloGravado` cobrem consumo de limite e distribuição. O cálculo do cartão soma todas as parcelas ativas. |
| AND-017 | P1 | OK | `t08_e_t09_regraCicloFaturaFechamentoVencimento` e `vencimentoExplicitoPreveMesmoCicloGravado` conferem virada de ciclo e meses curtos. Datas persistidas de faturas anteriores são preservadas ao editar o cartão. |
| AND-018 | P0 | OK | `faturaMostraItensEAceitaPagamentoParcialEQuitacao` percorre a UI. `faturaComEncargosAfetaCaixaNoPagamentoSemDuplicarCompra` verifica tarifa, saldo e liberação do limite. |
| AND-019 | P0 | OK | O teste de encargos registra uma compra no mês anterior e quita no mês seguinte. Competência anterior recebe o principal. Caixa do mês do pagamento recebe principal e encargo. |
| AND-020 | P1 | NÃO IMPLEMENTADO | A edição individual futura já é testada e protege faturas com pagamento. Edição em lote e ajuste de fatura fechada por evento precisam de fluxo próprio. |
| AND-021 | P1 | NÃO IMPLEMENTADO | Parcela futura aceita cancelamento motivado com auditoria e lixeira. Encerrar uma recorrência remove previsões futuras. Cancelamento em lote de compromisso e estorno financeiro separado ainda precisam de fluxo. |
| AND-022 | P1 | OK | `recorrenciaDia31AjustaFevereiroESuportaLixeiraSemRecriar` e `t16_recorrenciaGeraPrevistosSemDuplicar` validam a âncora mensal e a geração idempotente. Movimento permite cadastrar e encerrar recorrência local. |
| AND-023 | P1 | NÃO IMPLEMENTADO | Fatura aceita data efetiva e pagamento parcial antecipado com encargo separado. Compromisso fora do cartão ainda precisa de quitação parcial que preserve data prevista e pagamento efetivo. |
| AND-024 | P0 | NÃO IMPLEMENTADO | `t10_e_t11_e_t12_pagamentoFatura` e `pagamentosConcorrentesNaoUltrapassamFatura` confirmam a rejeição do excedente. A operação distinta para crédito ou adiantamento ainda requer definição e fluxo. |
| AND-025 | P0 | NÃO IMPLEMENTADO | Família abre o estado de conexão necessário. A visão de dados autorizados depende do servidor. |
| AND-026 | P0 | NÃO IMPLEMENTADO | Pagamento doméstico com escolha contribuição ou reembolso depende do livro Casa. |
| AND-027 | P0 | NÃO IMPLEMENTADO | A criação de direito de reembolso por parcela paga depende do vínculo entre despesa doméstica e lançamento pessoal. |
| AND-028 | P0 | NÃO IMPLEMENTADO | Contribuições parciais de integrantes e consolidação do restante dependem do servidor. |
| AND-029 | P0 | NÃO IMPLEMENTADO | Rateio pessoal/doméstico precisa de modelo e operação que conciliem os dois livros. |
| AND-030 | P0 | BLOQUEADO | A suíte comprova isolamento local por perfil e backup. O cenário de administrador doméstico exige identidade, concessões e projeção mínima do dado no servidor. |
| AND-031 | P0 | NÃO IMPLEMENTADO | Registro de reembolso doméstico recebido depende de obrigação e pagamento central vinculados. |
| AND-032 | P1 | NÃO IMPLEMENTADO | Metas domésticas e contribuições autorizadas dependem da API. |
| AND-033 | P1 | NÃO IMPLEMENTADO | `t21_orcamentoAlertaEExcedido` e o cálculo local cobrem limite pessoal, alerta e exclusão de ajustes. Limites por escopo doméstico e marcos configuráveis ainda faltam. |
| AND-034 | P1 | OK | `t22_metaComValorMensalSugerido` e `editarMetaPreservaAporteERecalculaSugestao` cobrem o aporte sem receita e a sugestão de R$ 357,15 após alteração do alvo. |
| AND-035 | P1 | NÃO IMPLEMENTADO | Aportes locais existem como reserva lógica. Reserva vinculada à disponibilidade de conta e aporte por transferência real precisam de vínculo e conciliação. |
| AND-036 | P1 | OK | `projecaoCaixaRespeitaHorizontesSemMoverSaldo` confere as fronteiras de 30/60/90 dias, o saldo efetivo preservado e a inclusão do restante de fatura na data de vencimento. |
| AND-037 | P1 | NÃO IMPLEMENTADO | O detalhado distingue competência e caixa e mostra histórico trimestral. Comparativo anual e filtros do relatório ainda faltam. |
| AND-038 | P0 | OK | `t23`, `tarifaAjusteECompetenciaNaoDuplicamSaidaDeCaixa` e `faturaComEncargosAfetaCaixaNoPagamentoSemDuplicarCompra` verificam saídas elegíveis, taxas e ausência de divisão quando receitas são zero. |
| AND-039 | P1 | OK | `importarCsvValidaMapeamentoPreservaDadosEIgnoraDuplicados` usa cabeçalhos externos, campo entre aspas, duplicação e data impossível. Reenvio importa zero e erro preserva a base. O fluxo do seletor de arquivos ainda precisa de verificação manual. |
| AND-040 | P0 | OK | `fluxoFuturoIncluiSomentePrevistosECsvEscapaAspas` cobre período e codificação de campos. A exportação consulta o mesmo repositório autenticado do teste de isolamento. Ajustes e encargos são identificados no arquivo. |
| AND-041 | P0 | OK | `backupProtegidoPorPerfilRecusaSenhaErradaECruzamentoDeDonos` valida LWB2, senha errada, leitura e escopo. Backup usa AES-GCM com chave derivada da senha e metadados versionados. |
| AND-042 | P0 | OK | `backupCompletoSubstituiSemMesclarEPreservaDozeTabelas`, `falhaDuranteRestauracaoMantemBaseAnterior` e o teste de LWB2 cobrem substituição, falha e isolamento. O fluxo prepara um Room em memória para validar, pede confirmação e guarda uma cópia protegida antes de substituir o perfil. |
| AND-043 | P0 | NÃO IMPLEMENTADO | A base local funciona offline. Renovação de autorização, vencimento de sete dias e fila integrada precisam da API. |
| AND-044 | P0 | NÃO IMPLEMENTADO | Pagamento doméstico offline e aceite central dependem de endpoint, fila e reconciliação. |
| AND-045 | P0 | NÃO IMPLEMENTADO | Conflito de revisão entre dispositivos depende de revisões e regras de resolução do servidor. |
| AND-046 | P0 | BLOQUEADO | Concorrência e reenvio local são cobertos por `registroConcorrenteComMesmaChaveRetornaMesmoLancamento`. A interrupção de rede precisa de integração com a API. |
| AND-047 | P1 | NÃO IMPLEMENTADO | Estados de sincronização precisam de conexão entre outbox, serviço remoto e apresentação. |
| AND-048 | P1 | NÃO IMPLEMENTADO | Exclusão lógica e restauração foram testadas. Purga controlada e política de retenção ainda faltam. |
| AND-049 | P2 | OK | `navegacaoOfereceFamiliaCentralECartoesDentroDeMovimento` confirma destino central, acesso a Cartões em Movimento e retorno. |
| AND-050 | P2 | BLOQUEADO | Há rótulos, descrições e alertas acessíveis nos novos controles. A sessão de TalkBack e fonte ampliada requer execução manual no aparelho. |
| AND-051 | P1 | OK | `formulariosRecusamLimiteNegativoPrazoZeroEParcelamentoIncompleto`, `erroDeValorMantemFormularioEPermiteCorrigir` e o caso CSV verificam erros, preservação de entrada e ausência de gravação parcial. |
| AND-052 | P1 | NÃO IMPLEMENTADO | Transferência, pagamento de fatura, cancelamento individual e restauração apresentam resumo ou confirmação. Prévia em lote e efeitos de mudanças em fatura fechada dependem de AND-020 e AND-021. |
| AND-053 | P2 | BLOQUEADO | Estados locais vazios e falhas de validação têm cobertura. Timeout, perda de permissão e indisponibilidade do servidor dependem da API. |
| AND-054 | P3 | BLOQUEADO | A suíte atravessa modais e formulários. Revisão visual completa de tema claro/escuro, teclado real e fonte ampliada precisa de teste manual. |

## Correções e decisões do piloto

- **BUG-001 · P0 · AND-002/041/042.** Antes, o PIN era comum e o backup do perfil principal podia incluir os demais. Agora há credencial por perfil e exportação/restauração com filtro de proprietário. A transição de quem tinha PIN comum pede o PIN anterior antes do cadastro individual.
- **BUG-002 · P0 · AND-010/012/018/019/038.** A migração 4→5 cria campos para encargo e ajuste e reconhece ajustes antigos gerados pelo aplicativo. Taxa e encargo afetam caixa uma vez. Pagamento da fatura não reapresenta o principal como compra no mês do pagamento.
- **BUG-003 · P1 · AND-039.** A importação aceita CSV UTF-8 com cabeçalho e mapeamento. O limite do piloto é 2 MiB e 5.000 linhas. Duplicatas usam conta, tipo, valor, data, descrição e categoria. O fluxo sinaliza registros iguais mesmo se um deles estiver na lixeira.
- **BUG-004 · P2 · AND-049.** Família ocupa o centro da barra. Cartões e faturas ficam dentro de Movimento. Perfil reúne arquivos e segurança.
- **PIN local.** Quatro dígitos, chave HMAC do Android Keystore e espera progressiva a partir da terceira tentativa, limitada a 15 minutos. Recuperação remota ainda não implementada. [Android Keystore](https://developer.android.com/privacy-and-security/keystore)
- **Backup.** LWB2 usa AES-256-GCM, senha de pelo menos 12 caracteres, salt e nonce aleatórios e PBKDF2-HMAC-SHA256 onde disponível. Em Android 7, arquivos novos usam PBKDF2-HMAC-SHA1 por compatibilidade. Abrir um LWB2 com SHA256 requer Android 8 ou superior. A restauração legada aceita somente registros do perfil atual. As exportações automáticas anteriores sem senha deixaram de ser agendadas. [Criptografia no Android](https://developer.android.com/privacy-and-security/cryptography) · [Algoritmos por nível de API](https://developer.android.com/reference/javax/crypto/SecretKeyFactory)

## Evidências

- Unitários em `app/build/test-results/testLocalDebugUnitTest`.
- [Log da suíte USB](<C:/Users/diosn/.codex/visualizations/2026/11/11/01a1c8b1-b193-70e3-a8c6-a29ab236dccf/testes-usb-piloto-0.2.txt>). As preferências e registros da suíte são fictícios e separados do aplicativo instalado.
- [Captura de Família](<C:/Users/diosn/.codex/visualizations/2026/11/11/01a1c8b1-b193-70e3-a8c6-a29ab236dccf/familia-piloto-0.2.png>) e [captura de fatura](<C:/Users/diosn/.codex/visualizations/2026/11/11/01a1c8b1-b193-70e3-a8c6-a29ab236dccf/fatura-piloto-0.2.png>) com dados de teste.
- Cenários de continuidade de maior prioridade são identidade e permissões remotas, livro Casa, sincronização e a recuperação de PIN do titular.

