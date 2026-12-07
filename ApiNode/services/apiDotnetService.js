// services/apiDotnetService.js
// Cliente HTTP centralizado para encaminhar requisicoes das rotas Node para a API .NET.
const { DOTNET_API_URL } = require('../config/auth');

function montarUrl(caminho, originalUrl) {
  const url = new URL(caminho, DOTNET_API_URL);
  const inicioQuery = originalUrl.indexOf('?');
  if (inicioQuery !== -1) {
    url.search = originalUrl.slice(inicioQuery);
  }
  return url.toString();
}

async function chamarDotnet(req, res, caminhoDotnet) {
  try {
    const headers = { Accept: 'application/json' };
    if (req.headers.authorization) {
      headers.Authorization = req.headers.authorization;
    }
    if (req.headers['idempotency-key']) {
      headers['Idempotency-Key'] = req.headers['idempotency-key'];
    }

    const temCorpo = !['GET', 'HEAD'].includes(req.method.toUpperCase()) && req.body !== undefined;
    if (temCorpo) {
      headers['Content-Type'] = 'application/json';
    }

    const resposta = await fetch(montarUrl(caminhoDotnet, req.originalUrl), {
      method: req.method,
      headers,
      body: temCorpo ? JSON.stringify(req.body) : undefined,
      redirect: 'manual',
      signal: AbortSignal.timeout(15000)
    });

    if (resposta.status === 204) {
      return res.status(204).send();
    }

    const anexo = resposta.headers.get('content-disposition');
    if (anexo) {
      res.set('Content-Disposition', anexo);
      res.set('Content-Type', resposta.headers.get('content-type') || 'application/octet-stream');
      return res.status(resposta.status).send(Buffer.from(await resposta.arrayBuffer()));
    }

    const texto = await resposta.text();
    if (!texto) {
      return res.status(resposta.status).send();
    }

    try {
      const json = JSON.parse(texto);
      return res.status(resposta.status).json(json);
    } catch {
      return res.status(resposta.status).send(texto);
    }
  } catch {
    return res.status(503).json({
      erro: 'Não foi possível comunicar com a API .NET.'
    });
  }
}

module.exports = { chamarDotnet };
