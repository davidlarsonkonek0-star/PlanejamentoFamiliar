# Validação das telas do Luminous Wallet

Revisão das telas do Android 0.5-piloto e dos fluxos de conta, família e operação financeira. Os itens dependentes de dados, conexão ou permissão são avaliados no estado em que devem aparecer.

| Tela | Ações e componentes conferidos na implementação | Evidência de execução ou verificação pendente |
| --- | --- | --- |
| Primeiro acesso e seleção de perfil | Criar conta, entrar com conta existente ou usar só o aparelho. Nome, apelido, foto, PIN e confirmação. Troca de perfil com credencial individual. | Cadastro instrumentado na homologação. Criação local e isolamento na suíte local. |
| Desbloqueio e recuperação | PIN, digital quando habilitada, senha da conta vinculada, **Esqueci meu PIN**, novo PIN e confirmação. Informação sobre redefinição de senha online. | Recuperação de PIN com senha incorreta e correta em teste instrumentado. Digital física e recuperação da senha online pendentes. |
| Início | Estado de primeira conta, abertura do cadastro, saldo e resumo, lançamento rápido e acesso à lista completa. | Cenários locais de primeira conta e lançamento rápido. |
| Movimento | Navegação mensal, busca, filtros por tipo, conta e categoria, limpeza de filtros, ações de lançamento, compromissos, recorrências, lixeira e cartões. | Edição, busca, comentário, validação e formulário de lançamento na suíte local. Revisão visual de atalhos e filtros em 320 dp na auditoria de interface. |
| Cartões e faturas | Cadastro e edição, compra parcelada, previsão por vencimento, detalhes e pagamento de fatura, retorno a Movimento e estado vazio. | Cenários locais de vencimento e pagamento parcial seguido de quitação. |
| Planejar | Criar orçamento, copiar mês anterior, nova meta, edição, registro de aporte e indicadores de progresso. O percentual visível em Planejar e no resumo de Início passou a arredondar para o inteiro mais próximo. | Componentes e ações revisados no código. Validação instrumentada de prazo inválido. A cópia de orçamento e a edição de meta ainda precisam de teste manual com dados preenchidos. |
| Família | Lista, busca, pedido direto, código ou QR, estados de decisão, múltiplos vínculos, seleção ativa, saída e caixa por papel. | Reconexão do atalho de código em teste instrumentado. QR com câmera e navegação por TalkBack pendentes. |
| Pagamento da Casa | Família e compromisso identificados, conta pessoal, valor, classificação, confirmação, retorno do servidor e reenvio explícito. | Componentes e validações revisados no código. Rodada física de pagamento e reenvio pendente nesta versão. |
| Perfil | Edição, foto, PIN, digital, troca e vínculo de conta, consulta do perfil da API. Também contém cadastros, saldo, relatórios, CSV, backup, preferências e diário. | Testes de PIN, foto, categorias, CSV e diário. Atualização de nome, apelido e foto, remoção da foto e conflito de revisão conferidos com a API. |
| Homologação de lançamentos | Teste HTTPS, conta vinculada, saldo, registro, estados de envio e reenvio idempotente. | Reenvio e isolamento têm cenário instrumentado. A conexão usa a configuração da variante de homologação. |

## Dependências fora do Android

- **API** — publicar a recuperação da senha da conta Luminous. O Android já usa o contrato de perfil compartilhado publicado e informa que o reset de senha está indisponível.
- **Painel web** — usar `GET/PUT /api/v1/me/perfil` e testar edição nos dois sentidos com a mesma identidade. Uma sessão independente contra a API permite verificar os dados enquanto o painel incorpora a edição.

## Resultado da execução

- As variantes local e de homologação passaram em 60 testes unitários cada.
- O cenário instrumentado com a API descartável confirmou cadastro, leitura e edição compartilhadas, foto e remoção, conflito de revisão, redefinição de PIN e retomada do convite após revogar a sessão.
- Na rodada local em português, 42 de 43 testes passaram. O teste de troca de PIN falhou ao aguardar a abertura da aba **Perfil** e passou na reexecução isolada.
