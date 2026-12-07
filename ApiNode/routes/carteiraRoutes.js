// routes/carteiraRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const carteiraController = require('../controllers/carteiraController');

// Contas
router.get('/me/contas', exigirAutenticacao, carteiraController.listarContasPessoais);
router.post('/me/contas', exigirAutenticacao, carteiraController.criarContaPessoal);
router.patch('/me/contas/:id', exigirAutenticacao, carteiraController.editarContaPessoal);
router.get('/familias/:familiaId/contas', exigirAutenticacao, carteiraController.listarContasCasa);
router.post('/familias/:familiaId/contas', exigirAutenticacao, carteiraController.criarContaCasa);
router.patch('/familias/:familiaId/contas/:id', exigirAutenticacao, carteiraController.editarContaCasa);

// Lancamentos
router.get('/me/lancamentos', exigirAutenticacao, carteiraController.listarLancamentosPessoais);
router.get('/me/lancamentos/:id', exigirAutenticacao, carteiraController.detalharLancamentoPessoal);
router.post('/me/lancamentos', exigirAutenticacao, carteiraController.criarLancamentoPessoal);
router.patch('/me/lancamentos/:id', exigirAutenticacao, carteiraController.editarLancamentoPessoal);
router.post('/me/lancamentos/:id/exclusoes', exigirAutenticacao, carteiraController.excluirLancamentoPessoal);
router.post('/me/lancamentos/:id/restauracoes', exigirAutenticacao, carteiraController.restaurarLancamentoPessoal);

router.get('/familias/:familiaId/lancamentos', exigirAutenticacao, carteiraController.listarLancamentosCasa);
router.post('/familias/:familiaId/lancamentos', exigirAutenticacao, carteiraController.criarLancamentoCasa);
router.patch('/familias/:familiaId/lancamentos/:id', exigirAutenticacao, carteiraController.editarLancamentoCasa);
router.post('/familias/:familiaId/lancamentos/:id/exclusoes', exigirAutenticacao, carteiraController.excluirLancamentoCasa);
router.post('/familias/:familiaId/lancamentos/:id/restauracoes', exigirAutenticacao, carteiraController.restaurarLancamentoCasa);

// Transferencias
router.post('/me/transferencias/previas', exigirAutenticacao, carteiraController.previaTransferenciaPessoal);
router.post('/me/transferencias', exigirAutenticacao, carteiraController.transferirPessoal);
router.post('/familias/:familiaId/transferencias/previas', exigirAutenticacao, carteiraController.previaTransferenciaCasa);
router.post('/familias/:familiaId/transferencias', exigirAutenticacao, carteiraController.transferirCasa);

// Categorias
router.get('/me/categorias', exigirAutenticacao, carteiraController.listarCategoriasPessoais);
router.post('/me/categorias', exigirAutenticacao, carteiraController.criarCategoriaPessoal);
router.patch('/me/categorias/:id', exigirAutenticacao, carteiraController.editarCategoriaPessoal);
router.get('/familias/:familiaId/categorias', exigirAutenticacao, carteiraController.listarCategoriasCasa);
router.post('/familias/:familiaId/categorias', exigirAutenticacao, carteiraController.criarCategoriaCasa);
router.patch('/familias/:familiaId/categorias/:id', exigirAutenticacao, carteiraController.editarCategoriaCasa);

// Comentarios, Relatorios e Auditoria
router.get('/lancamentos/:id/comentarios', exigirAutenticacao, carteiraController.listarComentarios);
router.post('/lancamentos/:id/comentarios', exigirAutenticacao, carteiraController.comentar);
router.get('/relatorios', exigirAutenticacao, carteiraController.gerarRelatorio);
router.get('/auditoria', exigirAutenticacao, carteiraController.listarAuditoria);

router.patch('/lancamentos/:id/comentarios/:comentarioId', exigirAutenticacao, carteiraController.editarComentario);

module.exports = router;
