// Metas e orçamentos (igual ao WPF): criar meta, guardar dinheiro e definir limite por categoria no mês.
(async () => {
  const escopo = await Lw.iniciar('metas');
  if (!escopo) return;
  const caminho = Lw.caminho();
  const mes = Lw.hoje().slice(0, 7) + '-01';
  const nomeMes = new Date().toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' });
  Lw.$('#subtitulo').textContent = `${escopo.nome}: junte dinheiro para seus objetivos e controle os gastos por categoria.`;
  Lw.$('#titulo-orcamento').textContent = `Limites de ${nomeMes}`;
  let metas = [], meta = null;

  async function carregarMetas() {
    metas = await Lw.listar(`${caminho}/metas`);
    meta = metas.find((m) => m.id === meta?.id) || null;
    Lw.linhas('#lista-metas', metas, (m) => {
      const alvo = Lw.centavos(m.alvoCentavos), pct = alvo > 0 ? Math.min(100, Math.round(100 * Lw.centavos(m.guardadoCentavos) / alvo)) : 0;
      return `<tr data-id="${m.id}" class="${m.id === meta?.id ? 'selecionada' : ''}" style="cursor: pointer">
        <td>${Lw.esc(m.nome)}</td><td>${Lw.dinheiro(m.guardadoCentavos)}</td><td>${Lw.dinheiro(m.alvoCentavos)}</td>
        <td><div class="progress position-relative" style="height: 16px" role="progressbar" aria-valuenow="${pct}" aria-valuemin="0" aria-valuemax="100">
          <div class="progress-bar" style="width: ${pct}%"></div>
          <span class="position-absolute w-100 text-center" style="font-size: 11px; line-height: 16px">${pct}%</span></div></td>
        <td>${Lw.data(m.dataAlvo)}</td></tr>`;
    }, 'Nenhuma meta ainda.');
  }

  async function carregarOrcamentos() {
    const orcamentos = await Lw.listar(`${caminho}/orcamentos?mes=${mes}`);
    Lw.linhas('#lista-orcamentos', orcamentos, (o) => `<tr>
      <td>${Lw.esc(o.categoria)}</td><td>${Lw.dinheiro(o.gastoCentavos)}</td><td>${Lw.dinheiro(o.limiteCentavos)}</td>
      <td class="${o.alerta ? 'lw-neg' : ''}">${o.alerta ? 'Atenção: perto do limite' : 'Dentro do limite'}</td></tr>`, 'Nenhum limite neste mês.');
  }

  Lw.$('#lista-metas').onclick = (e) => {
    const linha = e.target.closest('tr[data-id]');
    if (!linha) return;
    meta = metas.find((m) => m.id === linha.dataset.id);
    document.querySelectorAll('#lista-metas tr').forEach((tr) => tr.classList.toggle('selecionada', tr === linha));
  };

  Lw.formulario('#form-meta', async (d) => {
    const alvo = Lw.paraCentavos(d.alvo);
    if (!alvo || alvo === '0') { Lw.aviso('Informe quanto quer juntar.', true); return false; }
    return await Lw.executar(async () => {
      await Lw.post(`${caminho}/metas`, { nome: d.nome.trim(), alvoCentavos: alvo, dataAlvo: d.data || null, modalidade: 'RESERVA_LOGICA' });
      await carregarMetas();
    }, 'Meta criada.');
  });

  Lw.$('#guardar').onclick = async () => {
    if (!meta) { Lw.aviso('Selecione uma meta na lista.', true); return; }
    const valor = Lw.paraCentavos(Lw.$('#valor-aporte').value);
    if (!valor || valor === '0') { Lw.aviso('Informe o valor.', true); return; }
    const ok = await Lw.executar(async () => {
      await Lw.post(`${caminho}/metas/${meta.id}/aportes`, { valorCentavos: valor, data: Lw.hoje(), origemId: null, destinoId: null });
      await carregarMetas();
    }, 'Valor guardado na meta.');
    if (ok) Lw.$('#valor-aporte').value = '';
  };

  Lw.formulario('#form-orcamento', async (d) => {
    const limite = Lw.paraCentavos(d.limite);
    if (!limite || limite === '0') { Lw.aviso('Informe o limite.', true); return false; }
    return await Lw.executar(async () => {
      await Lw.post(`${caminho}/orcamentos`, { categoriaId: d.categoriaId, mes, limiteCentavos: limite, alertaPercentual: 80 });
      await carregarOrcamentos();
    }, 'Limite salvo.');
  });

  await Lw.executar(async () => {
    const categorias = await Lw.listar(`${caminho}/categorias`);
    Lw.opcoes('#orc-categoria', categorias.filter((c) => !c.arquivada && c.natureza === 'DESPESA'), (c) => c.nome);
    await Promise.all([carregarMetas(), carregarOrcamentos()]);
  });
})();
