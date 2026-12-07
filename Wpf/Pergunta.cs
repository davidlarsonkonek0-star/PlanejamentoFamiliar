using System.Windows;
using System.Windows.Controls;

namespace PlanejamentoFamiliar.Wpf;

/// <summary>Caixa simples para pedir um texto ao usuário.</summary>
public static class Pergunta
{
    public static string? Mostrar(Window dono, string titulo, string rotulo)
    {
        var campo = new TextBox { Margin = new Thickness(0, 6, 0, 14) };
        var ok = new Button { Content = "OK", IsDefault = true, MinWidth = 90, Style = (Style)Application.Current.FindResource("BotaoPrimario") };
        var cancelar = new Button { Content = "Cancelar", IsCancel = true, MinWidth = 90, Margin = new Thickness(0, 0, 8, 0) };
        var botoes = new StackPanel { Orientation = Orientation.Horizontal, HorizontalAlignment = HorizontalAlignment.Right };
        botoes.Children.Add(cancelar);
        botoes.Children.Add(ok);
        var painel = new StackPanel { Margin = new Thickness(20) };
        painel.Children.Add(new TextBlock { Text = rotulo, Foreground = (System.Windows.Media.Brush)Application.Current.FindResource("Ink") });
        painel.Children.Add(campo);
        painel.Children.Add(botoes);

        var janela = new Window
        {
            Title = titulo, Owner = dono, Content = painel, SizeToContent = SizeToContent.Height, Width = 380,
            ResizeMode = ResizeMode.NoResize, WindowStartupLocation = WindowStartupLocation.CenterOwner,
            Background = (System.Windows.Media.Brush)Application.Current.FindResource("Surface")
        };
        ok.Click += (_, _) => janela.DialogResult = true;
        janela.Loaded += (_, _) => campo.Focus();
        return janela.ShowDialog() == true ? campo.Text.Trim() : null;
    }
}
