using System.Windows.Input;

namespace PlanejamentoFamiliar.Wpf.Commands;

/// <summary>Comando simples: liga um botão (Command="{Binding ...}") a um método do ViewModel.</summary>
public class RelayCommand(Action<object?> executar, Func<object?, bool>? podeExecutar = null) : ICommand
{
    public RelayCommand(Action executar, Func<bool>? podeExecutar = null)
        : this(_ => executar(), podeExecutar is null ? null : _ => podeExecutar()) { }

    public event EventHandler? CanExecuteChanged
    {
        add => CommandManager.RequerySuggested += value;
        remove => CommandManager.RequerySuggested -= value;
    }

    public bool CanExecute(object? parametro) => podeExecutar?.Invoke(parametro) ?? true;
    public void Execute(object? parametro) => executar(parametro);
}

/// <summary>
/// Comando assíncrono (chamadas à API). Enquanto roda, fica desabilitado:
/// o botão ligado a ele se trava sozinho, sem precisar de código na tela.
/// </summary>
public class AsyncRelayCommand(Func<object?, Task> executar, Func<object?, bool>? podeExecutar = null) : ICommand
{
    private bool _rodando;

    public AsyncRelayCommand(Func<Task> executar, Func<bool>? podeExecutar = null)
        : this(_ => executar(), podeExecutar is null ? null : _ => podeExecutar()) { }

    public event EventHandler? CanExecuteChanged
    {
        add => CommandManager.RequerySuggested += value;
        remove => CommandManager.RequerySuggested -= value;
    }

    public bool CanExecute(object? parametro) => !_rodando && (podeExecutar?.Invoke(parametro) ?? true);

    public async void Execute(object? parametro)
    {
        _rodando = true;
        CommandManager.InvalidateRequerySuggested();
        try { await executar(parametro); }
        finally
        {
            _rodando = false;
            CommandManager.InvalidateRequerySuggested();
        }
    }
}
