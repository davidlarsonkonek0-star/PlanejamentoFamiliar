
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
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
