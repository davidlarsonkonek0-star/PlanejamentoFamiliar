// routes/cartaoRoutes.js
// A rota só aponta para a controller: quem faz o trabalho é ela.
const express = require('express');
const router = express.Router();
const { exigirAutenticacao } = require('../middleware/auth');
const cartaoController = require('../controllers/cartaoController');

router.get('/me/cartoes', exigirAutenticacao, cartaoController.listarCartoes);
router.post('/me/cartoes', exigirAutenticacao, cartaoController.criarCartao);
router.post('/me/cartoes/:id/compras', exigirAutenticacao, cartaoController.comprar);
router.get('/me/cartoes/:id/faturas', exigirAutenticacao, cartaoController.listarFaturas);

router.get('/me/faturas/:id', exigirAutenticacao, cartaoController.detalharFatura);
router.get('/me/faturas/:id/eventos', exigirAutenticacao, cartaoController.listarEventosFatura);
router.post('/me/faturas/:id/fechamentos', exigirAutenticacao, cartaoController.fecharFatura);
router.post('/me/faturas/:id/pagamentos', exigirAutenticacao, cartaoController.pagarFatura);
router.post('/me/faturas/:id/encargos', exigirAutenticacao, cartaoController.lancarEncargo);
router.post('/me/faturas/:id/estornos', exigirAutenticacao, cartaoController.estornarParcela);

router.post('/me/cartoes/:id/arquivamentos', exigirAutenticacao, cartaoController.arquivarCartao);

router.patch('/me/cartoes/:id/compras/:compraId/parcelas/futuras', exigirAutenticacao, cartaoController.editarParcelasFuturas);

router.post('/me/cartoes/:id/compras/:compraId/parcelas/cancelamentos', exigirAutenticacao, cartaoController.cancelarParcelas);

module.exports = router;
