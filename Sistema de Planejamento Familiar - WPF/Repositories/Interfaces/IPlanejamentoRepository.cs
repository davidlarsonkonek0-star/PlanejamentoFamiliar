
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
{
    public interface IPlanejamentoRepository
    {
       
        Task<List<Meta>> ListarMetasAsync();

        Task<Meta> BuscarMetaPorIdAsync(Guid metaId);

        Task AdicionarMetaAsync(Meta meta);

        Task AtualizarMetaAsync(Meta meta);

        // Orçamentos
        Task<List<Orcamento>> ListarOrcamentosAsync();

        Task<Orcamento> BuscarOrcamentoPorIdAsync(Guid orcamentoId);

        Task<List<Orcamento>> ListarOrcamentosPorMesAsync(DateTime mes);

        Task AdicionarOrcamentoAsync(Orcamento orcamento);

        Task AtualizarOrcamentoAsync(Orcamento orcamento);
    }
}
