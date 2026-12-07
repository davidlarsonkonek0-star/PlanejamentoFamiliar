// routes/casaRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const casaController = require('../controllers/casaController');

router.get('/familias/:familiaId/caixa', exigirAutenticacao, casaController.obterCaixa);

router.get('/familias/:familiaId/compromissos', exigirAutenticacao, casaController.listarCompromissos);
router.post('/familias/:familiaId/compromissos', exigirAutenticacao, casaController.criarCompromisso);
router.patch('/compromissos/:id', exigirAutenticacao, casaController.editarCompromisso);
router.post('/compromissos/:id/cancelamentos', exigirAutenticacao, casaController.cancelarCompromisso);
router.post('/familias/:familiaId/compromissos/:id/pagamentos', exigirAutenticacao, casaController.pagarPeloCaixa);

router.get('/familias/:familiaId/pagamentos', exigirAutenticacao, casaController.listarPagamentos);
router.post('/familias/:familiaId/pagamentos', exigirAutenticacao, casaController.pagarComContaPessoal);

router.get('/familias/:familiaId/reembolsos', exigirAutenticacao, casaController.listarReembolsos);
router.get('/familias/:familiaId/reembolsos/:id', exigirAutenticacao, casaController.detalharReembolso);
router.post('/familias/:familiaId/reembolsos/:id/quitacoes', exigirAutenticacao, casaController.quitarReembolso);

router.get('/familias/:familiaId/recorrencias', exigirAutenticacao, casaController.listarRecorrencias);
router.post('/familias/:familiaId/recorrencias', exigirAutenticacao, casaController.criarRecorrencia);
router.patch('/familias/:familiaId/recorrencias/:id/ocorrencias/:ocorrenciaId', exigirAutenticacao, casaController.editarRecorrencia);
router.post('/familias/:familiaId/recorrencias/:id/cancelamentos', exigirAutenticacao, casaController.cancelarRecorrencia);

module.exports = router;
