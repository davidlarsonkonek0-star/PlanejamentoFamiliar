
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class LancamentosViewModel : INotifyPropertyChanged
    {
        private string pesquisa = string.Empty;
        private string tipoSelecionado = "Todos os tipos";
        private string categoriaSelecionada = "Todas as categorias";
        private string mensagem = string.Empty;

        private decimal totalReceitas = 7500.00m;
        private decimal totalDespesas = 2250.00m;
        private decimal saldoPeriodo = 5250.00m;

        public string Pesquisa
        {
            get => pesquisa;
            set
            {
                pesquisa = value;
                OnPropertyChanged();
            }
        }

        public string TipoSelecionado
        {
            get => tipoSelecionado;
            set
            {
                tipoSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string CategoriaSelecionada
        {
            get => categoriaSelecionada;
            set
            {
                categoriaSelecionada = value;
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

        public decimal SaldoPeriodo
        {
            get => saldoPeriodo;
            set
            {
                saldoPeriodo = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand NovoLancamentoCommand { get; }
        public RelayCommand FiltrarCommand { get; }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCategoriasCommand { get; }
        public RelayCommand AbrirCartoesCommand { get; }
        public RelayCommand AbrirPlanejamentoCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }
        public RelayCommand AbrirConfiguracoesCommand { get; }

        public LancamentosViewModel()
        {
            NovoLancamentoCommand =
                new RelayCommand(NovoLancamento);

            FiltrarCommand =
                new RelayCommand(Filtrar);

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

        private void NovoLancamento()
        {
            Mensagem = "Cadastro de novo lançamento ainda não implementado.";
        }

        private void Filtrar()
        {
            Mensagem = "Filtros aplicados. A filtragem ainda será implementada.";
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
