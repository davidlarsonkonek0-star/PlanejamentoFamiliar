
using System;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;
using Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces;

namespace Sistema_de_Planejamento_Familiar___WPF.Services
{
    public class UsuarioService
    {
        private readonly IUsuarioRepository usuarioRepository;

        public UsuarioService(IUsuarioRepository usuarioRepository)
        {
            this.usuarioRepository = usuarioRepository
                ?? throw new ArgumentNullException(nameof(usuarioRepository));
        }

        public async Task CadastrarAsync(Usuario usuario, string senha)
        {
            if (usuario == null)
                throw new ArgumentNullException(nameof(usuario));

            if (string.IsNullOrWhiteSpace(usuario.Email))
                throw new ArgumentException("Informe o e-mail.");

            if (string.IsNullOrWhiteSpace(usuario.Nome))
                throw new ArgumentException("Informe o nome.");

            if (string.IsNullOrWhiteSpace(senha) || senha.Length < 8)
                throw new ArgumentException(
                    "A senha deve possuir pelo menos 8 caracteres.");

            usuario.Email = usuario.Email.Trim();

            Usuario existente = await usuarioRepository
                .BuscarPorEmailAsync(usuario.Email);

            if (existente != null)
                throw new InvalidOperationException(
                    "Já existe um usuário cadastrado com esse e-mail.");

            usuario.Id = Guid.NewGuid();
            usuario.Ativo = true;
            usuario.CriadoEm = DateTime.UtcNow;
            usuario.AtualizadoEm = DateTime.UtcNow;

            usuario.DefinirSenha(senha);

            await usuarioRepository.AdicionarAsync(usuario);
        }

        public async Task AtualizarPerfilAsync(
            Usuario usuario,
            string nome,
            string apelido)
        {
            if (usuario == null)
                throw new ArgumentNullException(nameof(usuario));

            usuario.AtualizarPerfil(nome, apelido);

            await usuarioRepository.AtualizarAsync(usuario);
        }

        public async Task DesativarAsync(Usuario usuario)
        {
            if (usuario == null)
                throw new ArgumentNullException(nameof(usuario));

            usuario.Desativar();

            await usuarioRepository.AtualizarAsync(usuario);
        }

        public async Task ReativarAsync(Usuario usuario)
        {
            if (usuario == null)
                throw new ArgumentNullException(nameof(usuario));

            usuario.Reativar();

            await usuarioRepository.AtualizarAsync(usuario);
        }
    }
}
