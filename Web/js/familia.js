// Família: membros e papéis, busca pública, sair e criar família.
(async () => {
  const escopo = await Lw.iniciar('familia');
  if (!escopo) return;
  const papeis = { RESPONSAVEL: 'Responsável', ADMINISTRADOR: 'Administrador', INTEGRANTE: 'Membro' };
  const eu = sessionStorage.getItem('lw.usuarioId');
  let membros = [], descoberta = null;

  Lw.formulario('#form-familia', async (d) => {
    let criada;
    const ok = await Lw.executar(async () => {
      criada = await Lw.post('familias', { nome: d.nome.trim(), fusoHorario: Intl.DateTimeFormat().resolvedOptions().timeZone || 'America/Sao_Paulo' });
    }, 'Família criada.');
    if (ok) {
      const f = criada.recurso;
      Lw.escopo = { nome: f.nome, familiaId: f.id, papel: 'RESPONSAVEL' };
      setTimeout(() => location.reload(), 600);
    }
    return ok;
  });

  if (!escopo.familiaId) { Lw.$('#sem-familia').classList.remove('d-none'); return; }
  Lw.$('#com-familia').classList.remove('d-none');
  const caminho = Lw.caminho();
  const admin = Lw.ehAdmin();
  const responsavel = escopo.papel === 'RESPONSAVEL';

  async function carregarMembros() {
    const [integrantes, rotulos] = await Promise.all([
      Lw.listar(`${caminho}/integrantes`),
      Lw.listar(`${caminho}/integrantes/rotulos`).catch(() => [])
    ]);
    const nomes = Object.fromEntries(rotulos.map((r) => [r.identidadeId, r.rotulo]));
    membros = integrantes.map((m) => ({ ...m, nome: nomes[m.identidadeId] || 'Integrante' }));
    Lw.$('#kpi-total').textContent = membros.length;
    Lw.$('#kpi-ativos').textContent = membros.filter((m) => m.ativo).length;

    Lw.linhas('#lista-membros', membros, (m) => {
      const podeMudar = responsavel && m.ativo && m.papel !== 'RESPONSAVEL' && m.identidadeId !== eu;
      return `<tr>
        <td><div class="d-flex align-items-center gap-2">
          <span class="rounded-circle d-inline-flex align-items-center justify-content-center fw-bold" style="width:32px;height:32px;background:var(--lw-soft-accent);color:var(--lw-accent)">${Lw.esc(m.nome.charAt(0).toUpperCase())}</span>
          <span>${Lw.esc(m.nome)}${m.identidadeId === eu ? ' <span class="lw-legenda">(você)</span>' : ''}</span></div></td>
        <td>${podeMudar
          ? `<select class="form-select form-select-sm w-auto" data-papel="${m.identidadeId}" aria-label="Papel de ${Lw.esc(m.nome)}">
              <option value="ADMINISTRADOR"${m.papel === 'ADMINISTRADOR' ? ' selected' : ''}>Administrador</option>
              <option value="INTEGRANTE"${m.papel === 'INTEGRANTE' ? ' selected' : ''}>Membro</option></select>`
          : papeis[m.papel] || m.papel}</td>
        <td>${m.ativo ? '<span class="badge lw-badge">Ativo</span>' : '<span class="badge lw-badge-alerta">Inativo</span>'}</td>
        <td></td></tr>`;
    }, 'Nenhum membro.');
  }

  Lw.$('#lista-membros').addEventListener('change', async (e) => {
    const id = e.target.dataset.papel;
    if (!id) return;
    const m = membros.find((x) => x.identidadeId === id);
    await Lw.executar(async () => {
      await Lw.patch(`${caminho}/integrantes/${id}`, { papel: e.target.value, expectedRevision: m.revision });
    }, 'Papel alterado.');
    await Lw.executar(carregarMembros);
  });

  async function carregarDescoberta() {
    if (!admin) { Lw.$('#secao-descoberta').classList.add('d-none'); return; }
    descoberta = await Lw.get(`${caminho}/descoberta`);
    Lw.$('#desc-ativa').checked = !!descoberta.ativa;
    Lw.$('#desc-apelido').value = descoberta.apelido || '';
  }

  Lw.formulario('#form-descoberta', async (d) => {
    await Lw.executar(async () => {
      await Lw.patch(`${caminho}/descoberta`, { ativa: !!d.ativa, apelido: d.apelido?.trim() || null, expectedRevision: descoberta?.revision });
      await carregarDescoberta();
    }, 'Busca atualizada.');
    return false;
  });

  Lw.$('#sair-familia').onclick = async () => {
    const meu = membros.find((m) => m.identidadeId === eu);
    if (!confirm(`Sair da família ${escopo.nome}?`)) return;
    const ok = await Lw.executar(() => Lw.post(`${caminho}/saida`, { expectedRevision: meu?.revision }), 'Você saiu da família.');
    if (ok) { Lw.escopo = { nome: 'Pessoal', familiaId: null, papel: null }; setTimeout(() => location.reload(), 600); }
  };

  Lw.$('#info-nome').textContent = escopo.nome;
  Lw.$('#info-papel').textContent = papeis[escopo.papel] || escopo.papel;

  await Lw.executar(async () => {
    const familias = await Lw.listar('familias');
    Lw.$('#info-fuso').textContent = familias.find((f) => f.familia.id === escopo.familiaId)?.familia.fusoHorario || '—';
    const caixa = await Lw.get(`${caminho}/caixa`);
    Lw.$('#kpi-saldo').textContent = Lw.dinheiro(caixa.saldoCentavos);
    Lw.$('#kpi-abertos').textContent = Lw.dinheiro(caixa.compromissosAbertosCentavos);
    await Promise.all([carregarMembros(), carregarDescoberta()]);
  });
})();
