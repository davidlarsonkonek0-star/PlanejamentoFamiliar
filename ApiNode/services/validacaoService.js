// services/validacaoService.js
// Validacoes simples de entrada no Node (padrao aula) antes de chamar a API .NET.

function validarCredenciais(body = {}) {
  const { email, senha } = body;
  if (!email || typeof email !== 'string' || !email.includes('@')) {
    throw new Error("O campo 'email' é obrigatório e deve ser válido.");
  }
  if (!senha || typeof senha !== 'string' || senha.length < 8) {
    throw new Error("O campo 'senha' é obrigatório e deve ter pelo menos 8 caracteres.");
  }
  return body;
}

function validarNomeObrigatorio(body = {}, campo = 'nome') {
  const valor = body[campo];
  if (!valor || typeof valor !== 'string' || valor.trim() === '') {
    throw new Error(`O campo '${campo}' é obrigatório.`);
  }
  return body;
}

module.exports = {
  validarCredenciais,
  validarNomeObrigatorio
};
