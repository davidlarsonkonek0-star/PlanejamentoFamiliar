// Casa: caixa da família, compromissos (pagar pelo caixa ou com conta pessoal, cancelar) e reembolsos.
(async () => {
  const escopo = await Lw.iniciar('casa', { exigeFamilia: true });
  if (!escopo) return;
  const caminho = Lw.caminho();
  Lw.$('#subtitulo').textContent = `${escopo.nome}: caixa da família, compromissos e reembolsos.`;
  Lw.$('#comp-venc').value = Lw.hoje();

  let compromissos = [], reembolsos = [], contasCasa = [], contasPessoais = [], nomes = {}, alvo = null;
  const modal = bootstrap.Modal.getOrCreateInstance('#modal-pagar');
  const situacoes = { PREVISTO: 'Em aberto', PARCIALMENTE_PAGO: 'Parcial', QUITADO: 'Pago', CANCELADO_RESTANTE: 'Cancelado' };
  const aberto = (c) => ['PREVISTO', 'PARCIALMENTE_PAGO'].includes(c.situacao);

  function desenharCompromissos() {
    const lista = Lw.$('#filtro').value === 'abertos' ? compromissos.filter(aberto) : compromissos;
    Lw.linhas('#lista-compromissos', lista, (c) => `<tr>
      <td>${Lw.esc(c.nome)}</td><td>${Lw.data(c.vencimento)}</td>
      <td class="text-end">${Lw.dinheiro(c.valorCentavos)}</td><td class="text-end">${Lw.dinheiro(c.abertoCentavos)}</td>
      <td><span class="badge ${c.situacao === 'QUITADO' ? 'lw-badge' : c.situacao === 'CANCELADO_RESTANTE' ? 'lw-badge-alerta' : 'text-bg-light'}">${situacoes[c.situacao] || c.situacao}</span></td>
      <td class="text-end text-nowrap">${aberto(c) ? `
        <button class="btn btn-sm btn-outline-primary" data-acao="pagar" data-id="${c.id}">Pagar</button>
        <button class="btn btn-sm btn-link text-danger" data-acao="cancelar" data-id="${c.id}">Cancelar</button>` : ''}</td></tr>`,
    'Nenhum compromisso em aberto.');
  }

  async function carregar() {
    const [caixa, comps, rbs, casa, pessoais, rotulos] = await Promise.all([
      Lw.get(`${caminho}/caixa`),
      Lw.listar(`${caminho}/compromissos?limit=100`),
      Lw.listar(`${caminho}/reembolsos`).catch(() => []),
      Lw.listar(`${caminho}/contas`),
      Lw.listar('me/contas'),
      Lw.listar(`${caminho}/integrantes/rotulos`).catch(() => [])
    ]);
    Lw.$('#kpi-saldo').textContent = Lw.dinheiro(caixa.saldoCentavos);
    Lw.$('#kpi-abertos').textContent = Lw.dinheiro(caixa.compromissosAbertosCentavos);
    Lw.$('#kpi-reembolsos').textContent = Lw.dinheiro(caixa.reembolsosDevidosCentavos);
    compromissos = comps.sort((a, b) => String(a.vencimento).localeCompare(b.vencimento));
    reembolsos = rbs;
    contasCasa = casa.filter((c) => !c.arquivada);
    contasPessoais = pessoais.filter((c) => !c.arquivada);
    nomes = Object.fromEntries(rotulos.map((r) => [r.identidadeId, r.rotulo || 'Integrante']));

    desenharCompromissos();
    Lw.$('#contas-casa').innerHTML = contasCasa.length
      ? contasCasa.map((c) => `<li class="d-flex justify-content-between py-1"><span>${Lw.esc(c.nome)}</span><span class="${c.saldoNegativo ? 'lw-neg' : ''}">${Lw.dinheiro(c.saldoCentavos)}</span></li>`).join('')
      : '<li class="lw-vazio">Nenhuma conta da Casa ainda.</li>';
    Lw.linhas('#lista-reembolsos', reembolsos, (r) => `<tr>
      <td>${Lw.esc(nomes[r.beneficiarioId] || 'Integrante')}</td><td class="text-end">${Lw.dinheiro(r.principalCentavos)}</td>
      <td class="text-end">${Lw.dinheiro(r.quitadoCentavos)}</td><td class="text-end lw-neg">${Lw.dinheiro(r.devidoCentavos)}</td>
      <td class="text-end">${Lw.centavos(r.devidoCentavos) > 0 && Lw.ehAdmin() ? `<button class="btn btn-sm btn-outline-primary" data-acao="quitar" data-id="${r.id}">Devolver</button>` : ''}</td></tr>`,
    'Nenhum reembolso pendente.');
  }

  // ---------- Modal de pagamento ----------
  function trocarOrigem() {
    const pessoal = Lw.$('#origem-pessoal').checked && alvo?.tipo === 'compromisso';
    Lw.opcoes('#pagar-conta', pessoal ? contasPessoais : contasCasa, (c) => `${c.nome} (${Lw.dinheiro(c.saldoCentavos)})`);
    Lw.$('#pagar-classificacao').classList.toggle('d-none', !pessoal);
  }
  document.querySelectorAll('[name=origem]').forEach((r) => (r.onchange = trocarOrigem));

  function abrirModal(novoAlvo, titulo, descricao, valorCentavos) {
    alvo = novoAlvo;
    Lw.$('#form-pagar').reset();
    Lw.$('#modal-pagar-titulo').textContent = titulo;
    Lw.$('#pagar-descricao').textContent = descricao;
    Lw.$('#pagar-origem').classList.toggle('d-none', alvo.tipo !== 'compromisso');
    Lw.$('#pagar-valor').value = (Lw.centavos(valorCentavos) / 100).toFixed(2).replace('.', ',');
    trocarOrigem();
    modal.show();
  }

  Lw.formulario('#form-pagar', async (d) => {
    const valor = Lw.paraCentavos(d.valor);
    if (!valor || valor === '0') { Lw.aviso('Informe o valor.', true); return false; }
    const item = alvo.item;
    let acao, sucesso;
    if (alvo.tipo === 'reembolso') {
      const conta = contasCasa.find((c) => c.id === d.contaId);
      acao = () => Lw.post(`${caminho}/reembolsos/${item.id}/quitacoes`,
        { contaId: d.contaId, valorCentavos: valor, data: Lw.hoje(), expectedRevision: item.revision, contaRevision: conta?.revision });
      sucesso = 'Reembolso devolvido.';
    } else if (d.origem === 'pessoal') {
      const conta = contasPessoais.find((c) => c.id === d.contaId);
      acao = () => Lw.post(`${caminho}/pagamentos`, {
        contaId: d.contaId, compromissoId: item.id, classificacao: d.classificacao, valorCentavos: valor,
        data: Lw.hoje(), expectedRevision: item.revision, contaRevision: conta?.revision
      });
      sucesso = d.classificacao === 'REEMBOLSAVEL' ? 'Pagamento registrado. A Casa vai te devolver.' : 'Pagamento registrado.';
    } else {
      acao = () => Lw.post(`${caminho}/compromissos/${item.id}/pagamentos`, { contaId: d.contaId, valorCentavos: valor, data: Lw.hoje() });
      sucesso = 'Pagamento registrado.';
    }
    const ok = await Lw.executar(async () => { await acao(); modal.hide(); await carregar(); }, sucesso);
    return ok;
  });

  Lw.acoes('#lista-compromissos', {
    pagar: (id) => {
      const c = compromissos.find((x) => x.id === id);
      abrirModal({ tipo: 'compromisso', item: c }, `Pagar ${c.nome}`, `Em aberto: ${Lw.dinheiro(c.abertoCentavos)} · vence ${Lw.data(c.vencimento)}`, c.abertoCentavos);
    },
    cancelar: async (id) => {
      const c = compromissos.find((x) => x.id === id);
      const motivo = prompt(`Cancelar o restante de "${c.nome}". Motivo:`)?.trim();
      if (!motivo) return;
      await Lw.executar(async () => {
        await Lw.post(`compromissos/${id}/cancelamentos`, { familiaId: escopo.familiaId, motivo, expectedRevision: c.revision });
        await carregar();
      }, 'Compromisso cancelado.');
    }
  });

  Lw.acoes('#lista-reembolsos', {
    quitar: (id) => {
      const r = reembolsos.find((x) => x.id === id);
      abrirModal({ tipo: 'reembolso', item: r }, 'Devolver reembolso',
        `${nomes[r.beneficiarioId] || 'Integrante'} ainda tem ${Lw.dinheiro(r.devidoCentavos)} a receber. Sai de uma conta da Casa.`, r.devidoCentavos);
    }
  });

  Lw.$('#filtro').onchange = desenharCompromissos;

  Lw.formulario('#form-compromisso', async (d) => {
    const valor = Lw.paraCentavos(d.valor);
    if (!valor || valor === '0') { Lw.aviso('Informe o valor.', true); return false; }
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/compromissos`, { nome: d.nome.trim(), valorCentavos: valor, vencimento: d.vencimento, atribuidoId: null });
      await carregar();
    }, 'Compromisso cadastrado.');
    if (ok) setTimeout(() => (Lw.$('#comp-venc').value = Lw.hoje()));
    return ok;
  });

  await Lw.executar(carregar);
})();
