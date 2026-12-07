
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
{
    public interface IContaRepository
    {
        Task<List<Conta>> ListarTodasAsync();

        Task<Conta> BuscarPorIdAsync(Guid contaId);

        Task<List<Conta>> ListarPorStatusAsync(bool arquivada);

        Task AdicionarAsync(Conta conta);

        Task AtualizarAsync(Conta conta);

        Task RemoverAsync(Conta conta);
    }
}
