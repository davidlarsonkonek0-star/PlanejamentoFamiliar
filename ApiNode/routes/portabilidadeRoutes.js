// routes/portabilidadeRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const { exigirAutenticacao } = require('../middleware/auth');
const controller = require('../controllers/portabilidadeController');

const router = express.Router();
router.get('/sync/mudancas', exigirAutenticacao, controller.mudancas);
router.post('/sync/lotes', exigirAutenticacao, controller.aplicar);
router.get('/me/lancamentos/exportacoes/csv', exigirAutenticacao, controller.csv);
router.post('/me/lancamentos/importacoes/csv', exigirAutenticacao, controller.importar);
router.get('/relatorios/exportacoes/pdf', exigirAutenticacao, controller.pdf);
router.post('/me/backups', exigirAutenticacao, controller.backup);
router.post('/me/backups/restauracoes', exigirAutenticacao, controller.restaurar);

module.exports = router;
