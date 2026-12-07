using System;
using System.Collections.Generic;
using System.Text;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public abstract class Lancamento
    {
        public Guid Id { get; set; }
        public string Descricao { get; set; } = string.Empty;
        public decimal Valor { get; set; }
        public DateTime Data { get; set; }
        public int Revisao { get; set; }
        public string Observacao { get; set; } = string.Empty;
        public DateTime? ExcluidoEm { get; set; }

        public void Corrigir(decimal valor, DateTime data, string observacao)
        {
            if (valor < 0)
                throw new ArgumentException(
                    "O valor não pode ser negativo.");

            Valor = valor;
            Data = data;
            Observacao = observacao;
            Revisao++;
        }

        public void ExcluirLogicamente(Usuario usuario)
        {
            if (usuario == null)
                throw new ArgumentNullException(nameof(usuario));

            if (ExcluidoEm.HasValue)
                throw new InvalidOperationException(
                    "O lançamento já está excluído.");

            ExcluidoEm = DateTime.UtcNow;
        }

        public void Restaurar()
        {
            if (!ExcluidoEm.HasValue)
                throw new InvalidOperationException(
                    "O lançamento não está excluído.");

            ExcluidoEm = null;
        }

        public virtual decimal ValorComSinal()
        {
            return Valor;
        }

        public void DividirEntre(IEnumerable<AlocacaoDespesa> alocacoes)
        {
            if (alocacoes == null)
                throw new ArgumentNullException(nameof(alocacoes));

            var lista = alocacoes.ToList();

            if (lista.Count == 0)
                throw new ArgumentException(
                    "Informe pelo menos uma alocação.");

            if (lista.Any(a => a == null || !a.Validar(Valor)))
                throw new ArgumentException(
                    "Existe uma alocação inválida.");

            decimal totalAlocado = lista.Sum(a => a.Valor);

            if (totalAlocado != Valor)
                throw new InvalidOperationException(
                    "A soma das alocações deve ser igual ao valor do lançamento.");
        }

        public Comentario Comentar(string texto, Usuario autor)
        {
            if (string.IsNullOrWhiteSpace(texto))
                throw new ArgumentException(
                    "O comentário não pode ficar vazio.");

            if (autor == null)
                throw new ArgumentNullException(nameof(autor));

            if (!autor.Ativo)
                throw new InvalidOperationException(
                    "O autor está inativo.");

            return new Comentario
            {
                Id = Guid.NewGuid(),
                Texto = texto.Trim(),
                CriadoEm = DateTime.UtcNow,
                EditadoEm = DateTime.UtcNow,
                AutorId = autor.Id
            };
        }
    }
}

