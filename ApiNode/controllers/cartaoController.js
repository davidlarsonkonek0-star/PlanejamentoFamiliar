// controllers/cartaoController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

exports.listarCartoes = (req, res) => chamarDotnet(req, res, '/api/me/cartoes');
exports.criarCartao = (req, res) => chamarDotnet(req, res, '/api/me/cartoes');
exports.comprar = (req, res) => chamarDotnet(req, res, `/api/me/cartoes/${encodeURIComponent(req.params.id)}/compras`);
exports.listarFaturas = (req, res) => chamarDotnet(req, res, `/api/me/cartoes/${encodeURIComponent(req.params.id)}/faturas`);
exports.detalharFatura = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}`);
exports.listarEventosFatura = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}/eventos`);
exports.fecharFatura = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}/fechamentos`);
exports.pagarFatura = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}/pagamentos`);
exports.lancarEncargo = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}/encargos`);
exports.estornarParcela = (req, res) => chamarDotnet(req, res, `/api/me/faturas/${encodeURIComponent(req.params.id)}/estornos`);

exports.arquivarCartao = (req, res) => chamarDotnet(req, res, `/api/me/cartoes/${encodeURIComponent(req.params.id)}/arquivamentos`);

exports.editarParcelasFuturas = (req, res) => chamarDotnet(req, res, `/api/me/cartoes/${encodeURIComponent(req.params.id)}/compras/${encodeURIComponent(req.params.compraId)}/parcelas/futuras`);

exports.cancelarParcelas = (req, res) => chamarDotnet(req, res, `/api/me/cartoes/${encodeURIComponent(req.params.id)}/compras/${encodeURIComponent(req.params.compraId)}/parcelas/cancelamentos`);
