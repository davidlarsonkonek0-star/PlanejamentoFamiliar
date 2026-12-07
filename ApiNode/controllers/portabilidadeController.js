// controllers/portabilidadeController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');

exports.mudancas = (req, res) => chamarDotnet(req, res, '/api/sync/mudancas');
exports.aplicar = (req, res) => chamarDotnet(req, res, '/api/sync/lotes');
exports.csv = (req, res) => chamarDotnet(req, res, '/api/me/lancamentos/exportacoes/csv');
exports.importar = (req, res) => chamarDotnet(req, res, '/api/me/lancamentos/importacoes/csv');
exports.pdf = (req, res) => chamarDotnet(req, res, '/api/relatorios/exportacoes/pdf');
exports.backup = (req, res) => chamarDotnet(req, res, '/api/me/backups');
exports.restaurar = (req, res) => chamarDotnet(req, res, '/api/me/backups/restauracoes');
