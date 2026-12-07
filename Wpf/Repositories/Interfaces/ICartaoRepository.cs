
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
{
    public interface ICartaoRepository
    {
        Task<List<CartaoPessoal>> ListarTodosAsync();

        Task<CartaoPessoal> BuscarPorIdAsync(Guid cartaoId);

        Task<List<CartaoPessoal>> ListarPorStatusAsync(bool arquivado);

        Task AdicionarAsync(CartaoPessoal cartao);

        Task AtualizarAsync(CartaoPessoal cartao);
    }
}
