# Revisão da base do Luminous Wallet

Esta revisão registra o estado anterior ao piloto 0.1. As melhorias e a validação mais recentes estão no [guia do piloto](PILOTO_0_1.md).

Data: 05/11/2026. Referência: documentação inicial v1.0, principalmente os Documentos 2, 3, 4, 6 e 8, e inspeção do código existente.

A base organiza corretamente domínio, repositórios e Room e já contém regras úteis. O estado inicial, porém, não justificava classificar todas as fases como concluídas. Build e testes unitários aprovados não demonstravam exportação real, restauração íntegra, transações no SQLite, migrações ou conclusão dos fluxos de interface.

Esta revisão corrige problemas de integridade e exportação e acrescenta testes de regressão. Não representa a implementação integral dos 27 requisitos funcionais nem a aprovação dos 34 cenários originais.

## Problemas encontrados e correções

| Problema original | Consequência | Alteração nesta revisão |
| --- | --- | --- |
| Backup omitia faturas, planos de parcelas, orçamentos, aportes e auditoria | Arquivo insuficiente para recuperar o histórico | Exportação das 12 tabelas sob transação, incluindo arquivados e lixeira |
| Gson sem adaptadores para java.time | Exportação dependente de reflexão nas classes internas de datas | Adaptadores explícitos para LocalDate, YearMonth e Instant |
| Restauração executava gravações isoladas e mesclava bancos | Falha podia deixar base parcial; registros atuais permaneciam indevidamente | Validação anterior à gravação, limpeza e importação na mesma transação com rollback |
| Flag criptografado podia ser verdadeira sem criptografia | Falsa indicação de confidencialidade | Exportação com senha é recusada até implementar criptografia; arquivo atual informa sem senha |
| Botões de exportação só exibiam mensagens e restauração reaplicava os próprios dados | Usuário não conseguia salvar ou selecionar arquivos | Storage Access Framework para CSV e .lwb; seleção, prévia, confirmação e cópia de recuperação antes da restauração |
| Comandos financeiros e auditoria gravados separadamente | Lançamentos ou parcelas parciais em falhas | Executor de transação de domínio implementado por Room; aplicado a registro, transferência, ajuste, efetivação, lixeira, pagamento, parcelamento e geração de previstos; quatro formulários enviam chave de ação |
| Índices de idempotência, recorrência/data e plano/número não eram únicos | Duplicatas em concorrência | Índices únicos no esquema 2 e migração explícita 1→2 |
| INSERT REPLACE podia substituir registros em conflito | Perda de identidade ou relações | Inserção com ABORT e atualização por ID, dentro de transação; conflito é sinalizado |
| Saldos carregavam todos os lançamentos repetidamente | Custo crescente por conta | Agregação de movimentação por conta diretamente no SQLite |
| Pagamento aceitava data futura; pagamentos previstos reduziam a dívida | Saldo, limite e situação inconsistentes | Bloqueio de efetivação futura e cálculo de pagamentos apenas efetivados |
| Desfazer ou excluir pagamento não reconciliava a fatura | Situação Paga podia ficar desatualizada | Situação recalculada por datas e lançamentos; alterações que causariam pagamento excedente são bloqueadas |
| Primeira parcela era efetivada automaticamente | Contrariava RN-08 | Todas as parcelas nascem previstas; centavos restantes ficam na última |
| Parcelamento abaixo de um centavo por parcela deixava plano salvo antes de falhar | Plano órfão | Validação anterior às gravações |
| Recorrência em cartão não recebia fatura | Dívida sem ciclo de fatura | Geração vincula cada ocorrência à fatura correta |
| Registro aceitava conta inexistente/arquivada e combinações inválidas | Movimentações sem origem válida | Validação de origem, cartão, tipo e categoria informada nos comandos principais |
| Conversão monetária truncava overflow e não tratava espaço não separável | Valor incorreto ou erro ao reler moeda formatada | longValueExact e remoção dos espaços de formatação brasileiros |
| Parser normalizava datas inexistentes | 31/02 podia virar outra data sem aviso | Parsing estrito |
| CSV não escapava aspas | Arquivo quebrado em descrições reais | Campos delimitados e aspas duplicadas; período validado |
| Fluxo futuro incluía efetivados | Projeção não correspondia aos previstos | Filtro por PREVISTO |
| Comparação de categorias omitia despesas só existentes no mês anterior | Reduções a zero ficavam invisíveis | União das categorias dos dois meses, incluindo grupo Outros |
| Copiar orçamento substituía limites já definidos | Configuração atual podia ser perdida | Copia somente categorias ainda não configuradas |
| Operações do ViewModel não tratavam exceções de gravação | Possível encerramento ou botão sem recuperação | Tratamento de falhas e cancelamento; bloqueio de ação simultânea; botão do registro rápido acompanha estado de gravação |
| PIN não voltava a bloquear ao retornar; conteúdo era montado visível | Proteção de abertura incompleta | Bloqueio no retorno ao app e conteúdo oculto até desbloquear; salt aleatório e validação de quatro números |
| Categorias padrão eram populadas de forma assíncrona | Primeiro carregamento podia não encontrá-las | Inserção síncrona no callback de criação do banco |
| Backup automático do Android estava permitido por padrão | Contrariava armazenamento local sem exportação autorizada | Desativado no manifesto e excluído das regras de backup/transferência do sistema |

## Validação

Comando final executado com JBR do Android Studio e `ANDROID_SERIAL=emulator-5562`:

```powershell
.\gradlew.bat testDebugUnitTest connectedDebugAndroidTest assembleDebug lintDebug --offline --console=plain --max-workers=2
```

Resultado: **BUILD SUCCESSFUL**.

| Verificação | Resultado |
| --- | --- |
| Testes unitários | 39 aprovados: 34 métodos de regras financeiras, 4 de serialização/validação de backup e 1 teste de exemplo do projeto |
| Testes instrumentados | 11 aprovados no emulador isolado Luminous_Revisao_API24, Android 7.0: 10 testes reais de integridade Room e 1 teste de exemplo do projeto |
| APK debug | Gerado em `app/build/outputs/apk/debug/app-debug.apk` |
| Lint | Zero erros e 214 avisos; não foram suprimidos para fazer a tarefa passar |
| Abertura | APK instalado no emulador temporário; MainActivity retornou `Status: ok`; o log do processo foi conferido |

As contagens de métodos não equivalem à aprovação dos 34 cenários T01–T34 do documento. Os dois testes de exemplo não validam regras de negócio. Ainda não houve regressão visual completa.

Relatórios: [unitários](../app/build/reports/tests/testDebugUnitTest/index.html), [instrumentados](../app/build/reports/androidTests/connected/debug/index.html) e [lint](../app/build/reports/lint-results-debug.html).

SHA-256 do APK validado: `CC01EC31F11EC02712E546FEFA798A941C94F5021546453B783C783AEF8200EC`.

Os avisos de lint ainda incluem textos fixos em layouts/código e oportunidades de acessibilidade e manutenção. A execução anterior teve falha interna transitória da análise do lint; a execução final completa foi concluída sem esse erro.

Os testes de integração exercitam SQLite/Room real, inclusive falha injetada por trigger, concorrência de pagamentos, unicidade, ida e volta do backup completo e migração com dados. Fakes unitários não são apresentados como evidência de atomicidade do banco.

O teste antes chamado `t17_recorrenciaGeraPrevistosSemDuplicar` foi renomeado para T16: ele verificava geração repetida, e não edição com alcance, que é o T17 da documentação.

## Cobertura funcional e pendências

| Requisitos | Situação após esta revisão |
| --- | --- |
| RF-01, RF-04, RF-05 | Cadastro simples e categorias padrão existem; faltam assistente inicial, gestão completa de categorias, edição/arquivamento nas telas e nomes únicos entre ativos |
| RF-02, RF-03 | Saldos calculados e ajuste auditado; agregação por conta validada por integração |
| RF-06, RF-07, RF-08 | Núcleo de registro, transferência e efetivação com transação e validações; categoria ainda pode ser omitida pelo contrato existente |
| RF-09 | Lixeira e restauração existem; falta edição completa de lançamentos |
| RF-10 | Busca e filtros básicos existem; filtros por conta/categoria e preservação integral de rolagem/contexto precisam ser concluídos e testados |
| RF-11 | Registro rápido, sugestões, bloqueio durante gravação e chave por formulário conectada aos comandos de registro, transferência, pagamento e parcelamento; persistência de formulário/chave após recriação ainda precisa ser concluída |
| RF-12 | Cadastro de cartão existe; seleção da conta de pagamento padrão e gestão completa permanecem pendentes |
| RF-13, RF-14, RF-15 | Compra, ciclo, totais e pagamento possuem correções e testes; falta roteiro completo em aparelho |
| RF-16 | Parcelamento e prévia existem; parcelas previstas e gravação atômica corrigidas |
| RF-17 | Gerador semanal/mensal/anual existe; falta fluxo completo de cadastro e gestão de recorrências |
| RF-18 | Edição e exclusão por alcance ainda não implementadas |
| RF-19, RF-20, RF-21 | Orçamento, alertas e metas existem; validações reforçadas; interface completa ainda requer regressão |
| RF-22, RF-23, RF-24 | Resumo, comparação e projeção existem; corrigidos filtros e grupos ausentes; desempenho com grande volume não foi medido |
| RF-25 | Geração e salvamento real de CSV por período implementados; testar provedores de arquivos em aparelho |
| RF-26 | Backup completo, verificação, seleção de arquivo e restauração transacional implementados; criptografia com senha, recuperação em área física temporária e política de backup por alteração/antes de migração permanecem pendentes |
| RF-27 | PIN e limpeza existem; tema configurável e validação integral de segurança/acessibilidade permanecem pendentes |

## Prioridades seguintes

1. Completar proteção na persistência: chaves estrangeiras, restrições de valores e nomes únicos entre cadastros ativos. Validar o tratamento de dados antigos antes de endurecer novas restrições.
2. Preservar formulário e chave de ação após recriação e manter formulários em falhas também nos diálogos de pagamento, parcelas e cadastros.
3. Implementar cadastro/edição de recorrências e operações por alcance, sem tocar nos efetivados.
4. Implementar criptografia autenticada do .lwb e derivação robusta para PIN; o PIN atual usa SHA-256 com salt, sem função lenta de derivação e sem limitação de tentativas.
5. Concluir onboarding, edição/arquivamento, filtros, tema e acessibilidade, com testes de interface.
6. Executar os 34 cenários originais, testes de falta de espaço/interrupção, funcionamento offline após reinício e medição em aparelho de entrada.

## Limites e decisões desta entrega

- O formato .lwb agora usa manifesto versão 2. Arquivos antigos incompletos são recusados; nunca são ativados silenciosamente.
- A migração 1→2 não apaga nem consolida duplicatas financeiras. Caso a base antiga viole os novos índices únicos, a migração falha e requer correção explícita dos conflitos. Ainda falta a cópia automática pré-migração prevista no Documento 6.
- A restauração substitui registros dentro de uma transação SQLite após validar o pacote em memória; não troca fisicamente dois arquivos de banco. O rollback é testado; falta ensaio de falta de espaço e interrupção do processo.
- SHA-256 verifica integridade do arquivo sem senha; não oferece confidencialidade nem autenticação contra adulteração intencional. A exportação com senha não simula proteção: é recusada.
- IDs históricos são preservados. Os dados do usuário não foram limpos para aplicar as correções.
- Não foram implementados API, login, sincronização ou integração bancária. O Documento 7 continua como proposta futura.
- Não houve validação visual completa, acessibilidade com TalkBack/texto ampliado ou ensaio de usabilidade em aparelho físico.

## Referências técnicas consultadas

- [Documentos e arquivos pelo Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files).
- [Migrações e histórico de esquema do Room](https://developer.android.com/training/data-storage/room/migrating-db-versions).

Documentação de origem: [pacote inicial v1.0](C:/Users/diosn/Downloads/AppMobile/Luminous_Wallet_Documentacao_v1_0.zip). Os arquivos originais não foram alterados.

## Arquivos de implementação e teste

- `dados/backup/BackupManager.kt` e `BackupCodec.kt`: pacote completo, datas, validação e restauração.
- `dados/dao/Daos.kt`, `dados/banco/LuminousWalletDatabase.kt`, `dados/entidade/Entidades.kt` e `app/schemas/.../{1,2}.json`: gravação, agregação, limpeza, seed, índices e migração.
- `dominio/repositorio/Transacao.kt`, `dados/repositorio/RoomTransacao.kt`, `Repositorios.kt` e `RepositoriosImpl.kt`: contrato de transação e soma por conta.
- Casos de uso de lançamentos, cartões, recorrências, orçamento, metas e relatórios, incluindo `EstadoFatura.kt`.
- `comum/MoedaUtils.kt`, `DataUtils.kt` e `SegurancaUtils.kt`: valores, datas e PIN; atualização do construtor de Locale também em formatadores existentes.
- `ui/AppContainer.kt`, `WalletViewModel.kt`, `DialogosHelper.kt`, `fragment/MaisFragment.kt` e `MainActivity.kt`: ligação das operações, arquivos, falhas e bloqueio.
- `AndroidManifest.xml`, regras XML de backup e `app/build.gradle.kts`.
- `RegrasFinanceirasTest.kt`, `FakeRepositorios.kt`, `BackupCodecTest.kt` e `IntegridadeRoomTest.kt`.

Os caminhos Kotlin acima são relativos a `app/src/main/java/br/com/luminous/wallet` e às respectivas pastas `test`/`androidTest`. O histórico de esquema é exportado para permitir futuras revisões e testes de migração.
