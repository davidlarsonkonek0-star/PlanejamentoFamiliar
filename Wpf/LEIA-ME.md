# Luminous Wallet (Desktop WPF)

App de Windows em WPF (.NET 10), no padrão MVVM.

## Rodar

1. Suba a API: na pasta `Docker`, `docker compose up -d`. Teste em http://localhost:8080/api/saude.
2. Na pasta `Wpf`:

```powershell
dotnet run --project Wpf.csproj
```

Na tela de login, crie uma conta ou entre. O endereço da API pode ser trocado no login ou em Configurações.

## Como o código está organizado (MVVM)

| Pasta | O que tem |
| --- | --- |
| `Views/` | Só a parte visual (XAML). Cada tela recebe o seu ViewModel pelo `DataContext`. |
| `ViewModels/` | A lógica de cada tela: campos, listas e comandos (`AsyncRelayCommand`). Nenhum acesso a controles da tela. |
| `Api/` | `ApiClient` (HTTP + JWT), `Sessao` (usuário e carteira atual), `Configuracao` e os modelos que vêm da API: `Modelos.cs` (base), `ModelosCasa.cs` (Trabalho A) e `ModelosPlanejamento.cs` (Trabalho B). |
| `Commands/` | `RelayCommand` e `AsyncRelayCommand` (o botão fica travado enquanto a API responde). |
| `Themes/` | Cores dos temas Claro, Escuro e Alto contraste, e os estilos (`Estilos.xaml`). |
| `Models/`, `Repositories/`, `Services/` | Modelo de domínio do Trabalho A (classes, regras e interfaces de repositório) feito pelo David. |
| `MainWindow` | Login, menu lateral e a troca de carteira (Pessoal ou uma família). O `DataTemplate` liga cada ViewModel à sua tela. |

## O que cada um fez (seguindo o documento de requisitos v2.2)

O menu do app segue a mesma divisão: **BASE** (base comum), **CASA** (Trabalho A) e **PLANEJAMENTO** (Trabalho B).

### Base comum

| Requisito | Tela | Arquivos |
| --- | --- | --- |
| RF-05 Contas | Contas | `ContasViewModel`, `ContasView` |
| RF-06, RF-07 Lançamentos: registrar, buscar, corrigir e excluir | Lançamentos | `LancamentosViewModel`, `LancamentosView` |
| RF-08 Transferência com taxa e prévia do débito | Transferências | `TransferenciasViewModel`, `Transferencias` |
| RF-30 Categorias | Categorias | `CategoriaViewsModels`, `Categorias` |
| RF-25 Contraste, fonte ampliável e teclado | Configurações | `ConfiguracoesViewModels`, `Configuracoes`, `Themes/Contraste.xaml` |
| RF-26 Áreas de navegação | Menu lateral | `MainViewModel`, `MainWindow` |
| Visão geral | Início | `InicioViewModel`, `InicioView` |

### Trabalho A: pessoas, Casa e governança (David)

| Requisito | Tela | Arquivos |
| --- | --- | --- |
| RF-01, RF-02 Famílias, papéis, descoberta, código, saída e sucessão | Família | `FamiliaViewsModels`, `Familia` |
| RF-01 Convites e pedidos de entrada | Convites e pedidos | `ConviteSolicitacoesViewModels`, `ConvitesSolicitacoes` |
| RF-04 Concessões de leitura/edição por conta | Permissões | `MembrosPermissosViewsModels`, `MembrosPermissoes` |
| RF-09, RF-10, RF-28 Gasto da Casa com conta pessoal, divisão e reembolso | Gastos e reembolsos | `GastosCasaViewModel`, `GastosCasa` |
| RF-14 (uso na Casa) Obrigações da Casa | Compromissos da Casa | `CompromissosViewModel`, `CompromissosView` |
| RF-22 Comentários no lançamento | Lançamentos (detalhe) | `LancamentosViewModel` |
| RF-27 Histórico de mudanças | Histórico | `HistoricoAuditoriaViewModels`, `HistoricoAuditoria` |
| RF-29 Sessões e dispositivos | Meu perfil | `MeuperfilViewModels`, `MeuPerfi` |
| Modelo de domínio | — | `Models/`, `Repositories/Interfaces/`, `Services/` |

### Trabalho B: cartões e planejamento (Diosnei)

| Requisito | Tela | Arquivos |
| --- | --- | --- |
| RF-11, RF-12, RF-13 Cartões, faturas, pagamentos, encargos e parcelas | Cartões e faturas | `CartoesFaturasViewsModels`, `CartoesFaturas` |
| RF-14 Compromissos, quitação parcial e cancelamento com motivo | Compromissos da Casa | `CompromissosViewModel` |
| RF-15, RF-18 Recorrências e projeção 30/60/90 com saldo seguro | Planejamento | `PlanejamentoViewModels`, `Planejamento` |
| RF-16, RF-17 Metas, aportes e orçamento por categoria | Metas e orçamentos | `MetasViewModel`, `MetasView` |
| RF-19, RF-20, RF-21 Análise, PDF, CSV e backup criptografado | Relatórios e dados | `RelatoriosViewsModels`, `Relatorios` |
| Base MVVM, API e temas | — | `Api/`, `Commands/`, `ViewModelBase`, `Themes/`, `MainWindow` |

### Ainda falta

- RF-03: perfis locais com senha e digital (hoje o acesso é pelo login da API).
- RF-23: fila offline e resolução de conflitos.
- RF-12/RF-13: estorno de item de fatura e edição das parcelas futuras (a API já tem as rotas).
