using System.Windows.Controls;

namespace PlanejamentoFamiliar.Wpf.Views;

/// <summary>Só a parte visual. O LancamentosViewModel chega pelo DataContext (DataTemplate da MainWindow).</summary>
public partial class LancamentosView : UserControl
{
    public LancamentosView() => InitializeComponent();
}
