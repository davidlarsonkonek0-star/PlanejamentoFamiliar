
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class HistoricoAuditoriaViewModel : INotifyPropertyChanged
    {
        private string usuarioSelecionado = "Todos os usuários";
        private string tipoSelecionado = "Todos os tipos";
        private string periodoSelecionado = "Últimos 30 dias";
        private string mensagem = string.Empty;

        public string UsuarioSelecionado
        {
            get => usuarioSelecionado;
            set
            {
                usuarioSelecionado = value;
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

        public string PeriodoSelecionado
        {
            get => periodoSelecionado;
            set
            {
                periodoSelecionado = value;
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

        public int TotalAtividades => 128;
        public int AlteracoesRealizadas => 46;
        public int ExclusoesRegistradas => 7;

        public string RegistroTitulo => "Exemplo de alteração registrada";
        public string RegistroTipo => "Lançamento financeiro";
        public string RegistroResponsavel => "Ana Silva";
        public string RegistroOperacao => "Alteração de valor";
        public string ValorAnterior => "R$ 150,00";
        public string ValorAtualizado => "R$ 180,00";

        public RelayCommand FiltrarCommand { get; }

        public HistoricoAuditoriaViewModel()
        {
            FiltrarCommand = new RelayCommand(Filtrar);
        }

        private void Filtrar()
        {
            Mensagem = "Os filtros foram selecionados. A consulta ao histórico ainda não foi integrada ao banco de dados.";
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
