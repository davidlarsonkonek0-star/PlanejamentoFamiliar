
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class CartoesFaturasViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private int totalCartoes = 3;
        private decimal limiteTotal = 8000.00m;
        private decimal limiteDisponivel = 5450.00m;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public int TotalCartoes
        {
            get => totalCartoes;
            set
            {
                totalCartoes = value;
                OnPropertyChanged();
            }
        }

        public decimal LimiteTotal
        {
            get => limiteTotal;
            set
            {
                limiteTotal = value;
                OnPropertyChanged();
            }
        }

        public decimal LimiteDisponivel
        {
            get => limiteDisponivel;
            set
            {
                limiteDisponivel = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand NovoCartaoCommand { get; }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCategoriasCommand { get; }
        public RelayCommand AbrirPlanejamentoCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }

        public CartoesFaturasViewModel()
        {
            NovoCartaoCommand =
                new RelayCommand(NovoCartao);

            AbrirDashboardCommand =
                new RelayCommand(() => Navegar("Dashboard"));

            AbrirLancamentosCommand =
                new RelayCommand(() => Navegar("Lançamentos"));

            AbrirContasCommand =
                new RelayCommand(() => Navegar("Contas"));

            AbrirCategoriasCommand =
                new RelayCommand(() => Navegar("Categorias"));

            AbrirPlanejamentoCommand =
                new RelayCommand(() => Navegar("Planejamento"));

            AbrirFamiliaCommand =
                new RelayCommand(() => Navegar("Família"));

            AbrirRelatoriosCommand =
                new RelayCommand(() => Navegar("Relatórios"));
        }

        private void NovoCartao()
        {
            Mensagem = "Cadastro de novo cartão ainda não implementado.";
        }

        private void Navegar(string tela)
        {
            Mensagem = "Navegação para " + tela +
                       " ainda não implementada.";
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
