using System.Windows;
using System.Windows.Threading;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf;

public partial class App : Application
{
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        AplicarTema(Sessao.Config.TemaEscuro, Sessao.Config.AltoContraste);
        DispatcherUnhandledException += Erro;
    }

    public static void AplicarTema(bool escuro, bool altoContraste = false)
    {
        var tema = altoContraste ? "Themes/Contraste.xaml" : escuro ? "Themes/Escuro.xaml" : "Themes/Claro.xaml";
        Current.Resources.MergedDictionaries[0] = new ResourceDictionary { Source = new Uri($"/LuminousWallet;component/{tema}", UriKind.Relative) };
    }

    private static void Erro(object sender, DispatcherUnhandledExceptionEventArgs e)
    {
        MessageBox.Show(e.Exception.Message, "Luminous Wallet", MessageBoxButton.OK, MessageBoxImage.Error);
        e.Handled = true;
    }
}
