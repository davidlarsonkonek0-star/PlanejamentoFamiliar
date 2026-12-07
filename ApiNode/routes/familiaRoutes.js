// routes/familiaRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const familiaController = require('../controllers/familiaController');

// Familias e descoberta
router.get('/familias', exigirAutenticacao, familiaController.listar);
router.post('/familias', exigirAutenticacao, familiaController.criar);
router.get('/familias/descoberta', exigirAutenticacao, familiaController.descobrir);
router.get('/familias/:familiaId/descoberta', exigirAutenticacao, familiaController.obterDescoberta);
router.patch('/familias/:familiaId/descoberta', exigirAutenticacao, familiaController.configurarDescoberta);

// Entrada na familia (codigo e pedido direto)
router.post('/familias/:familiaId/codigos-entrada', exigirAutenticacao, familiaController.emitirCodigoEntrada);
router.post('/familias/:familiaId/solicitacoes-entrada', exigirAutenticacao, familiaController.solicitarPorCodigo);
router.post('/familias/:familiaId/solicitacoes-entrada/diretas', exigirAutenticacao, familiaController.solicitarDireta);
router.get('/familias/:familiaId/solicitacoes-entrada', exigirAutenticacao, familiaController.listarSolicitacoes);
router.post('/familias/:familiaId/solicitacoes-entrada/:id/decisoes', exigirAutenticacao, familiaController.decidirSolicitacao);
router.get('/me/solicitacoes-entrada', exigirAutenticacao, familiaController.minhasSolicitacoes);

// Integrantes, convites, saida e sucessao
router.get('/familias/:familiaId/integrantes', exigirAutenticacao, familiaController.listarIntegrantes);
router.get('/familias/:familiaId/integrantes/rotulos', exigirAutenticacao, familiaController.listarRotulosIntegrantes);
router.patch('/familias/:familiaId/integrantes/:id', exigirAutenticacao, familiaController.alterarPapel);
router.post('/familias/:familiaId/convites', exigirAutenticacao, familiaController.convidar);
router.post('/familias/:familiaId/convites/:id/aceites', exigirAutenticacao, familiaController.aceitarConvite);
router.post('/familias/:familiaId/saida', exigirAutenticacao, familiaController.sair);
router.get('/familias/:familiaId/sucessao', exigirAutenticacao, familiaController.listarSucessoes);
router.post('/familias/:familiaId/sucessao', exigirAutenticacao, familiaController.proporSucessao);
router.post('/familias/:familiaId/sucessao/:id/confirmacoes', exigirAutenticacao, familiaController.confirmarSucessao);

// Permissoes granulares e acesso delegado
router.get('/me/permissoes', exigirAutenticacao, familiaController.listarPermissoes);
router.post('/me/permissoes', exigirAutenticacao, familiaController.concederPermissao);
router.delete('/me/permissoes/:id', exigirAutenticacao, familiaController.revogarPermissao);
router.get('/familias/:familiaId/integrantes/:titularId/contas/:contaId', exigirAutenticacao, familiaController.lerContaDelegada);
router.patch('/familias/:familiaId/integrantes/:titularId/contas/:contaId', exigirAutenticacao, familiaController.editarContaDelegada);

router.post('/familias/:familiaId/solicitacoes-entrada/:id/cancelamentos', exigirAutenticacao, familiaController.cancelarSolicitacao);

module.exports = router;
