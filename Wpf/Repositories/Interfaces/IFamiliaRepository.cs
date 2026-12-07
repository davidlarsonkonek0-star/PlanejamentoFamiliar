
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
{
    public interface IFamiliaRepository
    {
        Task<List<Familia>> ListarPorUsuarioAsync(Guid usuarioId);

        Task<Familia> BuscarPorIdAsync(Guid familiaId);

        Task AdicionarAsync(Familia familia);

        Task AtualizarAsync(Familia familia);

        Task RemoverAsync(Familia familia);
    }
}
