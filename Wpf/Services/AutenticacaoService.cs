
using System;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;
using PlanejamentoFamiliar.Wpf.Repositories.Interfaces;

namespace PlanejamentoFamiliar.Wpf.Services
{
    public class AutenticacaoService
    {
        private readonly IUsuarioRepository usuarioRepository;

        public AutenticacaoService(IUsuarioRepository usuarioRepository)
        {
            this.usuarioRepository = usuarioRepository
                ?? throw new ArgumentNullException(nameof(usuarioRepository));
        }

        public async Task<Usuario> LoginAsync(string email, string senha)
        {
            if (string.IsNullOrWhiteSpace(email))
                throw new ArgumentException("Informe o e-mail.");

            if (string.IsNullOrWhiteSpace(senha))
                throw new ArgumentException("Informe a senha.");

            Usuario usuario = await usuarioRepository
                .BuscarPorEmailAsync(email.Trim());

            if (usuario == null || !usuario.Autenticar(senha))
                throw new UnauthorizedAccessException(
                    "E-mail ou senha incorretos.");

            return usuario;
        }
    }
}
