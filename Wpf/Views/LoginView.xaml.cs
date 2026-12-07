
using System.Windows;
using System.Windows.Controls;
using PlanejamentoFamiliar.Wpf.ViewModels;

namespace PlanejamentoFamiliar.Wpf.Views
{
    public partial class LoginView : UserControl
    {
        public LoginView()
        {
            InitializeComponent();
        }

        private void SenhaPasswordBox_PasswordChanged(
            object sender,
            RoutedEventArgs e)
        {
            if (DataContext is LoginViewModel viewModel)
            {
                viewModel.Senha = SenhaPasswordBox.Password;
            }
        }
    }
}
