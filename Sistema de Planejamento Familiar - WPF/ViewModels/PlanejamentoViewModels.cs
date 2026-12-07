
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class PlanejamentoViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private decimal receitasPrevistas = 5000.00m;
        private decimal despesasPrevistas = 3200.00m;
        private decimal saldoProjetado = 1800.00m;

        private double progressoAlimentacao = 75;
        private double progressoMoradia = 90;
        private double progressoTransporte = 40;

        private double progressoReserva = 60;
        private double progressoViagem = 35;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public decimal ReceitasPrevistas
        {
            get => receitasPrevistas;
            set
            {
                receitasPrevistas = value;
                OnPropertyChanged();
            }
        }

        public decimal DespesasPrevistas
        {
            get => despesasPrevistas;
            set
            {
                despesasPrevistas = value;
                OnPropertyChanged();
            }
        }

        public decimal SaldoProjetado
        {
            get => saldoProjetado;
            set
            {
                saldoProjetado = value;
                OnPropertyChanged();
            }
        }

        public double ProgressoAlimentacao
        {
            get => progressoAlimentacao;
            set
            {
                progressoAlimentacao = value;
                OnPropertyChanged();
            }
        }

        public double ProgressoMoradia
        {
            get => progressoMoradia;
            set
            {
                progressoMoradia = value;
                OnPropertyChanged();
            }
        }

        public double ProgressoTransporte
        {
            get => progressoTransporte;
            set
            {
                progressoTransporte = value;
                OnPropertyChanged();
            }
        }

        public double ProgressoReserva
        {
            get => progressoReserva;
            set
            {
                progressoReserva = value;
                OnPropertyChanged();
            }
        }

        public double ProgressoViagem
        {
            get => progressoViagem;
            set
            {
                progressoViagem = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCategoriasCommand { get; }
        public RelayCommand AbrirCartoesCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }

        public PlanejamentoViewModel()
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

            AbrirFamiliaCommand =
                new RelayCommand(() => Navegar("Família"));

            AbrirRelatoriosCommand =
                new RelayCommand(() => Navegar("Relatórios"));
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
