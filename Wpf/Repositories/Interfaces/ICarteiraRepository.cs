
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
{
    public interface ICarteiraRepository
    {
        Task<List<Carteira>> ListarTodasAsync();

        Task<Carteira> BuscarPorIdAsync(Guid carteiraId);

        Task AdicionarAsync(Carteira carteira);

        Task AtualizarAsync(Carteira carteira);

        Task RemoverAsync(Carteira carteira);
    }
}
