# Entrada na família e despesas da Casa

O Luminous Wallet 0.5-piloto oferece o fluxo familiar na variante Android `remotoDebug` e no Luminous Dashboard. O cadastro pessoal, o PIN local e a digital dão acesso à carteira no aparelho. Para usar a Casa, entre com uma identidade remota na aba **Família**. O livro da Casa e a conta pessoal remota são gravados no PostgreSQL do ambiente selecionado. O livro pessoal local fica no Room.

No Android, a aba **Família** oferece **Minhas famílias e pedidos**, **Encontrar família** e **Pedir entrada com código ou QR**. Ao abrir uma família, a tela identifica o vínculo ativo. Responsáveis e administradores consultam os totais do **Caixa da Casa** quando a API autoriza. Integrantes consultam os compromissos e reembolsos disponíveis para sua conta. O registro de um pagamento começa no compromisso correspondente.

## Pedir entrada sem código

1. No **Luminous Dashboard**, selecione a família e abra **Família e acessos → Configurar descoberta**. Ative **Mostrar o nome na busca**, revise o nome que será publicado e confirme. Famílias novas começam com o nome oculto.
2. Em **Encontrar família**, no app ou no painel, busque pelo nome publicado e toque em **Pedir entrada**. Para famílias com o nome oculto, use o código ou leia o QR no Android.
3. No painel, abra **Família e acessos → Pedidos de entrada**. O responsável ou administrador pode aprovar ou recusar. A tela visível consulta a API a cada oito segundos.
4. No Android, **Minhas famílias e pedidos** consulta vínculos e decisões a cada seis segundos enquanto a tela está aberta e disponível para atualização. O histórico mostra **Aguardando aprovação**, **Aprovado** ou **Recusado**. A lista de vínculos passa a mostrar a família após a aprovação.

A descoberta retorna somente o identificador e o apelido. A API aceita até cinco novos pedidos diretos por identidade em uma hora e somente um pedido pendente por pessoa e família. Após uma interrupção da rede, **Reenviar operação pendente** usa a mesma chave. Desativar a descoberta remove o apelido da busca e mantém os pedidos já enviados disponíveis para decisão.

## Convidar por QR e trocar de família

Responsáveis e administradores podem escolher **Gerar QR de entrada** no painel ou ao abrir uma família no app. O painel oferece download em PNG. No Android, a pessoa convidada abre **Família → Pedir entrada com código ou QR**, toca em **Ler QR**, aponta a câmera e confirma o envio. O QR preenche o mesmo código que pode ser colado manualmente. Gerar outro convite substitui o código vigente para novos pedidos.

Em **Minhas famílias**, a pessoa pode consultar vínculos ativos e abrir cada família no Android. O painel permite trocar a família ativa entre as que a pessoa administra e gerenciar os demais vínculos na mesma seção. **Sair da família** encerra apenas o vínculo selecionado. O responsável precisa transferir a responsabilidade antes de sair.

## Como testar

1. Inicie o ambiente descartável com `pwsh -File ./tools/Iniciar-ApiHomologacao.ps1 -BackendRoot 'C:/Users/diosn/source/repos/BackendApi'`. O script informa o caminho do certificado público e dos dois logins fictícios. Deixe o terminal aberto durante o teste.
2. Configure `WALLET_HOMOLOGACAO_CA` com o caminho de `localhost.der`, compile `:app:assembleRemotoDebug` e use `adb -s <serial> reverse tcp:17443 tcp:17443`. Instale o APK `app/build/outputs/apk/remoto/debug/app-remoto-debug.apk`. Os comandos completos de compilação e instalação estão no [guia da integração](INTEGRACAO_ANDROID_API.md).
3. Inicie o Luminous Dashboard apontando para a API local. No navegador, entre com o primeiro login fictício, crie a família e clique em **Gerar QR de entrada**.
4. No Android, abra **Família → Pedir entrada com código ou QR**. Entre com o segundo login se ainda não houver uma sessão. Leia o QR ou cole o código completo e toque em **Enviar pedido**. Em **Minhas famílias e pedidos**, a tela mostra **Aguardando aprovação** enquanto o pedido estiver pendente.
5. No painel web, aguarde o pedido aparecer e clique em **Aprovar** ou **Recusar**. Após aprovar, crie um compromisso e selecione o integrante no campo **Atribuir a**. Um compromisso sem atribuição fica disponível à administração.
6. No Android, aguarde o vínculo aparecer e abra a família. Selecione o compromisso, a conta pessoal remota e o valor. Escolha **Contribuição** ou **Reembolsável**, revise e confirme o registro de um pagamento já efetuado. A tela atualiza o valor em aberto e exibe o reembolso autorizado quando aplicável.
7. Volte ao painel e atualize a lista. O pagamento mostra data, valor e classificação. O administrador pode consultar o registro doméstico com o acesso do seu papel. O saldo e o extrato da conta pessoal continuam restritos ao titular ou a uma concessão específica.

Quando a API demora ou a conexão cai durante uma escrita, **Reenviar operação pendente** reaproveita a mesma chave e o mesmo comando. Uma nova consulta lê os saldos e estados da API. Se a identidade remota ainda não tiver uma conta ativa, a tela permite criar uma conta corrente de teste com saldo inicial zero.

## Regras de autorização e consistência

- Responsáveis e administradores ativos emitem códigos e decidem pedidos da sua própria família. A aprovação cria o papel **Integrante**. A conta pode participar de mais de uma família, com permissões avaliadas separadamente para cada Casa.
- O código permite enviar um pedido e expira em 48 horas. O servidor armazena seu hash. Gerar outro código substitui o anterior para novos pedidos. Os pedidos já enviados continuam disponíveis para decisão. Após uma recusa, um novo pedido para a mesma família exige um novo código.
- O solicitante acompanha os próprios pedidos. Antes da aprovação, pode consultar o estado do pedido. As consultas e escritas do livro Casa exigem vínculo ativo e autorização sobre o recurso. A decisão registra autor, data, revisão e mudança de estado na auditoria da família.
- **Contribuição** registra o pagamento sem criar valor a receber. **Reembolsável** cria o valor a receber pelo principal pago. O servidor debita a conta pessoal remota, atualiza o compromisso e grava o reembolso aplicável em uma transação. O cliente envia as revisões exibidas e preserva a chave em reenvios.

## Contrato e arquivos

| Rota | Função |
|---|---|
| `POST /api/v1/familias/{familiaId}/codigos-entrada` | Emitir ou renovar o código. |
| `GET /api/v1/familias/descoberta` | Buscar famílias pelo nome publicado. |
| `GET/PATCH /api/v1/familias/{familiaId}/descoberta` | Consultar ou alterar a visibilidade do nome. |
| `POST /api/v1/familias/{familiaId}/solicitacoes-entrada/diretas` | Pedir entrada sem código. |
| `POST /api/v1/familias/{familiaId}/saida` | Encerrar o próprio vínculo com revisão esperada. |
| `GET /api/v1/me/solicitacoes-entrada` | Acompanhar os próprios pedidos. |
| `POST /api/v1/familias/{familiaId}/solicitacoes-entrada` | Solicitar entrada com o código. |
| `GET /api/v1/familias/{familiaId}/solicitacoes-entrada` | Consultar pedidos como administrador. |
| `POST /api/v1/familias/{familiaId}/solicitacoes-entrada/{id}/decisoes` | Aprovar ou recusar com revisão esperada. |
| `GET /api/v1/familias/{familiaId}/caixa` | Consultar os totais da Casa como responsável ou administrador. |
| `GET /api/v1/familias/{familiaId}/pagamentos` | Consultar os registros domésticos como administrador. |

O Android também usa as rotas existentes de cadastro, sessão, famílias, contas pessoais, compromissos, pagamento doméstico e reembolsos. As escritas usam sessão HTTPS, `X-CSRF-Token` e, nos comandos de domínio, `Idempotency-Key`. O contrato gerado está em `docs/openapi-v1.json` do BackendApi.

- **Android** — `FamiliaFragment.kt`, `HomologacaoActivity.kt`, `PainelFamilia.kt` e `FamiliasRemotasRepositorio.kt`.
- **API** — `Application/FamilyJoin.cs`, `Application/Families.cs`, `Application/Household.cs` e `Api/Routes.cs`.
- **Painel web** — `Luminous Dashboard/src/main/resources/web/app.js` e `styles.css`, servidos pelo proxy `Dashboard.java`.

## Verificação

- Em 12/11/2026, duas sessões fictícias no navegador confirmaram busca por nome, publicação e ocultação automática, aprovação sem recarregar a página, dois vínculos simultâneos e saída de uma família preservando a outra. O PNG de convite do painel foi decodificado com ZXing.
- No emulador Android 15, o app exibiu aprovação e recusa automaticamente, permitiu sair de uma família e gerou um QR que decodificou para o mesmo código mostrado no convite. A leitura com a câmera do celular físico fica para a próxima rodada.
- Em 12/11/2026, dois pedidos diretos foram enviados pelo Android no celular via USB com contas fictícias. O painel web aprovou um e recusou o outro. Uma consulta independente confirmou uma única solicitação para cada família e acesso apenas à aprovada. A tela do celular ficou bloqueada. A validação visual da busca, do pedido pendente e dos dois resultados no Android foi concluída no emulador.
- O teste Android simulou a perda da conexão durante o envio, reabriu a fila persistida e reenviou o mesmo comando no celular e no emulador. A API também validou envios concorrentes, o limite por identidade e a recusa de decisão por integrante comum.
- Em 11/11/2026, o Android de homologação em um emulador Android 15 enviou o pedido pelo túnel ADB. O navegador aprovou o pedido e atribuiu um compromisso de R$ 80,00 ao integrante. A tela Android mostrou o estado pendente antes da aprovação e o compromisso após atualizar.
- O registro reembolsável de R$ 30,00 deixou R$ 50,00 em aberto e R$ 30,00 a receber. Para o segundo pagamento, o túnel foi interrompido antes da confirmação. O reenvio após restabelecer a conexão confirmou uma única contribuição de R$ 10,00. O painel passou a mostrar R$ 40,00 em aberto e os dois pagamentos domésticos.
- A suíte da API passou no PostgreSQL descartável, com validação do OpenAPI publicado. O modo local passou em 60 testes unitários e 43 instrumentados no celular via USB. A versão local 0.5-piloto ficou instalada no celular. Os manifestos Release mantiveram a permissão de Internet restrita à variante de homologação.

## Limites deste piloto

A autenticação familiar reutiliza a sessão de homologação. A autenticação externa com PKCE e a recuperação da identidade para produção permanecem dependentes da configuração do provedor. O piloto cobre compromissos atribuídos e pagamentos à vista. Cartão pessoal parcelado, rateio, quitação pela interface administrativa e sincronização com Room ficam para incrementos seguintes. A recuperação do identificador de perfis locais adicionais após reinstalação está registrada no [guia de perfil pessoal](PERFIL_PESSOAL_ANDROID.md).
