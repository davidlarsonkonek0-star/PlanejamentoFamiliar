namespace PlanejamentoFamiliar.Wpf.Models
{
    public class Despesa : Lancamento
    {
        public TipoContribuicao TipoContribuicao { get; set; }

        public void DefinirContribuicao(TipoContribuicao tipo)
        {
            TipoContribuicao = tipo;
        }

        public Reembolso GerarReembolso()
        {
            // A criação depende da identificação do beneficiário e das regras
            // de rateio/reembolso, ainda não definidas na implementação atual.
            throw new System.NotImplementedException(
                "A geração do reembolso depende das regras de beneficiário e rateio.");
        }
    }
}
