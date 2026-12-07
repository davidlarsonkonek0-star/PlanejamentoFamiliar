// routes/perfilRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const perfilController = require('../controllers/perfilController');

router.get('/', exigirAutenticacao, perfilController.obterMe);
router.get('/perfil', exigirAutenticacao, perfilController.obterPerfil);
router.put('/perfil', exigirAutenticacao, perfilController.atualizarPerfil);
router.get('/dispositivos', exigirAutenticacao, perfilController.listarDispositivos);
router.post('/dispositivos/:id/revogar', exigirAutenticacao, perfilController.revogarDispositivo);
router.post('/sessoes/atual/revogar', exigirAutenticacao, perfilController.revogarSessaoAtual);
router.post('/sessoes/:id/revogar', exigirAutenticacao, perfilController.revogarSessao);

module.exports = router;
