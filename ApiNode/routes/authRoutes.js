// routes/authRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const authController = require('../controllers/authController');

// Cadastro: POST /api/auth/cadastros
router.post('/cadastros', authController.cadastrar);
// Rota de Login: POST /api/auth/login (devolve o token JWT)
router.post('/login', authController.entrar);
// Mesmo login com outro nome: POST /api/auth/sessoes
router.post('/sessoes', authController.entrar);

module.exports = router;
