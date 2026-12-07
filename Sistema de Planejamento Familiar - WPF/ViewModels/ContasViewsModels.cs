
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class ContasViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private decimal saldoTotal = 8450.00m;
        private int contasAtivas = 3;
        private int contasInativas = 1;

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

        public int ContasAtivas
        {
            get => contasAtivas;
            set
            {
                contasAtivas = value;
                OnPropertyChanged();
            }
        }

        public int ContasInativas
        {
            get => contasInativas;
            set
            {
                contasInativas = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AdicionarContaCommand { get; }

        public RelayCommand VerDetalhesContaCorrenteCommand { get; }
        public RelayCommand VerDetalhesPoupancaCommand { get; }
        public RelayCommand VerDetalhesDinheiroCommand { get; }

        public RelayCommand AbrirDashboardCommand { get; }
        public RelayCommand AbrirLancamentosCommand { get; }
        public RelayCommand AbrirContasCommand { get; }
        public RelayCommand AbrirCategoriasCommand { get; }
        public RelayCommand AbrirCartoesCommand { get; }
        public RelayCommand AbrirPlanejamentoCommand { get; }
        public RelayCommand AbrirFamiliaCommand { get; }
        public RelayCommand AbrirRelatoriosCommand { get; }
        public RelayCommand AbrirConfiguracoesCommand { get; }

        public ContasViewModel()
        {
            AdicionarContaCommand =
                new RelayCommand(AdicionarConta);

            VerDetalhesContaCorrenteCommand =
                new RelayCommand(() => VerDetalhes("Conta Corrente"));

            VerDetalhesPoupancaCommand =
                new RelayCommand(() => VerDetalhes("Poupança"));

            VerDetalhesDinheiroCommand =
                new RelayCommand(() => VerDetalhes("Dinheiro em espécie"));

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

        private void AdicionarConta()
        {
            Mensagem = "Cadastro de nova conta ainda não implementado.";
        }

        private void VerDetalhes(string conta)
        {
            Mensagem = "Detalhes de " + conta +
                       " ainda não implementados.";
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
