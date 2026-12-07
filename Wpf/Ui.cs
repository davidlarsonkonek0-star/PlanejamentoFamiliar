using System.Windows;
using System.Windows.Controls;
using PlanejamentoFamiliar.Wpf.Api;

namespace PlanejamentoFamiliar.Wpf;

/// <summary>Todo ViewModel de página do menu implementa isto para ser recarregado ao trocar de escopo.</summary>
public interface IPagina
{
    Task CarregarAsync();
}

public static class Ui
{
    /// <summary>Como mostrar avisos e perguntas. Troque nos testes para não abrir janelas.</summary>
    public static Action<string> MostrarMensagem { get; set; } =
        texto => MessageBox.Show(texto, "Luminous Wallet", MessageBoxButton.OK, MessageBoxImage.Information);
    public static Func<string, bool> PerguntarSimNao { get; set; } =
        texto => MessageBox.Show(texto, "Luminous Wallet", MessageBoxButton.YesNo, MessageBoxImage.Question) == MessageBoxResult.Yes;

    /// <summary>Executa uma ação da API mostrando erros de forma amigável e travando o botão enquanto roda.</summary>
    public static async Task<bool> Executar(Func<Task> acao, Button? botao = null, string? sucesso = null)
    {
        if (botao is not null) botao.IsEnabled = false;
        try
        {
            await acao();
            if (sucesso is not null) Aviso(sucesso);
            return true;
        }
        catch (ApiException erro)
        {
            MostrarMensagem(erro.Message);
            return false;
        }
        finally
        {
            if (botao is not null) botao.IsEnabled = true;
        }
    }

    public static void Aviso(string texto) =>
        (Application.Current?.MainWindow?.DataContext as ViewModels.MainViewModel)?.MostrarAviso(texto);

    public static void RecarregarEscopos() =>
        _ = (Application.Current?.MainWindow?.DataContext as ViewModels.MainViewModel)?.RecarregarEscoposAsync();

    public static bool Confirmar(string texto) => PerguntarSimNao(texto);

    public static string? Centavos(TextBox campo, string nome)
    {
        var valor = Dinheiro.ParaCentavos(campo.Text);
        if (valor is null || valor == "0")
        {
            MostrarMensagem($"Informe um valor válido em {nome} (ex.: 45,90).");
            campo.Focus();
        }
        return valor is "0" ? null : valor;
    }

    // ---- Versões para ViewModel (recebem o texto, não o TextBox) ----

    /// <summary>True se o texto foi preenchido; senão avisa o usuário.</summary>
    public static bool Exigir(string? texto, string nome)
    {
        if (!string.IsNullOrWhiteSpace(texto)) return true;
        MostrarMensagem($"Preencha o campo {nome}.");
        return false;
    }

    /// <summary>Converte "45,90" em centavos ("4590"); se for inválido avisa e devolve null.</summary>
    public static string? CentavosDe(string? texto, string nome)
    {
        var valor = Dinheiro.ParaCentavos(texto);
        if (valor is not null && valor != "0") return valor;
        MostrarMensagem($"Informe um valor válido em {nome} (ex.: 45,90).");
        return null;
    }

    public static void Mensagem(string texto) => MostrarMensagem(texto);

    public static bool Preenchido(TextBox campo, string nome)
    {
        if (!string.IsNullOrWhiteSpace(campo.Text)) return true;
        MostrarMensagem($"Preencha o campo {nome}.");
        campo.Focus();
        return false;
    }
}
