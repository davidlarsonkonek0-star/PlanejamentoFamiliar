
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class DashboardViewModel : INotifyPropertyChanged
    {
        private string nomeCarteira = "Minha carteira";
        private string mensagem = string.Empty;

        private decimal saldoTotal = 5250.00m;
        private decimal totalReceitas = 7500.00m;
        private decimal totalDespesas = 2250.00m;

        public string NomeCarteira
        {
            get => nomeCarteira;
            set
            {
                nomeCarteira = value;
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

        public decimal SaldoTotal
        {
            get => saldoTotal;
            set
            {
                saldoTotal = value;
                OnPropertyChanged();
            }
        }

        public decimal TotalReceitas
        {
            get => totalReceitas;
            set
            {
                totalReceitas = value;
                OnPropertyChanged();
            }
        }

        public decimal TotalDespesas
        {
            get => totalDespesas;
            set
            {
                totalDespesas = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCategoriasCommand { get; }
        public RelayCommand AbrirCartoesCommand { get; }
        public RelayCommand AbrirPlanejamentoCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }
        public RelayCommand AbrirConfiguracoesCommand { get; }

        public DashboardViewModel()
        {
            AbrirDashboardCommand =
                new RelayCommand(() => Navegar("Dashboard"));

            AbrirLancamentosCommand =
                new RelayCommand(() => Navegar("Lançamentos"));

            AbrirContasCommand =
                new RelayCommand(() => Navegar("Contas"));

            AbrirCategoriasCommand =
                new RelayCommand(() => Navegar("Categorias"));

            AbrirCartoesCommand =
                new RelayCommand(() => Navegar("Cartões e faturas"));

            AbrirPlanejamentoCommand =
                new RelayCommand(() => Navegar("Planejamento"));

            AbrirFamiliaCommand =
                new RelayCommand(() => Navegar("Família"));

            AbrirRelatoriosCommand =
                new RelayCommand(() => Navegar("Relatórios"));

            AbrirConfiguracoesCommand =
                new RelayCommand(() => Navegar("Configurações"));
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
