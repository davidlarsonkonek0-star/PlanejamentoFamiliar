
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
{
    public interface ILancamentoRepository
    {
        Task<List<Lancamento>> ListarTodosAsync();

        Task<Lancamento> BuscarPorIdAsync(Guid lancamentoId);

        Task<List<Lancamento>> ListarPorPeriodoAsync(
            DateTime dataInicial,
            DateTime dataFinal);

        Task AdicionarAsync(Lancamento lancamento);

        Task AtualizarAsync(Lancamento lancamento);
    }
}
