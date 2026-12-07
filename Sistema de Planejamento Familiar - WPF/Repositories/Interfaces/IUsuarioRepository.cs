
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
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
