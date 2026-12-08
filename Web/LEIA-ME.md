# Dashboard web

Telas do Luminous Wallet para o navegador, feitas com HTML, CSS e Bootstrap 5. O JavaScript só preencher as tabelas e desenhar os gráficos.

Fluxo: **Navegador → ApiNode (porta 8080, JWT) → ApiDotNet → PostgreSQL**.

## Como abrir

Com o Docker ligado (pasta `Docker`), a ApiNode já serve o dashboard:

http://localhost:8080/painel/

Também dá para abrir `index.html` direto do disco ou de outro servidor. Na tela de login, o campo "Endereço da API" aponta para a ApiNode (padrão `http://localhost:8080`).

## Telas

| Arquivo | Tela | Rotas da API |
| --- | --- | --- |
| `index.html` | Login e cadastro | `auth/login`, `auth/cadastros` |
| `inicio.html` | Resumo do mês e gráfico dos últimos 6 meses | `contas`, `caixa`, `relatorios`, `lancamentos` |
| `carteira.html` | Contas, lançamentos, transferências e categorias | `me/...` ou `familias/{id}/...` |
| `cartoes.html` | Cartões, faturas, compras, encargos e pagamentos | `me/cartoes`, `me/faturas` |
| `casa.html` | Caixa da família, compromissos e reembolsos | `familias/{id}/caixa`, `compromissos`, `pagamentos`, `reembolsos` |
| `planejamento.html` | Projeção e contas que se repetem (igual ao WPF) | `projecao`, `recorrencias` |
| `metas.html` | Metas e limites do mês (igual ao WPF) | `metas`, `orcamentos` |
| `relatorios.html` | Período atual x anterior, PDF e CSV | `relatorios`, `relatorios/exportacoes/pdf`, `me/lancamentos/exportacoes/csv` |
| `familia.html` | Membros, papéis, busca pública, sair e criar família | `familias`, `integrantes`, `descoberta`, `saida` |
| `convites.html` | Convites, código de entrada, pedidos de entrada | `convites`, `codigos-entrada`, `solicitacoes-entrada` |
| `perfil.html` | Cartão do perfil, informações pessoais e da conta, aparelhos (igual ao WPF) | `me`, `me/perfil`, `me/dispositivos` |

O seletor **Carteira** no menu troca entre a carteira **Pessoal** (rotas `/me/...`) e cada família (rotas `/familias/{id}/...`), como no app WPF.

## Arquivos

- `css/luminous.css`: cores dos temas claro e escuro aplicadas ao Bootstrap.
- `js/comum.js`: chamada à API com o token, dinheiro em centavos, avisos e menu lateral.
- `js/graficos.js`: gráficos com as cores do tema.
- `js/<tela>.js`: o que cada tela carrega e envia.

Bootstrap, Bootstrap Icons e Chart.js vêm do CDN jsDelivr.
