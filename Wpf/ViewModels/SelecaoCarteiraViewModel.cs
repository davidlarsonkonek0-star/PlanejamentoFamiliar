
using System.ComponentModel;
using System.Runtime.CompilerServices;
using PlanejamentoFamiliar.Wpf.Commands;

namespace PlanejamentoFamiliar.Wpf.ViewModels
{
    public class SelecaoCarteiraViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AcessarCarteiraPessoalCommand { get; }
        public RelayCommand AcessarCarteiraFamiliarCommand { get; }
        public RelayCommand NovaCarteiraCommand { get; }

        public SelecaoCarteiraViewModel()
        {
            AcessarCarteiraPessoalCommand =
                new RelayCommand(AcessarCarteiraPessoal);

            AcessarCarteiraFamiliarCommand =
                new RelayCommand(AcessarCarteiraFamiliar);

            NovaCarteiraCommand =
                new RelayCommand(CriarNovaCarteira);
        }

        private void AcessarCarteiraPessoal()
        {
            Mensagem = "Acesso à carteira pessoal ainda não implementado.";
        }

        private void AcessarCarteiraFamiliar()
        {
            Mensagem = "Acesso à carteira familiar ainda não implementado.";
        }

        private void CriarNovaCarteira()
        {
            Mensagem = "Criação de nova carteira ainda não implementada.";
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
