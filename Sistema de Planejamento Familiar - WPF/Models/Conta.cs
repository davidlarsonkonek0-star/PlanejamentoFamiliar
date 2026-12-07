using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models{

public class Conta
{
    public Guid Id { get; set; }
    public string Nome { get; set; } = string.Empty;
    public TipoConta Tipo { get; set; }
    public decimal SaldoInicial { get; set; }
    public bool Arquivada { get; set; }

    public decimal SaldoAtual()
    {
        throw new NotImplementedException(
            "O cálculo depende dos lançamentos associados à conta.");
    }

    public void Renomear(string nome)
    {
        if (string.IsNullOrWhiteSpace(nome))
            throw new ArgumentException("O nome da conta não pode ficar vazio.");

        Nome = nome.Trim();
    }

    public void Arquivar()
    {
        Arquivada = true;
    }

    public void Reativar()
    {
        Arquivada = false;
    }

    public bool PodeExcluir()
    {
        throw new NotImplementedException(
            "A verificação depende da existência de lançamentos associados à conta.");
    }
}
}