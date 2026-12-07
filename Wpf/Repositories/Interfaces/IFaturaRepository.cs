
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;

namespace PlanejamentoFamiliar.Wpf.Repositories.Interfaces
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
