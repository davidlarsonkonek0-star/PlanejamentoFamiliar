// controllers/casaController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

exports.obterCaixa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/caixa`);
exports.listarCompromissos = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/compromissos`);
exports.criarCompromisso = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/compromissos`);
exports.editarCompromisso = (req, res) => chamarDotnet(req, res, `/api/compromissos/${encodeURIComponent(req.params.id)}`);
exports.cancelarCompromisso = (req, res) => chamarDotnet(req, res, `/api/compromissos/${encodeURIComponent(req.params.id)}/cancelamentos`);
exports.pagarPeloCaixa = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/compromissos/${encodeURIComponent(req.params.id)}/pagamentos`);

exports.listarPagamentos = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/pagamentos`);
exports.pagarComContaPessoal = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/pagamentos`);

exports.listarReembolsos = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/reembolsos`);
exports.detalharReembolso = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/reembolsos/${encodeURIComponent(req.params.id)}`);
exports.quitarReembolso = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/reembolsos/${encodeURIComponent(req.params.id)}/quitacoes`);

exports.listarRecorrencias = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/recorrencias`);
exports.criarRecorrencia = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/recorrencias`);
exports.editarRecorrencia = (req, res) =>
  chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/recorrencias/${encodeURIComponent(req.params.id)}/ocorrencias/${encodeURIComponent(req.params.ocorrenciaId)}`);
exports.cancelarRecorrencia = (req, res) =>
  chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/recorrencias/${encodeURIComponent(req.params.id)}/cancelamentos`);
