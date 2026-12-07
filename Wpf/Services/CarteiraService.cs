
using System;
using System.Collections.Generic;
using System.Threading.Tasks;
using PlanejamentoFamiliar.Wpf.Models;
using PlanejamentoFamiliar.Wpf.Repositories.Interfaces;

namespace PlanejamentoFamiliar.Wpf.Services
{
    public class CarteiraService
    {
        private readonly ICarteiraRepository carteiraRepository;

        public CarteiraService(ICarteiraRepository carteiraRepository)
        {
            this.carteiraRepository = carteiraRepository
                ?? throw new ArgumentNullException(nameof(carteiraRepository));
        }

        public async Task<List<Carteira>> ListarTodasAsync()
        {
            return await carteiraRepository.ListarTodasAsync();
        }

        public async Task<Carteira> BuscarPorIdAsync(Guid carteiraId)
        {
            if (carteiraId == Guid.Empty)
                throw new ArgumentException(
                    "Informe um identificador válido.");

            return await carteiraRepository.BuscarPorIdAsync(carteiraId);
        }

        public async Task AdicionarAsync(Carteira carteira)
        {
            if (carteira == null)
                throw new ArgumentNullException(nameof(carteira));

            carteira.Id = Guid.NewGuid();

            await carteiraRepository.AdicionarAsync(carteira);
        }

        public async Task AtualizarAsync(Carteira carteira)
        {
            if (carteira == null)
                throw new ArgumentNullException(nameof(carteira));

            if (carteira.Id == Guid.Empty)
                throw new ArgumentException(
                    "A carteira precisa possuir um identificador.");

            await carteiraRepository.AtualizarAsync(carteira);
        }

        public async Task RemoverAsync(Carteira carteira)
        {
            if (carteira == null)
                throw new ArgumentNullException(nameof(carteira));

            await carteiraRepository.RemoverAsync(carteira);
        }
    }
}
