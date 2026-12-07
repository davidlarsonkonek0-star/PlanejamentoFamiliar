
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
{
    public interface IAuditoriaRepository
    {
        Task<List<EventoAuditoria>> ListarTodosAsync();

        Task<EventoAuditoria> BuscarPorIdAsync(Guid eventoId);

        Task<List<EventoAuditoria>> ListarPorUsuarioAsync(Guid usuarioId);

        Task<List<EventoAuditoria>> ListarPorEntidadeAsync(
            string entidade,
            Guid entidadeId);

        Task<List<EventoAuditoria>> ListarPorPeriodoAsync(
            DateTime dataInicial,
            DateTime dataFinal);

        Task AdicionarAsync(EventoAuditoria evento);
    }
}
