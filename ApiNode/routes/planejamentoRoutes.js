// routes/planejamentoRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const planejamentoController = require('../controllers/planejamentoController');

router.get('/me/metas', exigirAutenticacao, planejamentoController.listarMetasPessoais);
router.post('/me/metas', exigirAutenticacao, planejamentoController.criarMetaPessoal);
router.post('/me/metas/:id/aportes', exigirAutenticacao, planejamentoController.aportarMetaPessoal);
router.get('/me/orcamentos', exigirAutenticacao, planejamentoController.listarOrcamentosPessoais);
router.post('/me/orcamentos', exigirAutenticacao, planejamentoController.salvarOrcamentoPessoal);
router.get('/me/projecao', exigirAutenticacao, planejamentoController.projetarPessoal);

router.get('/familias/:familiaId/metas', exigirAutenticacao, planejamentoController.listarMetasCasa);
router.post('/familias/:familiaId/metas', exigirAutenticacao, planejamentoController.criarMetaCasa);
router.post('/familias/:familiaId/metas/:id/aportes', exigirAutenticacao, planejamentoController.aportarMetaCasa);
router.get('/familias/:familiaId/orcamentos', exigirAutenticacao, planejamentoController.listarOrcamentosCasa);
router.post('/familias/:familiaId/orcamentos', exigirAutenticacao, planejamentoController.salvarOrcamentoCasa);
router.get('/familias/:familiaId/projecao', exigirAutenticacao, planejamentoController.projetarCasa);

router.post('/me/metas/:id/aportes/:aporteId/estornos', exigirAutenticacao, planejamentoController.estornarAportePessoal);

router.post('/familias/:familiaId/metas/:id/aportes/:aporteId/estornos', exigirAutenticacao, planejamentoController.estornarAporteCasa);

module.exports = router;
