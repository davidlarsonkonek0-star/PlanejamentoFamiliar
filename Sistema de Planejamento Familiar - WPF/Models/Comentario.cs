using System;
using System.Collections.Generic;
using System.Text;


namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Comentario
    {
        public Guid Id { get; set; }
        public string Texto { get; set; } = string.Empty;
        public DateTime CriadoEm { get; set; }
        public DateTime EditadoEm { get; set; }

        public Guid AutorId { get; set; }

        public void Editar(string texto)
        {
            if (string.IsNullOrWhiteSpace(texto))
                throw new ArgumentException(
                    "O comentário não pode ficar vazio.");

            Texto = texto.Trim();
            EditadoEm = DateTime.UtcNow;
        }

        public bool PertenceA(Usuario usuario)
        {
            if (usuario == null)
                return false;

            return AutorId == usuario.Id;
        }
    }
}
