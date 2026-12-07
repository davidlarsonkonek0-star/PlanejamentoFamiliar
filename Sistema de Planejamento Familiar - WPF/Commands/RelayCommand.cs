
using System;
using System.Windows.Input;

namespace Sistema_de_Planejamento_Familiar___WPF.Commands
{
    public class RelayCommand : ICommand
    {
        private readonly Action executar;
        private readonly Func<bool> podeExecutar;

        public RelayCommand(
            Action executar,
            Func<bool> podeExecutar = null)
        {
            this.executar = executar;
            this.podeExecutar = podeExecutar;
        }

        public event EventHandler CanExecuteChanged;

        public bool CanExecute(object parameter)
        {
            return podeExecutar == null || podeExecutar();
        }

        public void Execute(object parameter)
        {
            executar();
        }

        public void AtualizarEstado()
        {
            CanExecuteChanged?.Invoke(this, EventArgs.Empty);
        }
    }
}
