namespace Sistema_de_Planejamento_Familiar___WPF.Models
{
    public enum Natureza
    {
        Receita,
        Despesa
    }

    public enum Estado
    {
        Pendente,
        Ativo,
        Encerrado,
        Cancelado,
        Quitado,
        Recusado,
        Aberta,
        Fechada
    }

    public enum TipoConta
    {
        Dinheiro,
        ContaCorrente,
        Poupanca,
        CarteiraDigital,
        Outro
    }

    public enum Nivel
    {
        Leitor,
        Editor
    }

    public enum Origem
    {
        Convite,
        PedidoDireto
    }

    public enum Papel
    {
        Responsavel,
        Administrador,
        Integrante
    }

    public enum Certeza
    {
        Prevista,
        Confirmada
    }

    public enum Destino
    {
        Pessoal,
        Domestico
    }

    // Os valores de Escopo ainda precisam ser confirmados no Prompt Mestre.
    public enum Escopo
    {
    }

    // Os valores de Periodicidade ainda precisam ser confirmados no diagrama/documentação.
    public enum Periodicidade
    {
    }

    // Os valores de TipoContribuicao ainda precisam ser confirmados no diagrama/documentação.
    public enum TipoContribuicao
    {
    }
}
