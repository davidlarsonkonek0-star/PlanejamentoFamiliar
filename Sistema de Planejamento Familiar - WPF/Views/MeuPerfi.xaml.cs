using System.Windows;
using System.Windows.Controls;
using Sistema_de_Planejamento_Familiar___WPF.ViewModels;

namespace Sistema_de_Planejamento_Familiar___WPF.Views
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
