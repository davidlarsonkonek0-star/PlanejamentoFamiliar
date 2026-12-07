
using System.Windows;
using System.Windows.Controls;
using Sistema_de_Planejamento_Familiar___WPF.ViewModels;

namespace Sistema_de_Planejamento_Familiar___WPF.Views
{
    public partial class CadastroView : UserControl
    {
        public CadastroView()
        {
            InitializeComponent();
        }

        private void SenhaPasswordBox_PasswordChanged(
            object sender,
            RoutedEventArgs e)
        {
            if (DataContext is CadastroViewModel viewModel)
            {
                viewModel.Senha = SenhaPasswordBox.Password;
            }
        }

        private void ConfirmarSenhaPasswordBox_PasswordChanged(
            object sender,
            RoutedEventArgs e)
        {
            if (DataContext is CadastroViewModel viewModel)
            {
                viewModel.ConfirmarSenha =
                    ConfirmarSenhaPasswordBox.Password;
            }
        }
    }
}
