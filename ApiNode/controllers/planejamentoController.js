// controllers/planejamentoController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

exports.listarMetasPessoais = (req, res) => chamarDotnet(req, res, '/api/me/metas');
exports.criarMetaPessoal = (req, res) => chamarDotnet(req, res, '/api/me/metas');
exports.aportarMetaPessoal = (req, res) => chamarDotnet(req, res, `/api/me/metas/${encodeURIComponent(req.params.id)}/aportes`);
exports.listarOrcamentosPessoais = (req, res) => chamarDotnet(req, res, '/api/me/orcamentos');
exports.salvarOrcamentoPessoal = (req, res) => chamarDotnet(req, res, '/api/me/orcamentos');
exports.projetarPessoal = (req, res) => chamarDotnet(req, res, '/api/me/projecao');

exports.listarMetasCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/metas`);
exports.criarMetaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/metas`);
exports.aportarMetaCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/metas/${encodeURIComponent(req.params.id)}/aportes`);
exports.listarOrcamentosCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/orcamentos`);
exports.salvarOrcamentoCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/orcamentos`);
exports.projetarCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/projecao`);

exports.estornarAportePessoal = (req, res) => chamarDotnet(req, res, `/api/me/metas/${encodeURIComponent(req.params.id)}/aportes/${encodeURIComponent(req.params.aporteId)}/estornos`);

exports.estornarAporteCasa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/metas/${encodeURIComponent(req.params.id)}/aportes/${encodeURIComponent(req.params.aporteId)}/estornos`);
