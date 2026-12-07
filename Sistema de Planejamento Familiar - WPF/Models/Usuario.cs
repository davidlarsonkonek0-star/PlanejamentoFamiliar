
using System;
using System.Security.Cryptography;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Usuario
    {
        public Guid Id { get; set; }
        public string Email { get; set; } = string.Empty;
        public string Nome { get; set; } = string.Empty;
        public string Apelido { get; set; } = string.Empty;
        public string SenhaHash { get; set; } = string.Empty;
        public bool Ativo { get; set; }
        public DateTime CriadoEm { get; set; }
        public DateTime AtualizadoEm { get; set; }

        public bool Autenticar(string senha)
        {
            if (!Ativo || string.IsNullOrEmpty(senha))
                return false;

            string[] partes = SenhaHash.Split('$');

            if (partes.Length != 4 || partes[0] != "PBKDF2-SHA256")
                return false;

            if (!int.TryParse(partes[1], out int iteracoes))
                return false;

            try
            {
                byte[] salt = Convert.FromBase64String(partes[2]);
                byte[] hashOriginal = Convert.FromBase64String(partes[3]);

                byte[] hashCalculado = Rfc2898DeriveBytes.Pbkdf2(
                    senha,
                    salt,
                    iteracoes,
                    HashAlgorithmName.SHA256,
                    hashOriginal.Length
                );

                return CryptographicOperations.FixedTimeEquals(
                    hashOriginal,
                    hashCalculado
                );
            }
            catch (FormatException)
            {
                return false;
            }
        }

        public void DefinirSenha(string senha)
        {
            if (string.IsNullOrWhiteSpace(senha) || senha.Length < 8)
                throw new ArgumentException(
                    "A senha deve possuir pelo menos 8 caracteres.");

            SenhaHash = GerarHash(senha);
            AtualizadoEm = DateTime.UtcNow;
        }

        public void AlterarSenha(string atual, string nova)
        {
            if (!Autenticar(atual))
                throw new UnauthorizedAccessException(
                    "Senha atual incorreta.");

            if (string.IsNullOrWhiteSpace(nova) || nova.Length < 8)
                throw new ArgumentException(
                    "A nova senha deve possuir pelo menos 8 caracteres.");

            SenhaHash = GerarHash(nova);
            AtualizadoEm = DateTime.UtcNow;
        }

        public void AtualizarPerfil(string nome, string apelido)
        {
            if (string.IsNullOrWhiteSpace(nome))
                throw new ArgumentException("O nome não pode ficar vazio.");

            if (string.IsNullOrWhiteSpace(apelido))
                throw new ArgumentException("O apelido não pode ficar vazio.");

            Nome = nome.Trim();
            Apelido = apelido.Trim();
            AtualizadoEm = DateTime.UtcNow;
        }

        public void Desativar()
        {
            Ativo = false;
            AtualizadoEm = DateTime.UtcNow;
        }

        public void Reativar()
        {
            Ativo = true;
            AtualizadoEm = DateTime.UtcNow;
        }

        private string GerarHash(string senha)
        {
            const int iteracoes = 100000;

            byte[] salt = RandomNumberGenerator.GetBytes(16);

            byte[] hash = Rfc2898DeriveBytes.Pbkdf2(
                senha,
                salt,
                iteracoes,
                HashAlgorithmName.SHA256,
                32
            );

            return $"PBKDF2-SHA256${iteracoes}${Convert.ToBase64String(salt)}${Convert.ToBase64String(hash)}";
        }
    }
}
