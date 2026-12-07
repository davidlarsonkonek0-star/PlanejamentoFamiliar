// middleware/auth.js
// Middleware de autenticacao JWT no padrao feito em aula.
const jwt = require('jsonwebtoken');
const { JWT_SECRET } = require('../config/auth');

function exigirAutenticacao(req, res, next) {
  const cabecalho = req.headers.authorization || '';
  const bearer = /^Bearer\s+(\S+)$/i.exec(cabecalho);
  if (!bearer) {
    return res.status(401).json({ erro: 'Token não informado. Envie Authorization: Bearer <token>.' });
  }

  try {
    jwt.verify(bearer[1], JWT_SECRET, { algorithms: ['HS256'] });
    return next();
  } catch (error) {
    return res.status(401).json({ erro: 'Token inválido ou expirado.' });
  }
}

module.exports = { exigirAutenticacao };
