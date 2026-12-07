
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class ConvitesSolicitacoesViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private int totalConvites = 3;
        private int convitesPendentes = 2;
        private int solicitacoesRecebidas = 2;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public int TotalConvites
        {
            get => totalConvites;
            set
            {
                totalConvites = value;
                OnPropertyChanged();
            }
        }

        public int ConvitesPendentes
        {
            get => convitesPendentes;
            set
            {
                convitesPendentes = value;
                OnPropertyChanged();
            }
        }

        public int SolicitacoesRecebidas
        {
            get => solicitacoesRecebidas;
            set
            {
                solicitacoesRecebidas = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand NovoConviteCommand { get; }
        public RelayCommand AtualizarSolicitacoesCommand { get; }

        public ConvitesSolicitacoesViewModel()
        {
            NovoConviteCommand =
                new RelayCommand(NovoConvite);

            AtualizarSolicitacoesCommand =
                new RelayCommand(AtualizarSolicitacoes);
        }

        private void NovoConvite()
        {
            Mensagem = "Envio de convite ainda não implementado.";
        }

        private void AtualizarSolicitacoes()
        {
            Mensagem = "Atualização das solicitações ainda não implementada.";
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
