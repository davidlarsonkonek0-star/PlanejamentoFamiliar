// Cartões e faturas (rotas /me/cartoes e /me/faturas), como CartoesFaturasViewModel do WPF.
(async () => {
  if (!await Lw.iniciar('cartoes')) return;
  let cartoes = [], contas = [], faturas = [], cartao = null, fatura = null;
  Lw.$('#compra-data').value = Lw.hoje();

  const situacoes = { ABERTA: 'Aberta', FECHADA: 'Fechada', QUITADA: 'Paga', PARCIALMENTE_PAGA: 'Parcial' };
  const emAberto = (f) => Lw.centavos(f.principalEmAbertoCentavos) + Lw.centavos(f.encargosEmAbertoCentavos);

  function desenharCartoes() {
    const alvo = Lw.$('#lista-cartoes');
    if (!cartoes.length) { alvo.innerHTML = '<div class="lw-vazio">Nenhum cartão. Crie um ao lado.</div>'; return; }
    alvo.innerHTML = cartoes.map((c) => {
      const limite = Lw.centavos(c.limiteCentavos), livre = Lw.centavos(c.limiteDisponivelCentavos);
      const uso = limite > 0 ? Math.round(100 * (limite - livre) / limite) : 0;
      return `<div class="col-md-6">
        <div class="lw-card mb-0 h-100 ${c.id === cartao?.id ? 'border-2' : ''}" style="${c.id === cartao?.id ? 'border-color: var(--lw-accent)' : ''}">
          <div class="d-flex justify-content-between align-items-start">
            <div><div class="fw-bold"><i class="bi bi-credit-card me-1"></i>${Lw.esc(c.nome)}</div>
              <div class="lw-legenda">Fecha dia ${c.diaFechamento} · vence dia ${c.diaVencimento}</div></div>
            <div class="dropdown">
              <button class="btn btn-sm btn-link" data-bs-toggle="dropdown" aria-label="Opções"><i class="bi bi-three-dots-vertical"></i></button>
              <ul class="dropdown-menu dropdown-menu-end"><li><button class="dropdown-item text-danger" data-acao="arquivar" data-id="${c.id}">Arquivar cartão</button></li></ul>
            </div>
          </div>
          <div class="d-flex justify-content-between small mt-3"><span>Disponível ${Lw.dinheiro(livre)}</span><span class="lw-legenda">de ${Lw.dinheiro(limite)}</span></div>
          <div class="progress mt-1" style="height: 6px" role="progressbar" aria-valuenow="${uso}" aria-valuemin="0" aria-valuemax="100"><div class="progress-bar" style="width: ${uso}%"></div></div>
          <button class="btn btn-sm btn-outline-primary mt-3" data-acao="abrir" data-id="${c.id}">Ver faturas</button>
        </div></div>`;
    }).join('');
  }

  function desenharFatura() {
    Lw.$('#nome-cartao').textContent = cartao ? `· ${cartao.nome}` : '';
    Lw.opcoes('#seletor-fatura', faturas, (f) => `${Lw.data(f.vencimento).slice(3)} · ${situacoes[f.situacao] || f.situacao}`);
    if (fatura) Lw.$('#seletor-fatura').value = fatura.id;
    const caixa = (rotulo, valor) => `<div class="col-6 col-md-3"><div class="lw-kpi"><div class="rotulo">${rotulo}</div><div class="fw-bold">${valor}</div></div></div>`;
    Lw.$('#resumo-fatura').innerHTML = fatura
      ? caixa('Fecha em', Lw.data(fatura.fechamento)) + caixa('Vence em', Lw.data(fatura.vencimento)) +
        caixa('Situação', situacoes[fatura.situacao] || fatura.situacao) + caixa('Em aberto', Lw.dinheiro(emAberto(fatura)))
      : '';
    Lw.linhas('#itens-fatura', fatura?.itens ?? [], (i) => `<tr>
      <td>${Lw.esc(i.descricao)}</td><td>${i.numero}</td><td class="text-end">${Lw.dinheiro(i.principalCentavos)}</td>
      <td class="text-end">${Lw.dinheiro(i.pagoCentavos)}</td><td class="text-end">${Lw.dinheiro(i.estornadoCentavos)}</td>
      <td class="text-end"><button class="btn btn-sm btn-link text-danger" data-acao="cancelar" data-id="${i.id}" title="Cancelar desta parcela em diante">Cancelar restante</button></td></tr>`,
    cartao ? 'Nenhuma compra nesta fatura.' : 'Escolha um cartão para ver as faturas.');
    Lw.$('#fechar-fatura').disabled = !fatura || fatura.situacao !== 'ABERTA';
    if (fatura) Lw.$('#pag-valor').placeholder = (emAberto(fatura) / 100).toFixed(2).replace('.', ',');
  }

  async function carregarFaturas() {
    const selecionada = fatura?.id;
    faturas = cartao ? (await Lw.listar(`me/cartoes/${cartao.id}/faturas`)).sort((a, b) => String(b.vencimento).localeCompare(a.vencimento)) : [];
    // Abre a fatura em aberto que vence primeiro
    fatura = faturas.find((f) => f.id === selecionada) || faturas.findLast((f) => f.situacao !== 'QUITADA') || faturas[0] || null;
    desenharFatura();
  }

  async function carregar() {
    contas = (await Lw.listar('me/contas')).filter((c) => !c.arquivada);
    Lw.opcoes('#pag-conta', contas, (c) => `${c.nome} (${Lw.dinheiro(c.saldoCentavos)})`);
    cartoes = (await Lw.listar('me/cartoes')).filter((c) => !c.arquivado);
    cartao = cartoes.find((c) => c.id === cartao?.id) || cartoes[0] || null;
    desenharCartoes();
    await carregarFaturas();
  }

  Lw.$('#seletor-fatura').onchange = (e) => { fatura = faturas.find((f) => f.id === e.target.value); desenharFatura(); };

  Lw.acoes('#lista-cartoes', {
    abrir: async (id) => { cartao = cartoes.find((c) => c.id === id); fatura = null; desenharCartoes(); await Lw.executar(carregarFaturas); },
    arquivar: async (id) => {
      const c = cartoes.find((x) => x.id === id);
      if (!confirm(`Arquivar o cartão ${c.nome}? As faturas continuam no histórico.`)) return;
      await Lw.executar(async () => { await Lw.post(`me/cartoes/${id}/arquivamentos`, { expectedRevision: c.revision }); await carregar(); }, 'Cartão arquivado.');
    }
  });

  Lw.acoes('#itens-fatura', {
    cancelar: async (id) => {
      const item = fatura.itens.find((i) => i.id === id);
      const motivo = prompt(`Cancelar "${item.descricao}" da parcela ${item.numero} em diante. Motivo:`)?.trim();
      if (!motivo) return;
      await Lw.executar(async () => {
        await Lw.post(`me/cartoes/${cartao.id}/compras/${item.compraId}/parcelas/cancelamentos`, { aPartirDaParcela: item.numero, motivo });
        await carregar();
      }, 'Parcelas canceladas.');
    }
  });

  Lw.$('#fechar-fatura').onclick = async () => {
    if (!fatura || !confirm('Fechar esta fatura? Novas compras vão para a próxima.')) return;
    await Lw.executar(async () => { await Lw.post(`me/faturas/${fatura.id}/fechamentos`, { expectedRevision: fatura.revision }); await carregarFaturas(); }, 'Fatura fechada.');
  };

  Lw.formulario('#form-cartao', async (d) => {
    const limite = Lw.paraCentavos(d.limite), fecha = Number(d.fecha), vence = Number(d.vence);
    if (!limite || !(fecha >= 1 && fecha <= 28) || !(vence >= 1 && vence <= 28)) { Lw.aviso('Confira o limite e os dias (1 a 28).', true); return false; }
    return await Lw.executar(async () => {
      await Lw.post('me/cartoes', { nome: d.nome.trim(), limiteCentavos: limite, diaFechamento: fecha, diaVencimento: vence });
      await carregar();
    }, 'Cartão criado.');
  });

  Lw.formulario('#form-compra', async (d) => {
    if (!cartao) { Lw.aviso('Crie ou escolha um cartão primeiro.', true); return false; }
    const valor = Lw.paraCentavos(d.valor), parcelas = Number(d.parcelas) || 1;
    if (!valor || parcelas < 1 || parcelas > 48) { Lw.aviso('Confira o valor e as parcelas (1 a 48).', true); return false; }
    const ok = await Lw.executar(async () => {
      await Lw.post(`me/cartoes/${cartao.id}/compras`, { descricao: d.descricao.trim(), principalCentavos: valor, dataCompra: d.data, parcelas });
      await carregar();
    }, parcelas === 1 ? 'Compra lançada.' : `Compra lançada em ${parcelas}x.`);
    if (ok) setTimeout(() => (Lw.$('#compra-data').value = Lw.hoje()));
    return ok;
  });

  Lw.formulario('#form-pagamento', async (d) => {
    if (!fatura) { Lw.aviso('Escolha uma fatura.', true); return false; }
    const valor = Lw.centavos(Lw.paraCentavos(d.valor));
    if (!valor) { Lw.aviso('Informe o valor do pagamento.', true); return false; }
    const conta = contas.find((c) => c.id === d.contaId);
    const encargos = Math.min(valor, Lw.centavos(fatura.encargosEmAbertoCentavos));
    return await Lw.executar(async () => {
      await Lw.post(`me/faturas/${fatura.id}/pagamentos`, {
        contaId: conta.id, principalCentavos: String(valor - encargos), encargosCentavos: String(encargos),
        data: Lw.hoje(), expectedRevision: fatura.revision, contaRevision: conta.revision
      });
      await carregar();
    }, 'Pagamento registrado.');
  });

  Lw.formulario('#form-encargo', async (d) => {
    if (!fatura) { Lw.aviso('Escolha uma fatura.', true); return false; }
    const valor = Lw.paraCentavos(d.valor);
    if (!valor) { Lw.aviso('Valor do encargo inválido.', true); return false; }
    return await Lw.executar(async () => {
      await Lw.post(`me/faturas/${fatura.id}/encargos`, { descricao: d.descricao.trim(), valorCentavos: valor, data: Lw.hoje(), expectedRevision: fatura.revision });
      await carregarFaturas();
    }, 'Encargo lançado.');
  });

  await Lw.executar(carregar);
})();
