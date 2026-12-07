// controllers/perfilController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

exports.obterMe = (req, res) => chamarDotnet(req, res, '/api/me');
exports.obterPerfil = (req, res) => chamarDotnet(req, res, '/api/me/perfil');
exports.atualizarPerfil = (req, res) => chamarDotnet(req, res, '/api/me/perfil');
exports.listarDispositivos = (req, res) => chamarDotnet(req, res, '/api/me/dispositivos');
exports.revogarDispositivo = (req, res) => chamarDotnet(req, res, `/api/me/dispositivos/${encodeURIComponent(req.params.id)}/revogar`);
exports.revogarSessao = (req, res) => chamarDotnet(req, res, `/api/me/sessoes/${encodeURIComponent(req.params.id)}/revogar`);
exports.revogarSessaoAtual = (req, res) => chamarDotnet(req, res, '/api/me/sessoes/atual/revogar');
