
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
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
