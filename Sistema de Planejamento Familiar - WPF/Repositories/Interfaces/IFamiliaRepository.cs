
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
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
