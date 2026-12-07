// controllers/carteiraController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

// Contas pessoais e da casa
exports.listarContasPessoais = (req, res) => chamarDotnet(req, res, '/api/me/contas');
exports.criarContaPessoal = (req, res) => chamarDotnet(req, res, '/api/me/contas');
exports.editarContaPessoal = (req, res) => chamarDotnet(req, res, `/api/me/contas/${encodeURIComponent(req.params.id)}`);

exports.listarContasCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/contas`);
exports.criarContaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/contas`);
exports.editarContaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/contas/${encodeURIComponent(req.params.id)}`);

// Lancamentos pessoais e da casa
exports.listarLancamentosPessoais = (req, res) => chamarDotnet(req, res, '/api/me/lancamentos');
exports.detalharLancamentoPessoal = (req, res) => chamarDotnet(req, res, `/api/me/lancamentos/${encodeURIComponent(req.params.id)}`);
exports.criarLancamentoPessoal = (req, res) => chamarDotnet(req, res, '/api/me/lancamentos');
exports.editarLancamentoPessoal = (req, res) => chamarDotnet(req, res, `/api/me/lancamentos/${encodeURIComponent(req.params.id)}`);
exports.excluirLancamentoPessoal = (req, res) => chamarDotnet(req, res, `/api/me/lancamentos/${encodeURIComponent(req.params.id)}/exclusoes`);
exports.restaurarLancamentoPessoal = (req, res) => chamarDotnet(req, res, `/api/me/lancamentos/${encodeURIComponent(req.params.id)}/restauracoes`);

exports.listarLancamentosCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/lancamentos`);
exports.criarLancamentoCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/lancamentos`);
exports.editarLancamentoCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/lancamentos/${encodeURIComponent(req.params.id)}`);
exports.excluirLancamentoCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/lancamentos/${encodeURIComponent(req.params.id)}/exclusoes`);
exports.restaurarLancamentoCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/lancamentos/${encodeURIComponent(req.params.id)}/restauracoes`);

// Transferencias
exports.previaTransferenciaPessoal = (req, res) => chamarDotnet(req, res, '/api/me/transferencias/previas');
exports.transferirPessoal = (req, res) => chamarDotnet(req, res, '/api/me/transferencias');
exports.previaTransferenciaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/transferencias/previas`);
exports.transferirCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/transferencias`);

// Categorias
exports.listarCategoriasPessoais = (req, res) => chamarDotnet(req, res, '/api/me/categorias');
exports.criarCategoriaPessoal = (req, res) => chamarDotnet(req, res, '/api/me/categorias');
exports.editarCategoriaPessoal = (req, res) => chamarDotnet(req, res, `/api/me/categorias/${encodeURIComponent(req.params.id)}`);
exports.listarCategoriasCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/categorias`);
exports.criarCategoriaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/categorias`);
exports.editarCategoriaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/categorias/${encodeURIComponent(req.params.id)}`);

// Comentarios, Relatorios e Auditoria
exports.listarComentarios = (req, res) => chamarDotnet(req, res, `/api/lancamentos/${encodeURIComponent(req.params.id)}/comentarios`);
exports.comentar = (req, res) => chamarDotnet(req, res, `/api/lancamentos/${encodeURIComponent(req.params.id)}/comentarios`);
exports.gerarRelatorio = (req, res) => chamarDotnet(req, res, '/api/relatorios');
exports.listarAuditoria = (req, res) => chamarDotnet(req, res, '/api/auditoria');

exports.editarComentario = (req, res) => chamarDotnet(req, res, `/api/lancamentos/${encodeURIComponent(req.params.id)}/comentarios/${encodeURIComponent(req.params.comentarioId)}`);
