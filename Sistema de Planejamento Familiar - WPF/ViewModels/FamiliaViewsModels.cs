
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class FamiliaViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private string nomeFamilia = "Família Silva";
        private string nomeCarteira = "Carteira Familiar";
        private string responsavel = "Administrador da família";

        private int membrosAtivos = 4;
        private decimal saldoCompartilhado = 6250.00m;
        private decimal despesasMes = 2180.00m;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public string NomeFamilia
        {
            get => nomeFamilia;
            set
            {
                nomeFamilia = value;
                OnPropertyChanged();
            }
        }

        public string NomeCarteira
        {
            get => nomeCarteira;
            set
            {
                nomeCarteira = value;
                OnPropertyChanged();
            }
        }

        public string Responsavel
        {
            get => responsavel;
            set
            {
                responsavel = value;
                OnPropertyChanged();
            }
        }

        public int MembrosAtivos
        {
            get => membrosAtivos;
            set
            {
                membrosAtivos = value;
                OnPropertyChanged();
            }
        }

        public decimal SaldoCompartilhado
        {
            get => saldoCompartilhado;
            set
            {
                saldoCompartilhado = value;
                OnPropertyChanged();
            }
        }

        public decimal DespesasMes
        {
            get => despesasMes;
            set
            {
                despesasMes = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand GerenciarMembrosCommand { get; }
        public RelayCommand GerenciarPermissoesCommand { get; }
        public RelayCommand ConvidarCommand { get; }

        public FamiliaViewModel()
        {
            GerenciarMembrosCommand =
                new RelayCommand(GerenciarMembros);

            GerenciarPermissoesCommand =
                new RelayCommand(GerenciarPermissoes);

            ConvidarCommand =
                new RelayCommand(Convidar);
        }

        private void GerenciarMembros()
        {
            Mensagem = "Gerenciamento de membros ainda não implementado.";
        }

        private void GerenciarPermissoes()
        {
            Mensagem = "Gerenciamento de permissões ainda não implementado.";
        }

        private void Convidar()
        {
            Mensagem = "Envio de convites ainda não implementado.";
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
