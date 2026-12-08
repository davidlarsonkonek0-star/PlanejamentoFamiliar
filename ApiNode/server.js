// server.js
// Camada de rotas em Node.js (Express + JWT) no padrão visto em aula.
// Encaminha as operações para a API em .NET conectada ao PostgreSQL.

// 1. Importações
const express = require('express');
const cors = require('cors');
const path = require('path'); // Módulo 'path' é essencial
const { PORTA, DOTNET_API_URL } = require('./config/auth');
const { chamarDotnet } = require('./services/apiDotnetService');

// 2. Instância do aplicativo Express
const app = express();

// 3. A porta vem de config/auth.js (variável PORT, padrão 3000)

// Middlewares
app.use(cors());
app.use(express.json({ limit: '2mb' })); // Interpretar JSON

// Rotas
const authRoutes = require('./routes/authRoutes');
const perfilRoutes = require('./routes/perfilRoutes');
const familiaRoutes = require('./routes/familiaRoutes');
const carteiraRoutes = require('./routes/carteiraRoutes');
const cartaoRoutes = require('./routes/cartaoRoutes');
const casaRoutes = require('./routes/casaRoutes');
const planejamentoRoutes = require('./routes/planejamentoRoutes');
const portabilidadeRoutes = require('./routes/portabilidadeRoutes');

// Registra todas as rotas debaixo de um prefixo (/api ou /api/v1)
function registrarRotas(prefixo) {
  app.get(`${prefixo}/saude`, (req, res) => res.json({ status: 'online', camada: 'node' }));
  app.get(`${prefixo}/saude/banco`, (req, res) => chamarDotnet(req, res, '/api/saude/banco'));
  app.use(`${prefixo}/auth`, authRoutes);
  app.use(`${prefixo}/me`, perfilRoutes);
  app.use(prefixo, familiaRoutes);
  app.use(prefixo, carteiraRoutes);
  app.use(prefixo, cartaoRoutes);
  app.use(prefixo, casaRoutes);
  app.use(prefixo, planejamentoRoutes);
  app.use(prefixo, portabilidadeRoutes);
}

// Rotas principais e o mesmo conjunto com versão.
registrarRotas('/api');
registrarRotas('/api/v1');

// Site estático (páginas HTML de homologação)
const pastaWeb = process.env.LUMINOUS_WEB_ROOT || path.join(__dirname, '..', '2 - API DotNet', 'wwwroot');
app.get('/homologacao/familias', (req, res) => res.redirect('/familias.html'));
app.use(express.static(pastaWeb));

// Dashboard web (pasta Web): http://localhost:8080/painel/
const pastaPainel = process.env.LUMINOUS_PAINEL_ROOT || path.join(__dirname, '..', 'Web');
app.get('/painel', (req, res) => res.redirect('/painel/'));
app.use('/painel', express.static(pastaPainel));

// Rota não encontrada e tratamento de erros
app.use((req, res) => res.status(404).json({ erro: 'Rota não encontrada.' }));
app.use((erro, req, res, next) => {
  if (res.headersSent) return next(erro);
  if (erro.type === 'entity.parse.failed') {
    return res.status(400).json({ erro: 'JSON inválido.' });
  }
  if (erro.type === 'entity.too.large') {
    return res.status(413).json({ erro: 'Corpo da requisição muito grande.' });
  }
  const status = erro.status >= 400 && erro.status < 500 ? erro.status : 500;
  return res.status(status).json({ erro: status === 500 ? 'Erro interno.' : 'Requisição inválida.' });
});

// 4. Faz o Express "escutar" requisições na porta definida
app.listen(PORTA, () => {
  console.log(`Rotas Node rodando em http://localhost:${PORTA}/api`);
  console.log(`Conectado na API .NET em ${DOTNET_API_URL}`);
});
