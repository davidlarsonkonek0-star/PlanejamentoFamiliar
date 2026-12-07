using System.Windows;
using System.Windows.Controls;

namespace PlanejamentoFamiliar.Wpf;

/// <summary>
/// Só a parte visual. Tudo (login, menu, carteira, tema) fica no MainViewModel,
/// que é criado no próprio XAML (Window.DataContext).
/// </summary>
public partial class MainWindow : Window
{
    public MainWindow()
    {
        InitializeComponent();
        // Detalhe só de tela: começa com o cursor no campo certo.
        // Mantém a página aberta visível no menu (ele rola quando a janela é baixa).
        MenuLateral.SelectionChanged += (_, _) => { if (MenuLateral.SelectedItem is { } item) MenuLateral.ScrollIntoView(item); };
        Loaded += (_, _) => (string.IsNullOrEmpty(CampoEmail.Text) ? (Control)CampoEmail : CampoSenha).Focus();
    }
}
