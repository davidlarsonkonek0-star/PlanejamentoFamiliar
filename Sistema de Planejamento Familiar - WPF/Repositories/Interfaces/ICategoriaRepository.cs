
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
{
    public interface ICategoriaRepository
    {
        Task<List<Categoria>> ListarTodasAsync();

        Task<Categoria> BuscarPorIdAsync(Guid categoriaId);

        Task<List<Categoria>> ListarPorNaturezaAsync(Natureza natureza);

        Task<List<Categoria>> ListarPorStatusAsync(bool arquivada);

        Task AdicionarAsync(Categoria categoria);

        Task AtualizarAsync(Categoria categoria);

        Task RemoverAsync(Categoria categoria);
    }
}
