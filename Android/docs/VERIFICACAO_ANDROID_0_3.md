# Verificação do Luminous Wallet para Android 0.3

## Identificação da execução

- Execução em 11/11/2026. APK 0.3-piloto, código 4, variante localDebug e esquema Room 6.
- Commit de referência `ced0ff441f0c7f439f57a15273e09557472efd9a`. O APK inclui as mudanças locais desta revisão. O SHA-256 do APK e a data da execução estão no manifesto do pacote de evidências.
- Aparelho 23053RN02L, Android 15, 1080 × 2460, ADB por USB. Emulador Android 7.0, API 24, para interoperabilidade de backup. Os cenários financeiros usam bancos em memória e dados fictícios.
- Resultado da suíte final com 60 testes unitários e 41 instrumentados aprovados. O cenário visual também passou em uma execução dedicada com fonte a 130%.
- A matriz vincula os critérios AND às referências do roteiro e indica a dependência de cada aceite. O estado **NÃO IMPLEMENTADO** inclui aceites parciais.
- Roteiro de referência `Luminous_Wallet_Plano_Verificacao_Android_v1_0.docx`. Decisões homologadas em `Luminous_Especificacao_Tecnica_Final_v2_0.docx`.
- Resultado dos 54 critérios da matriz em escopo local e conectado. **28 OK**, **21 não implementados integralmente** e **5 bloqueados**.

## Resposta às oito revisões

| Revisão | Decisão | Resultado |
|---|---|---|
| REV-01 | FIN-R04 · AND-039 | Seleção explícita das linhas suspeitas. A opção de ignorar todas continua disponível na prévia. |
| REV-02 | SEG-02 · AND-003 | Recuperação de PIN permanece dependente de autenticação remota. Bloqueio local é testado separadamente. |
| REV-03 | DAD-01/02 · AND-041/042 | O pacote exportado pelo Android é backup pessoal do perfil. O identificador do perfil fica dentro do conteúdo autenticado. A cópia de recuperação e a restauração seguem o mesmo escopo. Backup do livro Casa depende de modelo e autorização remotos. |
| REV-04 | DAD-02/03 · AND-041/042 | LWB2 com AES-GCM, tag de 128 bits, salt de 16 bytes e nonce de 12 bytes. O KDF e a versão são autenticados como dados associados. O teste altera o conteúdo cifrado e verifica a base após a recusa. A senha é fornecida no fluxo e fica em memória durante a operação. |
| REV-05 | PAR-02/03, FIN-C02 · AND-020/021/052 | Edição e cancelamento de futuras com prévia e confirmação. Em fatura fechada, o valor é retificado por evento com motivo e vínculo. O vencimento histórico é preservado. Estornos em conta de pagamentos de compromissos ainda precisam de operação própria. |
| REV-06 | PAR-05 · AND-023 | Pagamentos de compromisso registram principal, encargos e data efetiva por evento. O vencimento permanece no compromisso. A previsão usa o principal em aberto. |
| REV-07 | CAR-02/04, FIN-C02 · AND-017/018 | Cenários de limite alterado, acréscimo após fechamento, estorno parcial, pagamento e estorno posterior. O crédito é visível. Sua compensação entre faturas fica pendente da regra de crédito excepcional. |
| REV-08 | UI-03, RNF-04 · AND-050/054 | O formulário de lançamento foi verificado nos dois temas com fonte a 130% e teclado real. A revisão das capturas levou à correção do contraste do valor e do botão Salvar. A sessão manual de TalkBack permanece pendente. |

## Matriz AND-001 a AND-054

| Verificação | Decisão ou requisito | Prioridade | Aceite | Dependência | Evidência ou pendência |
|---|---|---|---|---|---|
| AND-001 | SEG-01, FIN-F01 | P0 | NÃO IMPLEMENTADO | API | O primeiro acesso cria um PIN local. Login por e-mail, autorização do dispositivo e tokens dependem da API de identidade. |
| AND-002 | F06, SEG-01 | P0 | OK | Android local | PIN individual e isolamento local validados. A autorização remota dos integrantes pertence a AND-001. |
| AND-003 | SEG-02/03 | P1 | NÃO IMPLEMENTADO | API | Bloqueio progressivo do PIN local validado. A recuperação após autenticação do titular depende da API. |
| AND-004 | F02, RN-04 | P0 | NÃO IMPLEMENTADO | API | Os perfis locais são isolados. Múltiplos vínculos familiares, papéis e segregação do livro doméstico dependem da API. |
| AND-005 | F03/04, FIN-F04 | P0 | NÃO IMPLEMENTADO | API | Convites, saída da família e preservação de obrigações domésticas exigem vínculo persistente no servidor. |
| AND-006 | SEG-05, SINC-04 | P0 | NÃO IMPLEMENTADO | API | Listagem de dispositivos, sessões e revogação dependem da API. |
| AND-007 | C03/04, RN-02 | P0 | OK | Android local | `t01`, `t02`, `t03`, `t20` e `consultasAgregadasRespeitamStatusCartaoEExclusao` reconciliam saldo inicial, efetivados, previstos, exclusões, compras e ajustes. |
| AND-008 | RF-06, REL-01 | P1 | OK | Android local | `registroRapidoPermiteSalvarLogoAposDigitarValor`, `rascunhoEChaveSobrevivemRecriacaoESalvamUmaVez` e `t01–t03` cobrem cadastro, persistência e situação. |
| AND-009 | DAD-05 | P0 | OK | Android local | `editarAtualizaSaldoEPreservaBuscaAposTrocarAbaERecriar`, `falhaNaAuditoriaDaEdicaoPreservaValorOrigemEFaturas` e testes de lixeira verificam saldo, atualização e restauração lógica. |
| AND-010 | Regra anterior de transferência | P0 | OK | Android local | `transferenciaComTaxaDebitaUmaVezEmRoom` reenvia uma transferência de R$ 100 com R$ 2 de taxa. Origem termina em −R$ 2, destino em R$ 100 e existe um único registro. O formulário mostra o débito total antes da confirmação. |
| AND-011 | C03 | P2 | OK | Android local | O teste anterior confirma saldo negativo permitido. O aviso aparece em Início quando há conta ativa negativa. Perfil identifica individualmente a conta negativa. |
| AND-012 | C04 | P0 | OK | Android local | `tarifaAjusteECompetenciaNaoDuplicamSaidaDeCaixa` confirma motivo no evento e a exclusão do ajuste das receitas operacionais. O ajuste permanece no saldo efetivo. |
| AND-013 | REL-04 | P2 | OK | Android local | `editarAtualizaSaldoEPreservaBuscaAposTrocarAbaERecriar` verifica busca e filtro de conta. Movimento oferece seleção de mês, categoria, chips e limpeza dos filtros. |
| AND-014 | UI-05 | P2 | OK | Android local | O cenário comentaLancamentoComAutorEDataSemMudarSaldo publica e reabre o comentário, confere vínculo, autor, data, observação original e saldo. |
| AND-015 | CAR-01 | P0 | BLOQUEADO | API | O cadastro de cartão está isolado por titular. O cenário de vínculo doméstico depende do livro Casa e da autorização da API. |
| AND-016 | CAR-02 | P0 | OK | Android local | `t07`, `t13` e `vencimentoExplicitoPreveMesmoCicloGravado` cobrem consumo de limite e distribuição. O cálculo do cartão soma todas as parcelas ativas. |
| AND-017 | CAR-03 | P1 | OK | Android local | Fatura fechada conserva compra e vencimento. Acréscimos e estornos entram como eventos datados. O teste de retificação também altera o limite do cartão e verifica seu recálculo. |
| AND-018 | CAR-04/05 | P0 | OK | Android local | A suíte cobre quitação parcial, encargos, estorno parcial e estorno após pagamento. O crédito aparece no cartão, com o pagamento original preservado. |
| AND-019 | CAR-05, REL-01 | P0 | OK | Android local | Competência e caixa são testados em meses distintos. Acréscimo e estorno têm competência na data do próprio evento. |
| AND-020 | PAR-02, FIN-C02 | P1 | OK | Android local | Prévia, revalidação transacional e edição de parcela futura individual ou em lote. A alteração de valor em fatura fechada gera um evento vinculado e mantém a parcela e o vencimento históricos. |
| AND-021 | PAR-03 | P1 | NÃO IMPLEMENTADO | Android local | Cancelamento motivado em lote de parcelas futuras em aberto. Para compromisso pago em parte, encerra só o restante e conserva pagamentos. O cartão tem estorno separado. O fluxo equivalente para compromissos pagos em conta segue pendente. |
| AND-022 | FIN-R01 | P1 | OK | Android local | `recorrenciaDia31AjustaFevereiroESuportaLixeiraSemRecriar` e `t16_recorrenciaGeraPrevistosSemDuplicar` validam a âncora mensal e a geração idempotente. Movimento permite cadastrar e encerrar recorrência local. |
| AND-023 | PAR-05, P04 | P1 | OK | Android local | Pagamentos parciais antes e depois do vencimento de compromisso em conta, com datas efetivas, encargos e idempotência. A suíte verifica saldo real e previsto, rejeição de excedente e cancelamento do saldo restante. |
| AND-024 | FIN-R03 | P0 | NÃO IMPLEMENTADO | Android local | Quitação comum bloqueia excedente. Crédito produzido por estorno é exibido. Compensação, saque ou adiantamento exigem regra específica. |
| AND-025 | C02, UI-02 | P0 | NÃO IMPLEMENTADO | API | Família abre o estado de conexão necessário. A visão de dados autorizados depende do servidor. |
| AND-026 | P01 | P0 | NÃO IMPLEMENTADO | API | Pagamento doméstico com escolha contribuição ou reembolso depende do livro Casa. |
| AND-027 | FIN-C01 | P0 | NÃO IMPLEMENTADO | API | A criação de direito de reembolso por parcela paga depende do vínculo entre despesa doméstica e lançamento pessoal. |
| AND-028 | P03/04 | P0 | NÃO IMPLEMENTADO | API | Contribuições parciais de integrantes e consolidação do restante dependem do servidor. |
| AND-029 | FIN-C05 | P0 | NÃO IMPLEMENTADO | API | Rateio pessoal/doméstico precisa de modelo e operação que conciliem os dois livros. |
| AND-030 | C01, SEG-04 | P0 | BLOQUEADO | API | A suíte comprova isolamento local por perfil e backup. O cenário de administrador doméstico exige identidade, concessões e projeção mínima do dado no servidor. |
| AND-031 | P02, REL-05 | P0 | NÃO IMPLEMENTADO | API | Registro de reembolso doméstico recebido depende de obrigação e pagamento central vinculados. |
| AND-032 | MET-02, C02 | P1 | NÃO IMPLEMENTADO | API | Metas domésticas e contribuições autorizadas dependem da API. |
| AND-033 | MET-03/04 | P1 | NÃO IMPLEMENTADO | Android local | `t21_orcamentoAlertaEExcedido` e o cálculo local cobrem limite pessoal, alerta e exclusão de ajustes. Limites por escopo doméstico e marcos configuráveis ainda faltam. |
| AND-034 | MET-01/05 | P1 | OK | Android local | `t22_metaComValorMensalSugerido` e `editarMetaPreservaAporteERecalculaSugestao` cobrem o aporte sem receita e a sugestão de R$ 357,15 após alteração do alvo. |
| AND-035 | FIN-C03 | P1 | OK | Android local | reservaLogicaETransferenciaRealNaoDuplicamAporte confere saldo bancário, disponibilidade, transferência efetiva e um único aporte em reenvio. |
| AND-036 | REL-02 | P1 | OK | Android local | `projecaoCaixaRespeitaHorizontesSemMoverSaldo` confere as fronteiras de 30/60/90 dias, o saldo efetivo preservado e a inclusão do restante de fatura na data de vencimento. |
| AND-037 | REL-01/04/05 | P1 | OK | Android local | Relatório mensal, trimestral e anual com filtros por conta e categoria do perfil. Competência, caixa e resultado aparecem separadamente. Os filtros de casa dependem do livro doméstico. |
| AND-038 | REL-03, FIN-C04 | P0 | OK | Android local | `t23`, `tarifaAjusteECompetenciaNaoDuplicamSaidaDeCaixa` e `faturaComEncargosAfetaCaixaNoPagamentoSemDuplicarCompra` verificam saídas elegíveis, taxas e ausência de divisão quando receitas são zero. |
| AND-039 | DAD-04, FIN-R04 | P1 | OK | Android local | FIN-R04 implementado. A interface permite ignorar suspeitas ou selecionar quais incluir com confirmação. Prévia revalidada no momento da escrita e repetição da mesma confirmação sem nova gravação. |
| AND-040 | DAD-01, SEG-04 | P0 | OK | Android local | `fluxoFuturoIncluiSomentePrevistosECsvEscapaAspas` cobre período e codificação de campos. A exportação consulta o mesmo repositório autenticado do teste de isolamento. Ajustes e encargos são identificados no arquivo. |
| AND-041 | DAD-01/02 | P0 | OK | Android local | Backup pessoal LWB2 identificado por perfil e testado com senha incorreta, alteração da cifra e tentativa de restauração em outro perfil. Backup do livro Casa depende da API. |
| AND-042 | DAD-03, FIN-T01 | P0 | OK | Android local | Validação prévia em Room isolado, confirmação e substituição transacional com cópia anterior protegida. O teste de interoperabilidade registra os limites entre versões Android. |
| AND-043 | SINC-01, FIN-F02 | P0 | NÃO IMPLEMENTADO | API | A base local funciona offline. Renovação de autorização, vencimento de sete dias e fila integrada precisam da API. |
| AND-044 | SINC-03 | P0 | NÃO IMPLEMENTADO | API | Pagamento doméstico offline e aceite central dependem de endpoint, fila e reconciliação. |
| AND-045 | SINC-02, FIN-T02 | P0 | NÃO IMPLEMENTADO | API | Conflito de revisão entre dispositivos depende de revisões e regras de resolução do servidor. |
| AND-046 | API-04, FIN-T05 | P0 | BLOQUEADO | API | Concorrência e reenvio local são cobertos por `registroConcorrenteComMesmaChaveRetornaMesmoLancamento`. A interrupção de rede precisa de integração com a API. |
| AND-047 | SINC-05 | P1 | NÃO IMPLEMENTADO | API | Estados de sincronização precisam de conexão entre outbox, serviço remoto e apresentação. |
| AND-048 | DAD-05, FIN-T03 | P1 | NÃO IMPLEMENTADO | Android local | Exclusão lógica e restauração foram testadas. Purga controlada e política de retenção ainda faltam. |
| AND-049 | Observação final, UI-01 substituída | P2 | OK | Android local | `navegacaoOfereceFamiliaCentralECartoesDentroDeMovimento` confirma destino central, acesso a Cartões em Movimento e retorno. |
| AND-050 | UI-03 | P2 | BLOQUEADO | Validação manual | Rótulos e alcance dos controles foram verificados nos cenários automatizados. Leitura falada e navegação por gestos com TalkBack ainda requerem sessão manual. |
| AND-051 | UI-04 | P1 | OK | Android local | `formulariosRecusamLimiteNegativoPrazoZeroEParcelamentoIncompleto`, `erroDeValorMantemFormularioEPermiteCorrigir` e o caso CSV verificam erros, preservação de entrada e ausência de gravação parcial. |
| AND-052 | UI-04 | P1 | NÃO IMPLEMENTADO | Android local | Parcelas, cancelamentos, pagamentos, transferência e restauração oferecem prévia ou confirmação contextual. A edição geral de lançamento ainda precisa de prévia financeira dedicada. |
| AND-053 | RNF-04 | P2 | BLOQUEADO | API | Estados locais vazios e falhas de validação têm cobertura. Timeout, perda de permissão e indisponibilidade do servidor dependem da API. |
| AND-054 | RNF-04 | P3 | OK | Android local | `temasFonteETecladoMantemAcaoDeSalvarAcessivel` verifica teclado real, botão Salvar visível e contraste de pelo menos 4,5:1 no valor e no botão. As capturas confirmam o formulário em ambos os temas com fonte a 130%. Os cenários de observação e categoria exercitam a rolagem do formulário. |

## Compatibilidade de backup

O cabeçalho externo LWB2 preserva a derivação do arquivo original. Em aparelhos com PBKDF2-HMAC-SHA256, usa 600.000 iterações. O Android 7 usa a alternativa PBKDF2-HMAC-SHA1 com 1.400.000 iterações. O manifesto interno 3 identifica backups pessoais novos. O leitor continua aceitando o manifesto 2, com validação da titularidade de cada registro. Arquivos vazios legados são recusados quando não há identificação autenticada do perfil.

Interoperabilidade verificada em 11/11/2026 com amostras fictícias, antes do ajuste final de contraste. O LWB2 gerado no Android 7 foi restaurado no Android 15. O Android 7 recusou o LWB2 SHA256 gerado no Android 15 com a mensagem de compatibilidade esperada e preservou os dados. As amostras cifradas adulteradas foram recusadas nos dois ambientes.

Referências técnicas [SecretKeyFactory do Android](https://developer.android.com/reference/javax/crypto/SecretKeyFactory) e [NIST SP 800-38D](https://csrc.nist.gov/pubs/sp/800/38/d/final).

## Evidências compartilháveis

O arquivo `evidencias-luminous-android-0.3.zip` inclui esta matriz, `manifesto.txt`, os resultados em `unitarios/`, os logs em `instrumentados/` e as capturas em `telas/`. Os cenários usam dados fictícios.
