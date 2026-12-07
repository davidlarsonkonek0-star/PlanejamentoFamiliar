
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class ConfiguracoesViewModel : INotifyPropertyChanged
    {
        private string idiomaSelecionado = "Português (Brasil)";
        private string moedaSelecionada = "Real brasileiro (BRL)";
        private string formatoDataSelecionado = "DD/MM/AAAA";
        private string tempoSessaoSelecionado = "30 minutos";

        private bool notificacaoVencimento = true;
        private bool notificacaoMovimentacoes = true;
        private bool notificacaoConvites = true;
        private bool notificacaoMetas = true;

        private bool exibirInformacoesFinanceiras = true;
        private bool confirmarOperacoes = true;

        private string mensagem = string.Empty;

        public string IdiomaSelecionado
        {
            get => idiomaSelecionado;
            set
            {
                idiomaSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string MoedaSelecionada
        {
            get => moedaSelecionada;
            set
            {
                moedaSelecionada = value;
                OnPropertyChanged();
            }
        }

        public string FormatoDataSelecionado
        {
            get => formatoDataSelecionado;
            set
            {
                formatoDataSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string TempoSessaoSelecionado
        {
            get => tempoSessaoSelecionado;
            set
            {
                tempoSessaoSelecionado = value;
                OnPropertyChanged();
            }
        }

        public bool NotificacaoVencimento
        {
            get => notificacaoVencimento;
            set
            {
                notificacaoVencimento = value;
                OnPropertyChanged();
            }
        }

        public bool NotificacaoMovimentacoes
        {
            get => notificacaoMovimentacoes;
            set
            {
                notificacaoMovimentacoes = value;
                OnPropertyChanged();
            }
        }

        public bool NotificacaoConvites
        {
            get => notificacaoConvites;
            set
            {
                notificacaoConvites = value;
                OnPropertyChanged();
            }
        }

        public bool NotificacaoMetas
        {
            get => notificacaoMetas;
            set
            {
                notificacaoMetas = value;
                OnPropertyChanged();
            }
        }

        public bool ExibirInformacoesFinanceiras
        {
            get => exibirInformacoesFinanceiras;
            set
            {
                exibirInformacoesFinanceiras = value;
                OnPropertyChanged();
            }
        }

        public bool ConfirmarOperacoes
        {
            get => confirmarOperacoes;
            set
            {
                confirmarOperacoes = value;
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

        public string VersaoSistema => "1.0.0";

        public RelayCommand SalvarConfiguracoesCommand { get; }

        public ConfiguracoesViewModel()
        {
            SalvarConfiguracoesCommand =
                new RelayCommand(SalvarConfiguracoes);
        }

        private void SalvarConfiguracoes()
        {
            Mensagem = "Configurações selecionadas. O armazenamento permanente ainda não foi integrado ao banco de dados.";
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
