// config/auth.js
// A chave secreta deve ser a mesma configurada na API .NET (Jwt:Secret / JWT_SECRET)
// para que o middleware valide o token JWT antes de encaminhar para o backend .NET.
const JWT_SECRET = process.env.JWT_SECRET || 'luminous-wallet-chave-dev-local-trocar-em-producao';
const DOTNET_API_URL = process.env.DOTNET_API_URL || 'http://127.0.0.1:5267';
const PORTA = Number(process.env.PORT || 3000);

module.exports = {
  JWT_SECRET,
  DOTNET_API_URL,
  PORTA
};
