
using System;
using System.Threading.Tasks;
using Sistema_de_Planejamento_Familiar___WPF.Models;
using Sistema_de_Planejamento_Familiar___WPF.Repositories.Interfaces;

namespace Sistema_de_Planejamento_Familiar___WPF.Services
{
    public class FamiliaService
    {
        private readonly IFamiliaRepository familiaRepository;

        public FamiliaService(IFamiliaRepository familiaRepository)
        {
            this.familiaRepository = familiaRepository
                ?? throw new ArgumentNullException(nameof(familiaRepository));
        }

        public async Task<Familia> BuscarPorIdAsync(Guid familiaId)
        {
            if (familiaId == Guid.Empty)
                throw new ArgumentException("Informe um identificador válido.");

            return await familiaRepository.BuscarPorIdAsync(familiaId);
        }

        public async Task DesativarAsync(Familia familia)
        {
            if (familia == null)
                throw new ArgumentNullException(nameof(familia));

            familia.Desativar();

            await familiaRepository.AtualizarAsync(familia);
        }
    }
}
