using System.ComponentModel;
using System.Runtime.CompilerServices;

namespace PlanejamentoFamiliar.Wpf.ViewModels;

/// <summary>
/// Base de todo ViewModel: avisa a tela (INotifyPropertyChanged) quando uma propriedade muda,
/// para o Binding do XAML se atualizar sozinho.
/// </summary>
public abstract class ViewModelBase : INotifyPropertyChanged
{
    public event PropertyChangedEventHandler? PropertyChanged;

    protected void Avisar([CallerMemberName] string? nome = null) =>
        PropertyChanged?.Invoke(this, new PropertyChangedEventArgs(nome));

    /// <summary>Troca o valor do campo e avisa a tela só se ele mudou.</summary>
    protected bool Definir<T>(ref T campo, T valor, [CallerMemberName] string? nome = null)
    {
        if (EqualityComparer<T>.Default.Equals(campo, valor)) return false;
        campo = valor;
        Avisar(nome);
        return true;
    }
}
