
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class CadastroViewModel : INotifyPropertyChanged
    {
        private string nome = string.Empty;
        private string email = string.Empty;
        private string senha = string.Empty;
        private string confirmarSenha = string.Empty;
        private string mensagem = string.Empty;

        public string Nome
        {
            get => nome;
            set
            {
                nome = value;
                OnPropertyChanged();
            }
        }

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

        public string ConfirmarSenha
        {
            get => confirmarSenha;
            set
            {
                confirmarSenha = value;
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

        public RelayCommand CadastrarCommand { get; }
        public RelayCommand VoltarLoginCommand { get; }

        public CadastroViewModel()
        {
            CadastrarCommand = new RelayCommand(Cadastrar);
            VoltarLoginCommand = new RelayCommand(VoltarLogin);
        }

        private void Cadastrar()
        {
            if (string.IsNullOrWhiteSpace(Nome) ||
                string.IsNullOrWhiteSpace(Email) ||
                string.IsNullOrWhiteSpace(Senha) ||
                string.IsNullOrWhiteSpace(ConfirmarSenha))
            {
                Mensagem = "Preencha todos os campos.";
                return;
            }

            if (Senha != ConfirmarSenha)
            {
                Mensagem = "As senhas não coincidem.";
                return;
            }

            Mensagem = "Dados validados! Cadastro ainda não implementado.";
        }

        private void VoltarLogin()
        {
            Mensagem = "Navegação para login ainda não implementada.";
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
