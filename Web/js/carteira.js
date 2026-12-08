// Carteira: contas, lançamentos, transferências e categorias.
// Serve para a carteira Pessoal (rotas /me/...) e para a família escolhida (rotas /familias/{id}/...).
(async () => {
  const escopo = await Lw.iniciar('carteira');
  if (!escopo) return;
  const caminho = Lw.caminho();
  Lw.$('#subtitulo').textContent = escopo.familiaId
    ? `Carteira da família ${escopo.nome}: contas da Casa, lançamentos, transferências e categorias.`
    : 'Sua carteira pessoal: contas, lançamentos, transferências e categorias.';

  // Abre a aba pedida no endereço (ex.: carteira.html#lancamentos)
  const aba = document.querySelector(`[data-bs-target="#aba-${location.hash.slice(1)}"]`);
  if (aba) bootstrap.Tab.getOrCreateInstance(aba).show();

  let contas = [], categorias = [], lancamentos = [], previa = null;
  Lw.$('#lanc-data').value = Lw.$('#tr-data').value = Lw.hoje();

  // ---------- Contas ----------
  const tipos = { CORRENTE: 'Corrente', POUPANCA: 'Poupança', CARTEIRA: 'Carteira' };
  const ativas = () => contas.filter((c) => !c.arquivada);

  function desenharContas() {
    const lista = Lw.$('#ver-arquivadas').checked ? contas : ativas();
    Lw.linhas('#lista-contas', lista, (c) => `<tr class="${c.arquivada ? 'text-body-secondary' : ''}">
      <td>${Lw.esc(c.nome)}${c.arquivada ? ' <span class="badge lw-badge">Arquivada</span>' : ''}</td>
      <td>${tipos[c.tipo] || Lw.esc(c.tipo)}</td>
      <td class="text-end ${c.saldoNegativo ? 'lw-neg' : ''}">${Lw.dinheiro(c.saldoCentavos)}</td>
      <td class="text-end">${c.arquivada
        ? `<button class="btn btn-sm btn-link" data-acao="reativar" data-id="${c.id}">Reativar</button>`
        : `<button class="btn btn-sm btn-link text-danger" data-acao="arquivar" data-id="${c.id}">Arquivar</button>`}</td></tr>`,
    'Nenhuma conta. Crie a primeira ao lado.');
    const opcoesContas = (sel) => Lw.opcoes(sel, ativas(), (c) => `${c.nome} (${Lw.dinheiro(c.saldoCentavos)})`);
    ['#lanc-conta', '#tr-origem', '#tr-destino'].forEach(opcoesContas);
    if (ativas().length > 1) Lw.$('#tr-destino').selectedIndex = 1;
  }

  async function carregarContas() {
    contas = await Lw.listar(`${caminho}/contas`);
    desenharContas();
  }
  Lw.$('#ver-arquivadas').onchange = desenharContas;

  Lw.formulario('#form-conta', async (d) => {
    const saldo = Lw.paraCentavos(d.saldo || '0');
    if (saldo === null) { Lw.aviso('Saldo inicial inválido.', true); return false; }
    return await Lw.executar(async () => {
      await Lw.post(`${caminho}/contas`, { nome: d.nome.trim(), tipo: d.tipo, saldoInicialCentavos: saldo });
      await carregarContas();
    }, 'Conta criada.');
  });

  const arquivarConta = async (id, arquivada) => {
    const c = contas.find((x) => x.id === id);
    if (arquivada && !confirm(`Arquivar a conta "${c.nome}"? O histórico continua guardado.`)) return;
    await Lw.executar(async () => {
      await Lw.patch(`${caminho}/contas/${id}`, { arquivada, expectedRevision: c.revision });
      await carregarContas();
    }, arquivada ? 'Conta arquivada.' : 'Conta reativada.');
  };
  Lw.acoes('#lista-contas', { arquivar: (id) => arquivarConta(id, true), reativar: (id) => arquivarConta(id, false) });

  // ---------- Categorias ----------
  function desenharCategorias() {
    Lw.linhas('#lista-categorias', categorias, (c) => `<tr>
      <td>${Lw.esc(c.nome)}</td><td>${c.natureza === 'RECEITA' ? 'Receita' : 'Despesa'}</td>
      <td>${c.arquivada ? '<span class="badge lw-badge-alerta">Arquivada</span>' : '<span class="badge lw-badge">Ativa</span>'}</td>
      <td class="text-end text-nowrap">
        <button class="btn btn-sm btn-link" data-acao="renomear" data-id="${c.id}">Renomear</button>
        <button class="btn btn-sm btn-link ${c.arquivada ? '' : 'text-danger'}" data-acao="arquivar" data-id="${c.id}">${c.arquivada ? 'Reativar' : 'Arquivar'}</button>
      </td></tr>`, 'Nenhuma categoria ainda.');
    const natureza = new FormData(Lw.$('#form-lancamento')).get('natureza');
    Lw.opcoes('#lanc-categoria', categorias.filter((c) => !c.arquivada && c.natureza === natureza), (c) => c.nome, (c) => c.id, 'Sem categoria');
  }

  async function carregarCategorias() {
    categorias = await Lw.listar(`${caminho}/categorias`);
    desenharCategorias();
  }

  Lw.formulario('#form-categoria', async (d) => await Lw.executar(async () => {
    await Lw.post(`${caminho}/categorias`, { nome: d.nome.trim(), natureza: d.natureza });
    await carregarCategorias();
  }, 'Categoria criada.'));

  Lw.acoes('#lista-categorias', {
    renomear: async (id) => {
      const c = categorias.find((x) => x.id === id);
      const nome = prompt('Novo nome da categoria', c.nome)?.trim();
      if (!nome || nome === c.nome) return;
      await Lw.executar(async () => {
        await Lw.patch(`${caminho}/categorias/${id}`, { nome, expectedRevision: c.revision });
        await carregarCategorias();
      }, 'Categoria renomeada.');
    },
    arquivar: async (id) => {
      const c = categorias.find((x) => x.id === id);
      const arquivada = !c.arquivada;
      if (arquivada && !confirm(`Arquivar "${c.nome}"? Os lançamentos antigos continuam com ela.`)) return;
      await Lw.executar(async () => {
        await Lw.patch(`${caminho}/categorias/${id}`, { arquivada, expectedRevision: c.revision });
        await carregarCategorias();
      }, arquivada ? 'Categoria arquivada.' : 'Categoria reativada.');
    }
  });

  // ---------- Lançamentos ----------
  async function carregarLancamentos() {
    const busca = Lw.$('#busca').value.trim();
    lancamentos = await Lw.listar(`${caminho}/lancamentos?limit=100${busca ? '&busca=' + encodeURIComponent(busca) : ''}`);
    const nomeConta = Object.fromEntries(contas.map((c) => [c.id, c.nome]));
    const nomeCategoria = Object.fromEntries(categorias.map((c) => [c.id, c.nome]));
    lancamentos.sort((a, b) => String(b.competencia).localeCompare(a.competencia));
    Lw.linhas('#lista-lancamentos', lancamentos, (l) => {
      const receita = l.natureza === 'RECEITA';
      return `<tr>
        <td>${Lw.data(l.competencia)}<div class="lw-legenda">${Lw.esc(l.observacao || '')}</div></td>
        <td>${Lw.esc(nomeConta[l.contaId] || '')}</td><td>${Lw.esc(nomeCategoria[l.categoriaId] || '—')}</td>
        <td>${l.efetivacao ? 'Efetivado' : '<span class="badge lw-badge">Previsto</span>'}</td>
        <td class="text-end text-nowrap ${receita ? 'lw-pos' : 'lw-neg'}">${receita ? '+' : '-'} ${Lw.dinheiro(l.valorCentavos)}</td>
        <td class="text-end text-nowrap">
          <button class="btn btn-sm btn-link" data-acao="corrigir" data-id="${l.id}" title="Corrigir valor"><i class="bi bi-pencil"></i></button>
          <button class="btn btn-sm btn-link text-danger" data-acao="excluir" data-id="${l.id}" title="Excluir"><i class="bi bi-trash"></i></button>
        </td></tr>`;
    }, busca ? 'Nada encontrado com essa busca.' : 'Nenhum lançamento ainda.');
  }

  let temporizadorBusca;
  Lw.$('#busca').oninput = () => { clearTimeout(temporizadorBusca); temporizadorBusca = setTimeout(() => Lw.executar(carregarLancamentos), 350); };
  document.querySelectorAll('[name=natureza]').forEach((r) => (r.onchange = desenharCategorias));

  Lw.formulario('#form-lancamento', async (d) => {
    const valor = Lw.paraCentavos(d.valor);
    if (!valor || valor === '0') { Lw.aviso('Informe um valor maior que zero.', true); return false; }
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/lancamentos`, {
        contaId: d.contaId, natureza: d.natureza, valorCentavos: valor, competencia: d.data,
        efetivacao: d.efetivado ? d.data : null, categoriaId: d.categoriaId || null, observacao: d.observacao?.trim() || null
      });
      await carregarContas();
      await carregarLancamentos();
    }, 'Lançamento registrado.');
    if (ok) setTimeout(() => { Lw.$('#lanc-data').value = Lw.hoje(); desenharCategorias(); });
    return ok;
  });

  Lw.acoes('#lista-lancamentos', {
    excluir: async (id) => {
      const l = lancamentos.find((x) => x.id === id);
      if (!confirm(`Excluir o lançamento de ${Lw.dinheiro(l.valorCentavos)} (${Lw.data(l.competencia)})? Ele vai para a lixeira.`)) return;
      await Lw.executar(async () => {
        await Lw.post(`${caminho}/lancamentos/${id}/exclusoes`, { motivo: 'Excluído pelo dashboard web', expectedRevision: l.revision });
        await carregarContas();
        await carregarLancamentos();
      }, 'Lançamento excluído.');
    },
    corrigir: async (id) => {
      const l = lancamentos.find((x) => x.id === id);
      const texto = prompt('Novo valor (R$)', (Lw.centavos(l.valorCentavos) / 100).toFixed(2).replace('.', ','));
      if (texto === null) return;
      const valor = Lw.paraCentavos(texto);
      if (!valor) { Lw.aviso('Valor inválido.', true); return; }
      await Lw.executar(async () => {
        await Lw.patch(`${caminho}/lancamentos/${id}`, { valorCentavos: valor, observacao: l.observacao, expectedRevision: l.revision });
        await carregarContas();
        await carregarLancamentos();
      }, 'Lançamento corrigido. A versão anterior fica no histórico.');
    }
  });

  // ---------- Transferências (prévia e confirmação, como no WPF) ----------
  Lw.formulario('#form-transferencia', async (d) => {
    const valor = Lw.paraCentavos(d.valor), taxa = Lw.paraCentavos(d.taxa || '0');
    if (!valor || taxa === null) { Lw.aviso('Confira o valor e a taxa.', true); return false; }
    if (d.origemId === d.destinoId) { Lw.aviso('Escolha contas diferentes.', true); return false; }
    await Lw.executar(async () => {
      const p = await Lw.post(`${caminho}/transferencias/previas`, { origemId: d.origemId, destinoId: d.destinoId, valorCentavos: valor, taxaCentavos: taxa });
      const origem = contas.find((c) => c.id === d.origemId), destino = contas.find((c) => c.id === d.destinoId);
      previa = { ...p, origemId: d.origemId, destinoId: d.destinoId, data: d.data };
      Lw.$('#previa-texto').textContent = `Sai ${Lw.dinheiro(p.debitoCentavos)} de ${origem.nome} (${Lw.dinheiro(p.valorCentavos)} + taxa de ` +
        `${Lw.dinheiro(p.taxaCentavos)}) e entra ${Lw.dinheiro(p.valorCentavos)} em ${destino.nome}.`;
      Lw.$('#previa').classList.remove('d-none');
    });
    return false; // mantém os campos até confirmar
  });

  Lw.$('#confirmar-transferencia').onclick = async () => {
    if (!previa) return;
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/transferencias`, {
        origemId: previa.origemId, destinoId: previa.destinoId, valorCentavos: previa.valorCentavos, taxaCentavos: previa.taxaCentavos,
        data: previa.data, expectedRevision: previa.origemRevision, destinoRevision: previa.destinoRevision
      });
      await carregarContas();
    }, 'Transferência feita.');
    if (ok) { previa = null; Lw.$('#previa').classList.add('d-none'); Lw.$('#form-transferencia').reset(); Lw.$('#tr-data').value = Lw.hoje(); }
  };

  await Lw.executar(async () => {
    await carregarContas();
    await carregarCategorias();
    await carregarLancamentos();
  });
})();
