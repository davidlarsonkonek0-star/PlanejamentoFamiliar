// controllers/authController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');
const { validarCredenciais } = require('../services/validacaoService');

exports.cadastrar = (req, res) => {
  try {
    validarCredenciais(req.body);
  } catch (error) {
    return res.status(400).json({ erro: error.message });
  }
  return chamarDotnet(req, res, '/api/auth/cadastros');
};

exports.entrar = (req, res) => {
  try {
    validarCredenciais(req.body);
  } catch (error) {
    return res.status(400).json({ erro: error.message });
  }
  return chamarDotnet(req, res, '/api/auth/sessoes');
};
