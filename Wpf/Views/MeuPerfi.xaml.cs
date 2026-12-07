using System.Windows;
using System.Windows.Controls;
using PlanejamentoFamiliar.Wpf.ViewModels;

namespace PlanejamentoFamiliar.Wpf.Views
{
    public partial class MeuPerfilView : UserControl
    {
        public MeuPerfilView()
        {
            InitializeComponent();
        }

        private void SenhaAtualPasswordBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is MeuPerfilViewModel viewModel)
                viewModel.SenhaAtual = SenhaAtualPasswordBox.Password;
        }

        private void NovaSenhaPasswordBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is MeuPerfilViewModel viewModel)
                viewModel.NovaSenha = NovaSenhaPasswordBox.Password;
        }

        private void ConfirmarNovaSenhaPasswordBox_PasswordChanged(object sender, RoutedEventArgs e)
        {
            if (DataContext is MeuPerfilViewModel viewModel)
                viewModel.ConfirmarNovaSenha = ConfirmarNovaSenhaPasswordBox.Password;
        }
    }
}
