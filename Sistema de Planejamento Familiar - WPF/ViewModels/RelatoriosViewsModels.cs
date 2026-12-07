
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class RelatoriosViewModel : INotifyPropertyChanged
    {
        private string periodoSelecionado = "Últimos 30 dias";
        private string carteiraSelecionada = "Todas as carteiras";
        private string tipoRelatorioSelecionado = "Visão geral";
        private string mensagem = string.Empty;

        private decimal totalReceitas = 8500m;
        private decimal totalDespesas = 5200m;
        private decimal saldoPeriodo = 3300m;

        private double moradia = 85;
        private double alimentacao = 65;
        private double transporte = 45;
        private double lazer = 30;

        private double salario = 90;
        private double rendaExtra = 55;
        private double investimentos = 25;

        public string PeriodoSelecionado
        {
            get => periodoSelecionado;
            set
            {
                periodoSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string CarteiraSelecionada
        {
            get => carteiraSelecionada;
            set
            {
                carteiraSelecionada = value;
                OnPropertyChanged();
            }
        }

        public string TipoRelatorioSelecionado
        {
            get => tipoRelatorioSelecionado;
            set
            {
                tipoRelatorioSelecionado = value;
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

        public double Moradia
        {
            get => moradia;
            set
            {
                moradia = value;
                OnPropertyChanged();
            }
        }

        public double Alimentacao
        {
            get => alimentacao;
            set
            {
                alimentacao = value;
                OnPropertyChanged();
            }
        }

        public double Transporte
        {
            get => transporte;
            set
            {
                transporte = value;
                OnPropertyChanged();
            }
        }

        public double Lazer
        {
            get => lazer;
            set
            {
                lazer = value;
                OnPropertyChanged();
            }
        }

        public double Salario
        {
            get => salario;
            set
            {
                salario = value;
                OnPropertyChanged();
            }
        }

        public double RendaExtra
        {
            get => rendaExtra;
            set
            {
                rendaExtra = value;
                OnPropertyChanged();
            }
        }

        public double Investimentos
        {
            get => investimentos;
            set
            {
                investimentos = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AplicarFiltrosCommand { get; }
        public RelayCommand ExportarPdfCommand { get; }
        public RelayCommand ExportarExcelCommand { get; }

        public RelatoriosViewModel()
        {
            AplicarFiltrosCommand =
                new RelayCommand(AplicarFiltros);

            ExportarPdfCommand =
                new RelayCommand(ExportarPdf);

            ExportarExcelCommand =
                new RelayCommand(ExportarExcel);
        }

        private void AplicarFiltros()
        {
            Mensagem =
                $"Filtros selecionados: {PeriodoSelecionado}, " +
                $"{CarteiraSelecionada}, {TipoRelatorioSelecionado}. " +
                "A geração dos relatórios ainda não foi implementada.";
        }

        private void ExportarPdf()
        {
            Mensagem = "Exportação para PDF ainda não implementada.";
        }

        private void ExportarExcel()
        {
            Mensagem = "Exportação para Excel ainda não implementada.";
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
