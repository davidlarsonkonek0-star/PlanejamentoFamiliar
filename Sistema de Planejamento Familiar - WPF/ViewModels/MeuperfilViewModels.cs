
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class MeuPerfilViewModel : INotifyPropertyChanged
    {
        private string nome = "Usuário Exemplo";
        private string email = "usuario@email.com";
        private string telefone = "(00) 00000-0000";

        private string senhaAtual = string.Empty;
        private string novaSenha = string.Empty;
        private string confirmarNovaSenha = string.Empty;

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

        public string Telefone
        {
            get => telefone;
            set
            {
                telefone = value;
                OnPropertyChanged();
            }
        }

        public string SenhaAtual
        {
            get => senhaAtual;
            set
            {
                senhaAtual = value;
                OnPropertyChanged();
            }
        }

        public string NovaSenha
        {
            get => novaSenha;
            set
            {
                novaSenha = value;
                OnPropertyChanged();
            }
        }

        public string ConfirmarNovaSenha
        {
            get => confirmarNovaSenha;
            set
            {
                confirmarNovaSenha = value;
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

        public string IdentificadorUsuario => "USR-00001";
        public string DataCadastro => "05/12/2026";
        public string StatusConta => "Ativa";

        public RelayCommand SalvarAlteracoesCommand { get; }
        public RelayCommand AlterarSenhaCommand { get; }
        public RelayCommand AlterarFotoCommand { get; }

        public MeuPerfilViewModel()
        {
            SalvarAlteracoesCommand =
                new RelayCommand(SalvarAlteracoes);

            AlterarSenhaCommand =
                new RelayCommand(AlterarSenha);

            AlterarFotoCommand =
                new RelayCommand(AlterarFoto);
        }

        private void SalvarAlteracoes()
        {
            if (string.IsNullOrWhiteSpace(Nome) ||
                string.IsNullOrWhiteSpace(Email))
            {
                Mensagem = "Preencha o nome e o e-mail.";
                return;
            }

            Mensagem = "Alterações do perfil ainda não foram salvas no banco de dados.";
        }

        private void AlterarSenha()
        {
            if (string.IsNullOrWhiteSpace(SenhaAtual) ||
                string.IsNullOrWhiteSpace(NovaSenha) ||
                string.IsNullOrWhiteSpace(ConfirmarNovaSenha))
            {
                Mensagem = "Preencha todos os campos de senha.";
                return;
            }

            if (NovaSenha != ConfirmarNovaSenha)
            {
                Mensagem = "A nova senha e a confirmação não coincidem.";
                return;
            }

            Mensagem = "A alteração de senha ainda não foi integrada ao sistema de autenticação.";
        }

        private void AlterarFoto()
        {
            Mensagem = "Alteração de foto ainda não implementada.";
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
