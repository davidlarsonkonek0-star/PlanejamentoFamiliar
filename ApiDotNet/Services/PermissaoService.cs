using BackendApi.DTOs;
using BackendApi.Infraestrutura;
using BackendApi.Models;
using BackendApi.Repositories;
using Npgsql;

namespace BackendApi.Services;

public sealed class PermissaoService(
    BancoDados banco,
    FamiliaRepository familias,
    CarteiraRepository carteira,
    FamiliaService familiaService,
    ComandoService comandos,
    TimeProvider relogio)
{
    public const string Leitura = "LEITURA";
    public const string Edicao = "EDICAO";

    public async Task<PaginaDTO<PermissaoDTO>> ListarAsync(Guid usuarioId, int offset, int limit, CancellationToken ct = default)
    {
        RegrasFinanceiras.ValidarPaginacao(offset, limit);
        var itens = (await familias.ListarPermissoesConcedidasAsync(usuarioId, offset, limit, ct))
            .Select(p => new PermissaoDTO(p.Id, p.FamiliaId, p.ContaId, p.AutorizadoId, p.Acao, p.RevogadaEm, p.Revisao))
            .ToArray();
        return AuditoriaRepository.Paginar(itens, offset, limit);
    }

    public Task<ResultadoComandoDTO<PermissaoDTO>> ConcederAsync(Guid usuarioId, Guid? chave, ConcederPermissaoDTO dto, CancellationToken ct = default)
    {
        var acao = dto.Acao?.ToUpperInvariant();
        if (acao is not (Leitura or Edicao) || dto.AutorizadoId == usuarioId)
            throw ErroApi.Validacao("acao", "Conceda LEITURA ou EDICAO para outro integrante da família.");

        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "permissao.concedida", dto, async (con, tx) =>
        {
            _ = await carteira.BuscarContaAsync(con, tx, "PESSOAL", usuarioId, dto.ContaId, ct)
                ?? throw ErroApi.NaoEncontrado("Conta pessoal não encontrada.");
            var titular = await familiaService.ExigirVinculoAsync(con, tx, dto.FamiliaId, usuarioId, apenasAdmin: false, ct);
            var autorizado = await familiaService.ExigirVinculoAsync(con, tx, dto.FamiliaId, dto.AutorizadoId, apenasAdmin: false, ct);

            if (await familias.ExistePermissaoAtivaAsync(con, tx, dto.FamiliaId, dto.ContaId, usuarioId, dto.AutorizadoId, titular.Id, autorizado.Id, acao, ct))
                throw ErroApi.Conflito("PERMISSAO_EXISTENTE", "Já existe uma concessão ativa para esta ação.");

            var p = new PermissaoConta(Guid.NewGuid(), dto.FamiliaId, dto.ContaId, usuarioId, dto.AutorizadoId, titular.Id, autorizado.Id, acao, null, 1);
            await familias.InserirPermissaoAsync(con, tx, p, ct);
            return (new PermissaoDTO(p.Id, p.FamiliaId, p.ContaId, p.AutorizadoId, p.Acao, p.RevogadaEm, p.Revisao), p.Revisao);
        }, ct);
    }

    public Task<ResultadoComandoDTO<PermissaoDTO>> RevogarAsync(Guid usuarioId, Guid permissaoId, Guid? chave, RevogarPermissaoDTO? dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{usuarioId}", chave, "permissao.revogada", new { permissaoId }, async (con, tx) =>
        {
            var atual = await familias.BuscarPermissaoAsync(con, tx, permissaoId, usuarioId, ct)
                ?? throw ErroApi.NaoEncontrado("Permissão não encontrada.");
            RegrasFinanceiras.VerificarRevisaoOpcional(dto?.ExpectedRevision, atual.Revisao);
            if (atual.RevogadaEm is not null)
                throw ErroApi.Validacao("permissao", "Esta permissão já foi revogada.");

            var agora = relogio.GetUtcNow();
            var novaRevisao = atual.Revisao + 1;
            await familias.RevogarPermissaoAsync(con, tx, permissaoId, agora, novaRevisao, ct);
            var view = new PermissaoDTO(atual.Id, atual.FamiliaId, atual.ContaId, atual.AutorizadoId, atual.Acao, agora, novaRevisao);
            return (view, novaRevisao);
        }, ct);
    }

    public async Task AutorizarDelegadoAsync(NpgsqlConnection con, NpgsqlTransaction? tx, Guid usuarioId, Guid familiaId, Guid titularId, Guid contaId, bool edicao, CancellationToken ct)
    {
        var autorizado = await familiaService.ExigirVinculoAsync(con, tx, familiaId, usuarioId, apenasAdmin: false, ct);
        var titular = await familiaService.ExigirVinculoAsync(con, tx, familiaId, titularId, apenasAdmin: false, ct);
        var acaoExata = edicao ? Edicao : null;
        if (!await familias.ExistePermissaoAtivaAsync(con, tx, familiaId, contaId, titularId, usuarioId, titular.Id, autorizado.Id, acaoExata, ct))
            throw ErroApi.SemPermissao();
    }

    public async Task<ContaDTO> LerContaDelegadaAsync(Guid usuarioId, Guid familiaId, Guid titularId, Guid contaId, CancellationToken ct = default)
    {
        await using var con = await banco.AbrirConexaoAsync(ct);
        await AutorizarDelegadoAsync(con, null, usuarioId, familiaId, titularId, contaId, edicao: false, ct);
        var c = await carteira.BuscarContaAsync(con, null, "PESSOAL", titularId, contaId, ct) ?? throw ErroApi.NaoEncontrado();
        return CarteiraService.MapearConta(c);
    }

    public Task<ResultadoComandoDTO<ContaDTO>> EditarContaDelegadaAsync(
        Guid usuarioId, Guid familiaId, Guid titularId, Guid contaId, Guid? chave, AtualizarContaDTO dto, CancellationToken ct = default)
    {
        return comandos.ExecutarAsync(usuarioId, $"pessoal:{titularId}", chave, "conta.editada_delegada", new { contaId, dto }, async (con, tx) =>
        {
            await AutorizarDelegadoAsync(con, tx, usuarioId, familiaId, titularId, contaId, edicao: true, ct);
            var atual = await carteira.BuscarContaAsync(con, tx, "PESSOAL", titularId, contaId, ct) ?? throw ErroApi.NaoEncontrado();
            RegrasFinanceiras.VerificarRevisaoOpcional(dto.ExpectedRevision, atual.Revisao);

            var atualizada = atual with
            {
                Nome = dto.Nome is null ? atual.Nome : RegrasFinanceiras.Texto(dto.Nome, "nome"),
                Arquivada = dto.Arquivada ?? atual.Arquivada,
                Revisao = atual.Revisao + 1
            };
            await carteira.AtualizarContaAsync(con, tx, atualizada, ct);
            return (CarteiraService.MapearConta(atualizada), atualizada.Revisao);
        }, ct);
    }
}
