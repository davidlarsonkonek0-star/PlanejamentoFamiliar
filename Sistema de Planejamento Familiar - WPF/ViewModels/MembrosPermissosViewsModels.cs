
using System.ComponentModel;
using System.Runtime.CompilerServices;
using Sistema_de_Planejamento_Familiar___WPF.Commands;

namespace Sistema_de_Planejamento_Familiar___WPF.ViewModels
{
    public class MembrosPermissoesViewModel : INotifyPropertyChanged
    {
        private string mensagem = string.Empty;

        private string papelSelecionado = "Todos os papéis";
        private string statusSelecionado = "Todos os status";

        private int totalMembros = 4;
        private int totalAdministradores = 1;
        private int membrosAtivos = 4;

        public string Mensagem
        {
            get => mensagem;
            set
            {
                mensagem = value;
                OnPropertyChanged();
            }
        }

        public string PapelSelecionado
        {
            get => papelSelecionado;
            set
            {
                papelSelecionado = value;
                OnPropertyChanged();
            }
        }

        public string StatusSelecionado
        {
            get => statusSelecionado;
            set
            {
                statusSelecionado = value;
                OnPropertyChanged();
            }
        }

        public int TotalMembros
        {
            get => totalMembros;
            set
            {
                totalMembros = value;
                OnPropertyChanged();
            }
        }

        public int TotalAdministradores
        {
            get => totalAdministradores;
            set
            {
                totalAdministradores = value;
                OnPropertyChanged();
            }
        }

        public int MembrosAtivos
        {
            get => membrosAtivos;
            set
            {
                membrosAtivos = value;
                OnPropertyChanged();
            }
        }

        public RelayCommand AdicionarMembroCommand { get; }
        public RelayCommand FiltrarCommand { get; }

        public MembrosPermissoesViewModel()
        {
            AdicionarMembroCommand =
                new RelayCommand(AdicionarMembro);

            FiltrarCommand =
                new RelayCommand(Filtrar);
        }

        private void AdicionarMembro()
        {
            Mensagem = "Adição de membro ainda não implementada.";
        }

        private void Filtrar()
        {
            Mensagem = "Filtragem de participantes ainda não implementada.";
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
