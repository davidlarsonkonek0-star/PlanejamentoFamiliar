// Planejamento (igual ao WPF): projeção por horizonte e, na família, contas que se repetem e suas ocorrências.
(async () => {
  const escopo = await Lw.iniciar('planejamento');
  if (!escopo) return;
  const caminho = Lw.caminho();
  Lw.$('#subtitulo').textContent = escopo.familiaId
    ? `${escopo.nome}: quanto a Casa vai ter nos próximos dias e as contas que se repetem.`
    : 'Pessoal: quanto você vai ter nos próximos dias.';

  const situacoes = { PREVISTO: 'Em aberto', PARCIALMENTE_PAGO: 'Parcial', QUITADO: 'Pago', CANCELADO_RESTANTE: 'Cancelado' };
  const emAberto = (o) => ['PREVISTO', 'PARCIALMENTE_PAGO'].includes(o.situacao);
  let recorrencias = [], recorrencia = null, ocorrencia = null;

  // ---------- Projeção ----------
  const p = await Lw.get(`${caminho}/projecao`).catch((e) => { Lw.aviso(e.message, true); return null; });
  if (p) {
    Lw.$('#saldo-atual').textContent = Lw.dinheiro(p.saldoAtualCentavos);
    Lw.$('#horizontes').innerHTML = (p.horizontes ?? []).map((h) => `<div class="col-md">
      <div class="rounded-3 p-3 h-100" style="background: var(--lw-surface-alt)">
        <div class="fw-bold">${h.dias} dias</div>
        <div class="lw-legenda mt-2">Saldo seguro</div>
        <div class="fs-5 fw-bold" style="color: var(--lw-accent)">${Lw.dinheiro(h.saldoSeguroCentavos)}</div>
        <div class="lw-legenda mt-2">Projetado: ${Lw.dinheiro(h.saldoProjetadoCentavos)}</div>
        <div class="lw-legenda">A receber: ${Lw.dinheiro(h.receitasPrevistasCentavos)}</div>
        <div class="lw-legenda">A pagar: ${Lw.dinheiro(h.compromissosAbertosCentavos)}</div>
      </div></div>`).join('');
  }

  if (!escopo.familiaId) { Lw.$('#sem-familia').classList.remove('d-none'); return; }
  Lw.$('#com-familia').classList.remove('d-none');
  Lw.$('#rec-primeiro').value = Lw.hoje();

  // ---------- Recorrências e ocorrências ----------
  function desenharOcorrencias() {
    const ocorrencias = recorrencia?.ocorrencias ?? [];
    Lw.linhas('#lista-ocorrencias', ocorrencias, (o) => `<tr data-id="${o.id}" class="${o.id === ocorrencia?.id ? 'selecionada' : ''}" style="cursor: pointer">
      <td>${Lw.data(o.vencimento)}</td><td>${Lw.dinheiro(o.valorCentavos)}</td><td>${situacoes[o.situacao] || Lw.esc(o.situacao)}</td></tr>`,
    recorrencia ? 'Sem ocorrências.' : 'Escolha uma recorrência.');
  }

  function desenharRecorrencias() {
    Lw.linhas('#lista-recorrencias', recorrencias, (r) => `<tr data-id="${r.id}" class="${r.id === recorrencia?.id ? 'selecionada' : ''}" style="cursor: pointer">
      <td>${Lw.esc(r.nome)}</td><td>Todo dia ${r.diaAncora}</td><td>${(r.ocorrencias ?? []).filter(emAberto).length}</td>
      <td>${r.cancelada ? 'Cancelada' : 'Ativa'}</td></tr>`, 'Nenhuma conta que se repete.');
    desenharOcorrencias();
  }

  async function carregar() {
    recorrencias = await Lw.listar(`${caminho}/recorrencias`);
    recorrencia = recorrencias.find((r) => r.id === recorrencia?.id) || null;
    ocorrencia = recorrencia?.ocorrencias?.find((o) => o.id === ocorrencia?.id) || null;
    desenharRecorrencias();
  }

  Lw.$('#lista-recorrencias').onclick = (e) => {
    const linha = e.target.closest('tr[data-id]');
    if (!linha) return;
    recorrencia = recorrencias.find((r) => r.id === linha.dataset.id);
    ocorrencia = null;
    desenharRecorrencias();
  };
  Lw.$('#lista-ocorrencias').onclick = (e) => {
    const linha = e.target.closest('tr[data-id]');
    if (!linha) return;
    ocorrencia = recorrencia.ocorrencias.find((o) => o.id === linha.dataset.id);
    Lw.$('#novo-valor').value = (Lw.centavos(ocorrencia.valorCentavos) / 100).toFixed(2).replace('.', ',');
    desenharOcorrencias();
  };

  const revisoes = (r) => Object.fromEntries((r.ocorrencias ?? []).map((o) => [o.id, o.revision]));

  Lw.formulario('#form-recorrencia', async (d) => {
    const valor = Lw.paraCentavos(d.valor), quantidade = Number(d.quantidade);
    if (!valor || valor === '0' || !(quantidade >= 1)) { Lw.aviso('Confira o valor e os meses.', true); return false; }
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/recorrencias`, { nome: d.nome.trim(), valorCentavos: valor, primeiroVencimento: d.primeiro, quantidade });
      await carregar();
    }, 'Recorrência criada.');
    if (ok) setTimeout(() => (Lw.$('#rec-primeiro').value = Lw.hoje()));
    return ok;
  });

  Lw.$('#cancelar').onclick = async () => {
    const motivo = Lw.$('#motivo').value.trim();
    if (!recorrencia) { Lw.aviso('Escolha uma recorrência.', true); return; }
    if (!motivo) { Lw.aviso('Informe o motivo.', true); return; }
    if (!confirm(`Cancelar as próximas ocorrências de "${recorrencia.nome}"?`)) return;
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/recorrencias/${recorrencia.id}/cancelamentos`, { motivo, expectedRevision: recorrencia.revision, ocorrenciaRevisions: revisoes(recorrencia) });
      await carregar();
    }, 'Recorrência cancelada.');
    if (ok) Lw.$('#motivo').value = '';
  };

  Lw.$('#salvar-ocorrencia').onclick = async () => {
    if (!recorrencia || !ocorrencia) { Lw.aviso('Escolha uma ocorrência.', true); return; }
    const valor = Lw.paraCentavos(Lw.$('#novo-valor').value);
    if (!valor || valor === '0') { Lw.aviso('Novo valor inválido.', true); return; }
    await Lw.executar(async () => {
      await Lw.patch(`${caminho}/recorrencias/${recorrencia.id}/ocorrencias/${ocorrencia.id}`,
        { valorCentavos: valor, expectedRevision: recorrencia.revision, ocorrenciaRevisions: revisoes(recorrencia) });
      await carregar();
    }, 'Ocorrência atualizada.');
  };

  await Lw.executar(carregar);
})();
