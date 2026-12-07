// controllers/familiaController.js
// Recebe a requisição, valida no Service quando preciso e encaminha para a API .NET.
const { chamarDotnet } = require('../services/apiDotnetService');
const { validarNomeObrigatorio } = require('../services/validacaoService');

exports.listar = (req, res) => chamarDotnet(req, res, '/api/familias');

exports.criar = (req, res) => {
  try {
    validarNomeObrigatorio(req.body, 'nome');
  } catch (error) {
    return res.status(400).json({ erro: error.message });
  }
  return chamarDotnet(req, res, '/api/familias');
};

exports.descobrir = (req, res) => chamarDotnet(req, res, '/api/familias/descoberta');
exports.obterDescoberta = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/descoberta`);
exports.configurarDescoberta = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/descoberta`);

exports.emitirCodigoEntrada = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/codigos-entrada`);
exports.solicitarPorCodigo = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/solicitacoes-entrada`);
exports.solicitarDireta = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/solicitacoes-entrada/diretas`);
exports.listarSolicitacoes = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/solicitacoes-entrada`);
exports.minhasSolicitacoes = (req, res) => chamarDotnet(req, res, '/api/me/solicitacoes-entrada');
exports.decidirSolicitacao = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/solicitacoes-entrada/${encodeURIComponent(req.params.id)}/decisoes`);

exports.listarIntegrantes = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/integrantes`);
exports.listarRotulosIntegrantes = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/integrantes/rotulos`);
exports.alterarPapel = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/integrantes/${encodeURIComponent(req.params.id)}`);

exports.convidar = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/convites`);
exports.aceitarConvite = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/convites/${encodeURIComponent(req.params.id)}/aceites`);
exports.sair = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/saida`);

exports.listarSucessoes = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/sucessao`);
exports.proporSucessao = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/sucessao`);
exports.confirmarSucessao = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/sucessao/${encodeURIComponent(req.params.id)}/confirmacoes`);

// Permissoes granulares e acesso delegado
exports.listarPermissoes = (req, res) => chamarDotnet(req, res, '/api/me/permissoes');
exports.concederPermissao = (req, res) => chamarDotnet(req, res, '/api/me/permissoes');
exports.revogarPermissao = (req, res) => chamarDotnet(req, res, `/api/me/permissoes/${encodeURIComponent(req.params.id)}`);
exports.lerContaDelegada = (req, res) =>
  chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/integrantes/${encodeURIComponent(req.params.titularId)}/contas/${encodeURIComponent(req.params.contaId)}`);
exports.editarContaDelegada = (req, res) =>
  chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/integrantes/${encodeURIComponent(req.params.titularId)}/contas/${encodeURIComponent(req.params.contaId)}`);

exports.cancelarSolicitacao = (req, res) => chamarDotnet(req, res, `/api/familias/${encodeURIComponent(req.params.familiaId)}/solicitacoes-entrada/${encodeURIComponent(req.params.id)}/cancelamentos`);
