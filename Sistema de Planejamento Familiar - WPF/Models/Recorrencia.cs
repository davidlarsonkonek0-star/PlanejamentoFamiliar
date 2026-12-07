using System;

namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public class Recorrencia
    {
        public Guid Id { get; set; } = Guid.NewGuid();
        public DateTime DiaAncora { get; set; }
        public Periodicidade Periodicidade { get; set; }

        public Compromisso[] GerarOcorrencias(DateTime ate)
        {
            throw new NotImplementedException(
                "A geração depende dos valores oficiais de Periodicidade e das regras de datas.");
        }

        public void EditarOcorrencia(Compromisso compromisso, decimal valor)
        {
            throw new NotImplementedException(
                "A edição de uma ocorrência depende das regras de negócio ainda não confirmadas.");
        }

        public void EditarSerieFutura(decimal valor)
        {
            throw new NotImplementedException(
                "A edição da série futura depende das regras de negócio ainda não confirmadas.");
        }

        public void Encerrar(DateTime data)
        {
            throw new NotImplementedException(
                "O encerramento depende das regras de negócio ainda não confirmadas.");
        }
    }
}
