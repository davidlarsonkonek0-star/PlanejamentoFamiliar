// Funções comuns do dashboard: acesso à API Node (JWT), dinheiro, avisos e menu lateral.
// Fluxo: Web -> ApiNode (/api) -> ApiDotNet -> PostgreSQL.

// Tema salvo (claro/escuro), aplicado antes de a página aparecer.
document.documentElement.setAttribute('data-bs-theme', localStorage.getItem('lw.tema') || 'light');


const Lw = {
  // ---------- Endereço da API e sessão ----------
  urlPadrao() {
    // Servido pela ApiNode (http://localhost:8080/painel/) usa a mesma origem; aberto como arquivo usa a porta 8080.
    return location.protocol.startsWith('http') ? location.origin : 'http://localhost:8080';
  },
  get urlApi() { return localStorage.getItem('lw.api') || this.urlPadrao(); },
  set urlApi(valor) { localStorage.setItem('lw.api', valor.trim().replace(/\/+$/, '')); },
  get token() { return sessionStorage.getItem('lw.token'); },
  get email() { return sessionStorage.getItem('lw.email') || ''; },

  /** Pessoal (rotas /me) ou uma família (rotas /familias/{id}). */
  get escopo() {
    try { return JSON.parse(localStorage.getItem('lw.escopo')) || { nome: 'Pessoal', familiaId: null, papel: null }; }
    catch { return { nome: 'Pessoal', familiaId: null, papel: null }; }
  },
  set escopo(valor) { localStorage.setItem('lw.escopo', JSON.stringify(valor)); },
  caminho(escopo = Lw.escopo) { return escopo.familiaId ? `familias/${escopo.familiaId}` : 'me'; },
  ehAdmin(escopo = Lw.escopo) { return ['RESPONSAVEL', 'ADMINISTRADOR'].includes(escopo.papel); },

  // ---------- Chamadas HTTP ----------
  async api(metodo, caminho, corpo) {
    const opcoes = { method: metodo, headers: {} };
    if (Lw.token) opcoes.headers.Authorization = 'Bearer ' + Lw.token;
    if (corpo !== undefined) {
      opcoes.headers['Content-Type'] = 'application/json';
      opcoes.body = JSON.stringify(corpo);
      if (metodo !== 'GET') opcoes.headers['Idempotency-Key'] = crypto.randomUUID();
    }
    let resposta;
    try {
      resposta = await fetch(`${Lw.urlApi}/api/${caminho.replace(/^\//, '')}`, opcoes);
    } catch {
      throw new Error('Não foi possível conectar à API. Confira se o Docker está rodando e o endereço está certo.');
    }
    const texto = await resposta.text();
    let json = null;
    try { json = texto ? JSON.parse(texto) : null; } catch { /* resposta sem JSON */ }
    if (resposta.status === 401 && Lw.token) { Lw.encerrar(); throw new Error('Sua sessão expirou. Entre de novo.'); }
    if (!resposta.ok) throw new Error(json?.erro || `Erro ${resposta.status} na API.`);
    return json;
  },
  get: (caminho) => Lw.api('GET', caminho),
  post: (caminho, corpo = {}) => Lw.api('POST', caminho, corpo),
  patch: (caminho, corpo) => Lw.api('PATCH', caminho, corpo),
  put: (caminho, corpo) => Lw.api('PUT', caminho, corpo),
  del: (caminho, corpo = {}) => Lw.api('DELETE', caminho, corpo),

  /** Listas podem vir como array ou como página { itens, proximoOffset }. */
  async listar(caminho) {
    const json = await Lw.get(caminho);
    return Array.isArray(json) ? json : (json?.itens ?? []);
  },

  /** Baixa CSV ou PDF com o token (um link comum não mandaria o cabeçalho Authorization). */
  async baixar(caminho, nomeArquivo) {
    const resposta = await fetch(`${Lw.urlApi}/api/${caminho}`, { headers: { Authorization: 'Bearer ' + Lw.token } });
    if (!resposta.ok) throw new Error(`Erro ${resposta.status} ao baixar o arquivo.`);
    const url = URL.createObjectURL(await resposta.blob());
    const a = Object.assign(document.createElement('a'), { href: url, download: nomeArquivo });
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  },

  async entrar(email, senha) {
    const dispositivos = JSON.parse(localStorage.getItem('lw.dispositivos') || '{}');
    const login = (dispositivoId) => Lw.post('auth/login',
      { email, senha, nomeDispositivo: 'Navegador ' + navigator.platform, dispositivoId: dispositivoId || null });
    let resposta;
    try { resposta = await login(dispositivos[email]); }
    catch (erro) {
      if (!dispositivos[email]) throw erro;
      resposta = await login(null); // dispositivo salvo foi revogado: registra outro
    }
    sessionStorage.setItem('lw.token', resposta.token);
    sessionStorage.setItem('lw.email', resposta.identidade?.email || email);
    sessionStorage.setItem('lw.usuarioId', resposta.identidade?.id || '');
    sessionStorage.setItem('lw.sessaoId', resposta.sessaoId || '');
    sessionStorage.setItem('lw.dispositivoId', resposta.dispositivoId || '');
    dispositivos[email] = resposta.dispositivoId;
    localStorage.setItem('lw.dispositivos', JSON.stringify(dispositivos));
  },

  async sair() {
    try { await Lw.post('me/sessoes/atual/revogar'); } catch { /* sessão já encerrada */ }
    Lw.encerrar();
  },
  encerrar() {
    sessionStorage.clear();
    localStorage.removeItem('lw.escopo');
    location.href = 'index.html';
  },

  // ---------- Dinheiro e datas (a API usa centavos como texto) ----------
  centavos: (texto) => Number(texto) || 0,
  dinheiro(centavos) {
    return (Lw.centavos(centavos) / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
  },
  /** "45,90", "45.90" ou "R$ 1.234,56" -> "4590". Retorna null se for inválido. */
  paraCentavos(texto) {
    if (!texto) return null;
    let limpo = String(texto).replace(/R\$|\s/g, '');
    if (limpo.includes(',')) limpo = limpo.replace(/\./g, '').replace(',', '.');
    const reais = Number(limpo);
    return Number.isFinite(reais) && reais >= 0 ? String(Math.round(reais * 100)) : null;
  },
  hoje: () => new Date().toLocaleDateString('sv-SE'), // aaaa-mm-dd no fuso do navegador
  data(iso) {
    if (!iso) return '—';
    const [a, m, d] = String(iso).slice(0, 10).split('-');
    return `${d}/${m}/${a}`;
  },
  dataHora: (iso) => (iso ? new Date(iso).toLocaleString('pt-BR') : '—'),

  // ---------- Tela ----------
  esc: (texto) => String(texto ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]),
  $: (seletor) => document.querySelector(seletor),

  aviso(mensagem, erro = false) {
    let toast = Lw.$('#lw-toast');
    if (!toast) {
      toast = Object.assign(document.createElement('div'), { id: 'lw-toast', className: 'lw-toast', role: 'status' });
      toast.setAttribute('aria-live', 'polite');
      document.body.append(toast);
    }
    toast.textContent = mensagem;
    toast.className = 'lw-toast visivel' + (erro ? ' erro' : '');
    clearTimeout(Lw._timerAviso);
    Lw._timerAviso = setTimeout(() => toast.classList.remove('visivel'), erro ? 6000 : 3000);
  },

  /** Roda uma ação mostrando o erro da API num aviso. Retorna true se deu certo. */
  async executar(acao, sucesso) {
    try {
      await acao();
      if (sucesso) Lw.aviso(sucesso);
      return true;
    } catch (erro) {
      Lw.aviso(erro.message, true);
      return false;
    }
  },

  /** Preenche um <tbody> com linhas; mostra o texto de vazio quando não há itens. */
  linhas(tbody, itens, desenhar, vazio = 'Nada por aqui ainda.') {
    const alvo = typeof tbody === 'string' ? Lw.$(tbody) : tbody;
    const colunas = alvo.closest('table')?.querySelectorAll('thead th').length || 1;
    alvo.innerHTML = itens.length ? itens.map(desenhar).join('')
      : `<tr><td colspan="${colunas}" class="lw-vazio">${Lw.esc(vazio)}</td></tr>`;
  },

  /** Preenche um <select> com opções. */
  opcoes(select, itens, texto, valor = (x) => x.id, primeira) {
    const alvo = typeof select === 'string' ? Lw.$(select) : select;
    alvo.innerHTML = (primeira ? `<option value="">${Lw.esc(primeira)}</option>` : '') +
      itens.map((x) => `<option value="${Lw.esc(valor(x))}">${Lw.esc(texto(x))}</option>`).join('');
  },

  /** Liga um <form> a uma função; recebe os campos como objeto. */
  formulario(seletor, enviar) {
    const form = Lw.$(seletor);
    form.addEventListener('submit', async (evento) => {
      evento.preventDefault();
      const botao = form.querySelector('[type=submit]');
      botao?.setAttribute('disabled', '');
      try {
        if (await enviar(Object.fromEntries(new FormData(form)), form) !== false) form.reset();
      } finally { botao?.removeAttribute('disabled'); }
    });
  },

  /** Clique em botões com data-acao dentro de um elemento (linhas de tabela). */
  acoes(seletor, mapa) {
    Lw.$(seletor).addEventListener('click', (evento) => {
      const botao = evento.target.closest('[data-acao]');
      if (botao && mapa[botao.dataset.acao]) mapa[botao.dataset.acao](botao.dataset.id, botao);
    });
  },

  // ---------- Menu lateral ----------
  menu: [
    ['BASE', [['inicio', 'Início', 'house'], ['carteira', 'Carteira', 'wallet2']]],
    ['CASA', [['casa', 'Casa', 'house-heart'], ['familia', 'Família', 'people'], ['convites', 'Convites', 'envelope-paper']]],
    ['PLANEJAMENTO', [['cartoes', 'Cartões e faturas', 'credit-card'], ['planejamento', 'Planejamento', 'graph-up-arrow'], ['metas', 'Metas e orçamentos', 'bullseye'],
      ['relatorios', 'Relatórios', 'bar-chart']]],
    ['VOCÊ', [['perfil', 'Meu perfil', 'person-circle']]]
  ],

  /**
   * Monta a barra lateral e o seletor "Pessoal / Família". Volta ao login sem token.
   * Retorna o escopo atual. Quando a tela só funciona em família, avisa e retorna null.
   */
  async iniciar(pagina, { exigeFamilia = false } = {}) {
    if (!Lw.token) { location.href = 'index.html'; return null; }
    const itens = Lw.menu.map(([grupo, links]) => `<div class="grupo">${grupo}</div>` + links.map(([id, texto, icone]) =>
      `<a class="nav-link${id === pagina ? ' active' : ''}" href="${id}.html"${id === pagina ? ' aria-current="page"' : ''}>
        <i class="bi bi-${icone} me-2"></i>${texto}</a>`).join('')).join('');

    Lw.$('#sidebar').innerHTML = `
      <div class="marca d-flex align-items-center gap-2 mb-4 ms-1">
        <img src="img/luminous.png" width="34" height="34" alt="">
        <div><div class="fw-bold fs-6 lh-1">Luminous</div><small>WALLET</small></div>
      </div>
      <label for="seletor-escopo" class="grupo m-0 mb-1">Carteira</label>
      <select id="seletor-escopo" class="form-select form-select-sm mb-2"></select>
      <nav class="nav flex-column flex-grow-1" aria-label="Menu">${itens}</nav>
      <div class="mt-3">
        <div class="usuario mb-2" title="${Lw.esc(Lw.email)}">${Lw.esc(Lw.email)}</div>
        <div class="d-flex gap-2">
          <button id="botao-tema" class="btn btn-sm btn-lateral flex-fill" type="button" title="Tema claro/escuro"><i class="bi bi-circle-half"></i> Tema</button>
          <button id="botao-sair" class="btn btn-sm btn-lateral flex-fill" type="button"><i class="bi bi-box-arrow-right"></i> Sair</button>
        </div>
      </div>`;

    Lw.$('#botao-sair').onclick = () => Lw.sair();
    Lw.$('#botao-tema').onclick = () => {
      const tema = document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'light' : 'dark';
      localStorage.setItem('lw.tema', tema);
      document.documentElement.setAttribute('data-bs-theme', tema);
      document.dispatchEvent(new Event('lw:tema'));
    };

    // Escopos: Pessoal + famílias da pessoa
    const escopos = [{ nome: 'Pessoal', familiaId: null, papel: null }];
    try {
      const familias = await Lw.listar('familias');
      escopos.push(...familias.map((f) => ({ nome: f.familia.nome, familiaId: f.familia.id, papel: f.papel })));
    } catch (erro) { Lw.aviso(erro.message, true); }
    Lw.escopos = escopos;

    let atual = escopos.find((e) => e.familiaId === Lw.escopo.familiaId) || escopos[0];
    if (exigeFamilia && !atual.familiaId && escopos.length > 1) atual = escopos[1];
    Lw.escopo = atual;

    const seletor = Lw.$('#seletor-escopo');
    Lw.opcoes(seletor, escopos, (e) => e.nome, (e) => e.familiaId || '');
    seletor.value = atual.familiaId || '';
    seletor.onchange = () => {
      Lw.escopo = escopos.find((e) => (e.familiaId || '') === seletor.value);
      location.reload();
    };

    if (exigeFamilia && !atual.familiaId) {
      Lw.$('#conteudo').innerHTML = `<div class="lw-card"><h2>Esta tela é da família</h2>
        <p class="lw-legenda mb-3">Crie uma família ou entre em uma para usar a Casa.</p>
        <a class="btn btn-primary" href="familia.html">Ir para Família</a></div>`;
      return null;
    }
    return atual;
  }
};
