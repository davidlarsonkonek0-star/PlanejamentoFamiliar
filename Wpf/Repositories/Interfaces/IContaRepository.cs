
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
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
