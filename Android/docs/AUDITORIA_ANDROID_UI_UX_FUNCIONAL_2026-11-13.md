# Auditoria de interface e funcionalidade do Luminous Wallet

**13/11/2026 · Android 0.5-piloto · revisão de referência `8edaf7a` com os ajustes locais de compatibilidade e rolagem usados no APK de homologação.**

Na versão auditada, a aba **Família** mostrava uma dívida fictícia como se fosse real e sinalizava o registro de uma quitação sem gravar a operação. Em telas estreitas, os controles de **Movimento** dificultavam a leitura e a descoberta de funções. A seção **Correções aplicadas** registra os ajustes feitos após essa observação.

## Escopo e método

Inspeção do APK de homologação em emulador Android 15, com perfil fictício e base nova. A navegação foi observada nas abas **Início**, **Movimento**, **Família**, **Planejar** e **Perfil**. A tela estreita foi simulada a 320 dp com fonte de 130%. A análise comparou o comportamento visível com o código, os guias do piloto e a cobertura dos testes. A atividade remota bloqueia captura de tela, por isso o redirecionamento para o login foi registrado pela árvore de interface.

**P0** sinaliza erro que compromete a confiança em um dado ou registro financeiro. **P1** sinaliza perda de clareza ou dificuldade em uma tarefa importante. **P2** sinaliza inconsistência ou atrito secundário.

## Achados e critérios de aceite

| ID | Prioridade | Evidência e impacto | Critério para corrigir |
|---|---|---|---|
| AND-01 | **P0** | **Acertar Contas** exibiu saldo devedor de **R$ 150,00** em um perfil sem vínculo. A ação **Registrar Pagamento PIX** fechou o diálogo. O código usa um credor e um valor fixos e, ao confirmar, só exibe um aviso de solicitação registrada. O usuário pode acreditar que existe uma dívida ou que o acerto foi enviado. [Diálogo observado](evidencias-auditoria-android/acerto.png) · [Tratamento no Android](../app/src/main/java/br/com/luminous/wallet/ui/fragment/FamiliaFragment.kt#L57) | Ocultar a ação enquanto faltar o fluxo real. Quando disponível, abrir a partir de uma obrigação autorizada, informar que o PIX ocorreu fora do app, enviar a operação e mostrar o estado retornado pelo servidor. Testar perfil sem vínculo, perda de rede e reenvio. |
| AND-02 | **P1** | **Família** mostra um cartão sem valores antes de existir uma família ativa. **Gasto Coletivo** abriu a tela **Família na homologação**, com formulário de login. O botão tem o mesmo destino de **Minhas famílias e pedidos**, sem abrir um formulário de gasto. [Aba Família](evidencias-auditoria-android/familia.png) · [Destino da ação](../app/src/main/java/br/com/luminous/wallet/ui/fragment/FamiliaFragment.kt#L52) | Exibir um estado de entrada para quem está desconectado ou sem vínculo. Identificar a família ativa e mostrar os valores somente após consulta autorizada. Oferecer a ação de gasto quando ela puder abrir o fluxo correspondente. |
| AND-03 | **P1** | Em **Movimento**, os filtros já aparecem truncados na largura padrão. Em 320 dp com fonte a 130%, **Lançamentos** quebra deixando o último “s” sozinho e os dois filtros ficam como **Toda…**. **Recorrências** exige rolagem horizontal e pode passar despercebida. [Largura padrão](evidencias-auditoria-android/movimento.png) · [Tela estreita](evidencias-auditoria-android/movimento-estreito.png) | Reorganizar cabeçalho, filtros e atalhos conforme a largura. Verificar que os rótulos e estados selecionados ficam distinguíveis, que os atalhos são descobertos e que as ações ficam acessíveis com fonte ampliada e TalkBack. |
| AND-04 | **P1** | Em **Perfil**, na tela estreita, a marca, a versão e as preferências ocupam a primeira tela. Editar perfil, trocar perfil e configurar a digital ficam abaixo da dobra. O nome da aba sugere que esses controles serão o primeiro destino. [Tela Perfil](evidencias-auditoria-android/perfil-estreito.png) · [Ordem dos controles](../app/src/main/res/layout/fragment_mais.xml#L204) | Colocar a identidade ativa e os controles de perfil e acesso no início. Manter preferências e orientações do piloto em seções próprias. |
| AND-05 | **P2** | No primeiro acesso, o cartão inicial orienta o usuário a procurar categorias em **Mais**. A navegação atual chama a aba de **Perfil**. [Primeiro acesso](evidencias-auditoria-android/inicio.png) · [Texto da orientação](../app/src/main/res/values/strings.xml#L35) | Usar o caminho visível **Perfil → Gerenciar categorias** e verificar os demais textos de orientação depois de renomear uma aba. |

## Cobertura funcional da versão auditada

- Os 60 testes unitários passaram em cada variante de depuração. O Android Lint registrou zero erros e 250 avisos na variante de homologação, principalmente sobre texto definido diretamente no código e nos layouts.
- Na rodada instrumentada local, 42 de 43 testes passaram. O teste de navegação para **Família** e **Cartões** expirou enquanto aguardava o estado inicial da carteira. Na reexecução isolada, passou. A causa da ocorrência na suíte completa permanece por confirmar.
- A suíte de tela existente cobre primeiro acesso, PIN e isolamento entre perfis, lançamento rápido e edição, persistência de rascunho, pagamento de fatura, parcelamento, validações, CSV e navegação com teclado e fonte ampliada. A auditoria observou o primeiro acesso, a criação e reabertura do perfil com PIN e a navegação com base vazia.
- A abertura do painel familiar, a busca, os pedidos, a saída e o reenvio têm cobertura em testes de homologação anteriores. A interface atual inclui ações domésticas cuja disponibilidade precisa seguir os vínculos, as permissões e o estado do servidor. [Guia de família](FAMILIA_E_DESPESAS_DA_CASA.md)
- A leitura de QR pela câmera física, a navegação integral com TalkBack e o aceite do fluxo remoto ponta a ponta na revisão auditada permanecem pendentes. A restauração de um perfil adicional após reinstalação já consta como pendência do produto. [Guia de perfil](PERFIL_PESSOAL_ANDROID.md)

## Correções aplicadas

- **AND-01 e AND-02.** A aba **Família** abre com os atalhos de acesso, busca e convite. A dívida de demonstração e os atalhos de acerto e gasto coletivo foram retirados. O painel informa quando não há vínculos, identifica a família aberta e exibe os totais do **Caixa da Casa** após resposta autorizada da API. Os pagamentos domésticos existentes continuam disponíveis a partir dos compromissos autorizados.
- **AND-03.** Em **Movimento**, os atalhos quebram em linhas. Os filtros de conta e categoria ocupam a largura disponível e aceitam rótulos com mais de uma linha.
- **AND-04.** A identidade ativa, a edição do perfil, a digital e a troca de perfil ficam no início da aba **Perfil**.
- **AND-05.** O primeiro acesso e o guia do piloto usam o caminho **Perfil → Gerenciar categorias**.

## Verificação das correções

- O modo local passou nos 43 testes instrumentados. As variantes de depuração passaram em 60 testes unitários cada. O Android Lint apresentou zero erros, com 207 avisos no modo local e 220 na homologação.
- Em 320 dp com fonte a 130%, os atalhos e os filtros de **Movimento** apareceram por inteiro após rolar a tela. A edição, a digital e a troca de perfil ficaram visíveis no início de **Perfil**. [Atalhos em tema claro](evidencias-auditoria-android/corrigido-movimento-320.png) · [Filtros em tema escuro](evidencias-auditoria-android/corrigido-filtros-320-escuro.png) · [Perfil](evidencias-auditoria-android/corrigido-perfil-320.png)
- Três cenários passaram com dados fictícios e a API de homologação descartável. O app mostrou o pedido pendente, refletiu aprovação e recusa e permitiu sair do vínculo aprovado. O integrante ficou sem acesso aos totais do caixa. O responsável consultou o caixa e gerou um QR que decodificou para o código exibido. Uma conta sem vínculo viu o estado vazio e abriu o formulário de convite após entrar. A leitura do QR com a câmera física e a navegação com TalkBack permanecem pendentes.
- O APK de homologação foi assinado para a API HTTPS do piloto na rede local. O celular conectado rejeitou a instalação por USB enquanto estava bloqueado.
