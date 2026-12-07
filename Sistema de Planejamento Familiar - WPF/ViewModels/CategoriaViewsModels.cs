
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class CategoriasViewModel : INotifyPropertyChanged
    {
        private string tipoSelecionado = "Todas";
        private string pesquisa = string.Empty;
        private string mensagem = string.Empty;

        private int totalCategorias = 12;
        private int totalReceitas = 4;
        private int totalDespesas = 8;

        public string TipoSelecionado
        {
            get => tipoSelecionado;
            set
            {
                tipoSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string Pesquisa
        {
            get => pesquisa;
            set
            {
                pesquisa = value;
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

        public int TotalCategorias
        {
            get => totalCategorias;
            set
            {
                totalCategorias = value;
                OnPropertyChanged();
            }
        }

        public int TotalReceitas
        {
            get => totalReceitas;
            set
            {
                totalReceitas = value;
                OnPropertyChanged();
            }
        }

        public int TotalDespesas
        {
            get => totalDespesas;
            set
            {
                totalDespesas = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand NovaCategoriaCommand { get; }
        public RelayCommand FiltrarCategoriasCommand { get; }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCartoesCommand { get; }
        public RelayCommand AbrirPlanejamentoCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }

        public CategoriasViewModel()
        {
            NovaCategoriaCommand =
                new RelayCommand(NovaCategoria);

            FiltrarCategoriasCommand =
                new RelayCommand(FiltrarCategorias);

            AbrirDashboardCommand =
                new RelayCommand(() => Navegar("Dashboard"));

            AbrirLancamentosCommand =
                new RelayCommand(() => Navegar("Lançamentos"));

            AbrirContasCommand =
                new RelayCommand(() => Navegar("Contas"));

            AbrirCartoesCommand =
                new RelayCommand(() => Navegar("Cartões e faturas"));

            AbrirPlanejamentoCommand =
                new RelayCommand(() => Navegar("Planejamento"));

            AbrirFamiliaCommand =
                new RelayCommand(() => Navegar("Família"));

            AbrirRelatoriosCommand =
                new RelayCommand(() => Navegar("Relatórios"));
        }

        private void NovaCategoria()
        {
            Mensagem = "Cadastro de nova categoria ainda não implementado.";
        }

        private void FiltrarCategorias()
        {
            Mensagem = "Filtragem de categorias ainda não implementada.";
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
