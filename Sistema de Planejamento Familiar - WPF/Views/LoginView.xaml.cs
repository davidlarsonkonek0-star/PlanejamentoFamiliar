
using System.Windows;
using System.Windows.Controls;
using Sistema_de_Planejamento_Familiar___WPF.ViewModels;

namespace Sistema_de_Planejamento_Familiar___WPF.Views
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
