
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
{
    public interface IUsuarioRepository
    {
        Task<List<Usuario>> ListarTodosAsync();

        Task<Usuario> BuscarPorEmailAsync(string email);

        Task AdicionarAsync(Usuario usuario);

        Task AtualizarAsync(Usuario usuario);

        Task RemoverAsync(Usuario usuario);
    }
}
