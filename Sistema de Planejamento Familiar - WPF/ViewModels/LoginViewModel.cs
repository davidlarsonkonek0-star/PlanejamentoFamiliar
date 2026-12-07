
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class LoginViewModel : INotifyPropertyChanged
    {
        private string email = string.Empty;
        private string senha = string.Empty;
        private string mensagem = string.Empty;

        public string Email
        {
            get => email;
            set
            {
                email = value;
                OnPropertyChanged();
            }
        }

        public string Senha
        {
            get => senha;
            set
            {
                senha = value;
                OnPropertyChanged();
            }
        }

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand EntrarCommand { get; }
        public RelayCommand RecuperarSenhaCommand { get; }
        public RelayCommand CriarContaCommand { get; }

        public LoginViewModel()
        {
            EntrarCommand = new RelayCommand(Entrar);
            RecuperarSenhaCommand = new RelayCommand(RecuperarSenha);
            CriarContaCommand = new RelayCommand(CriarConta);
        }

        private void Entrar()
        {
            if (string.IsNullOrWhiteSpace(Email) ||
                string.IsNullOrWhiteSpace(Senha))
            {
                Mensagem = "Informe seu e-mail e sua senha.";
                return;
            }

            Mensagem = "Autenticação ainda não implementada.";
        }

        private void RecuperarSenha()
        {
            Mensagem = "Recuperação de senha ainda não implementada.";
        }

        private void CriarConta()
        {
            Mensagem = "Navegação para cadastro ainda não implementada.";
        }

        public event PropertyChangedEventHandler PropertyChanged;

        protected void OnPropertyChanged(
            [CallerMemberName] string propriedade = null)
        {
            PropertyChanged?.Invoke(
                this,
                new PropertyChangedEventArgs(propriedade));
        }
    }
}
