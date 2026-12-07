
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;

namespace Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces
{
    public interface IFaturaRepository
    {
        Task<List<Fatura>> ListarTodasAsync();

        Task<Fatura> BuscarPorIdAsync(Guid faturaId);

        Task<Fatura> BuscarPorCompetenciaAsync(string competencia);

        Task<List<Fatura>> ListarPorEstadoAsync(Estado estado);

        Task AdicionarAsync(Fatura fatura);

        Task AtualizarAsync(Fatura fatura);
    }
}
