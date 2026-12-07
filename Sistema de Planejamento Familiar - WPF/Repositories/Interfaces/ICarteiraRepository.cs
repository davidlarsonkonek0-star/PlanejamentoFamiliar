
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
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
