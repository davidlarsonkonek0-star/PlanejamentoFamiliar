// Convites e solicitações de entrada (quem administra aprova; quem quer entrar busca, usa código ou aceita convite).
(async () => {
  const escopo = await Lw.iniciar('convites');
  if (!escopo) return;
  const estados = { PENDENTE: 'Pendente', APROVADA: 'Aprovada', RECUSADA: 'Recusada', CANCELADA: 'Cancelada' };
  const selo = (e) => `<span class="badge ${e === 'APROVADA' ? 'lw-badge' : e === 'PENDENTE' ? 'text-bg-light' : 'lw-badge-alerta'}">${estados[e] || Lw.esc(e)}</span>`;
  let recebidas = [], minhas = [];

  // ---------- Administração da família escolhida ----------
  const admin = escopo.familiaId && Lw.ehAdmin();
  const caminho = Lw.caminho();

  async function carregarRecebidas() {
    recebidas = await Lw.listar(`${caminho}/solicitacoes-entrada`);
    Lw.linhas('#lista-recebidas', recebidas, (s) => `<tr>
      <td>${Lw.esc(s.email)}</td><td>${Lw.dataHora(s.criadaEm)}</td><td>${selo(s.estado)}</td>
      <td class="text-end text-nowrap">${s.estado === 'PENDENTE' ? `
        <button class="btn btn-sm btn-primary" data-acao="aprovar" data-id="${s.id}">Aprovar</button>
        <button class="btn btn-sm btn-link text-danger" data-acao="recusar" data-id="${s.id}">Recusar</button>` : ''}</td></tr>`,
    'Nenhum pedido de entrada.');
  }

  if (admin) {
    Lw.$('#area-admin').classList.remove('d-none');
    Lw.$('#nome-familia').textContent = escopo.nome;
    Lw.$('#atualizar').onclick = () => Lw.executar(carregarRecebidas);

    const decidir = async (id, aprovar) => {
      const s = recebidas.find((x) => x.id === id);
      await Lw.executar(async () => {
        await Lw.post(`${caminho}/solicitacoes-entrada/${id}/decisoes`, { acao: aprovar ? 'APROVAR' : 'RECUSAR', expectedRevision: s.revision });
        await carregarRecebidas();
      }, aprovar ? 'Entrada aprovada.' : 'Pedido recusado.');
    };
    Lw.acoes('#lista-recebidas', { aprovar: (id) => decidir(id, true), recusar: (id) => decidir(id, false) });

    Lw.formulario('#form-convite', async (d) => {
      let convite;
      const ok = await Lw.executar(async () => {
        convite = await Lw.post(`${caminho}/convites`, { email: d.email.trim(), papel: d.papel, codigo: null });
      }, 'Convite criado.');
      if (ok) {
        const c = convite.recurso ?? convite;
        const quadro = Lw.$('#convite-criado');
        quadro.innerHTML = `Passe estes dados para <strong>${Lw.esc(c.email)}</strong> (vale até ${Lw.dataHora(c.expiraEm)}):<br>
          Família: <code>${Lw.esc(escopo.familiaId)}</code><br>Convite: <code>${Lw.esc(c.id)}</code><br>Código: <code>${Lw.esc(c.codigo)}</code>`;
        quadro.classList.remove('d-none');
      }
      return ok;
    });

    Lw.$('#gerar-codigo').onclick = async () => {
      let info;
      const ok = await Lw.executar(async () => { info = await Lw.post(`${caminho}/codigos-entrada`, { codigo: null }); }, 'Código gerado.');
      if (!ok) return;
      const c = info.recurso ?? info;
      const quadro = Lw.$('#codigo-gerado');
      quadro.innerHTML = `Família: <code>${Lw.esc(escopo.familiaId)}</code><br>Código: <code>${Lw.esc(c.codigo)}</code><br>Vale até ${Lw.dataHora(c.expiraEm)}.`;
      quadro.classList.remove('d-none');
    };
  }

  // ---------- Entrar em uma família ----------
  async function carregarMinhas() {
    minhas = await Lw.listar('me/solicitacoes-entrada');
    Lw.linhas('#lista-minhas', minhas, (s) => `<tr>
      <td>${Lw.esc(s.familiaNome)}</td><td>${Lw.dataHora(s.criadaEm)}</td><td>${selo(s.estado)}</td>
      <td class="text-end">${s.estado === 'PENDENTE' ? `<button class="btn btn-sm btn-link text-danger" data-acao="cancelar" data-id="${s.id}">Cancelar pedido</button>` : ''}</td></tr>`,
    'Você não pediu para entrar em nenhuma família.');
  }

  Lw.acoes('#lista-minhas', {
    cancelar: async (id) => {
      const s = minhas.find((x) => x.id === id);
      if (!confirm(`Cancelar o pedido para ${s.familiaNome}?`)) return;
      await Lw.executar(async () => {
        await Lw.post(`familias/${s.familiaId}/solicitacoes-entrada/${id}/cancelamentos`, { expectedRevision: s.revision });
        await carregarMinhas();
      }, 'Pedido cancelado.');
    }
  });

  Lw.formulario('#form-busca', async (d) => {
    await Lw.executar(async () => {
      const resultado = await Lw.listar(`familias/descoberta?busca=${encodeURIComponent(d.busca.trim())}&limit=30`);
      Lw.$('#resultado-busca').innerHTML = resultado.length
        ? resultado.map((f) => `<li class="list-group-item d-flex justify-content-between align-items-center px-0" style="background: transparent">
            <span><i class="bi bi-people me-2"></i>${Lw.esc(f.apelido)}</span>
            <button class="btn btn-sm btn-outline-primary" data-acao="pedir" data-id="${f.id}">Pedir para entrar</button></li>`).join('')
        : '<li class="lw-vazio list-group-item px-0" style="background: transparent">Nenhuma família com esse apelido.</li>';
    });
    return false;
  });

  Lw.acoes('#resultado-busca', {
    pedir: async (id, botao) => {
      const ok = await Lw.executar(async () => { await Lw.post(`familias/${id}/solicitacoes-entrada/diretas`, {}); await carregarMinhas(); },
        'Pedido enviado para aprovação.');
      if (ok) { botao.disabled = true; botao.textContent = 'Pedido enviado'; }
    }
  });

  Lw.formulario('#form-codigo', async (d) => await Lw.executar(async () => {
    await Lw.post(`familias/${d.familiaId.trim()}/solicitacoes-entrada`, { codigo: d.codigo.trim() });
    await carregarMinhas();
  }, 'Pedido enviado. Agora é só esperar a aprovação.'));

  Lw.formulario('#form-aceite', async (d) => {
    const ok = await Lw.executar(() => Lw.post(`familias/${d.familiaId.trim()}/convites/${d.conviteId.trim()}/aceites`, { codigo: d.codigo.trim() }),
      'Convite aceito. Bem-vindo à família!');
    if (ok) setTimeout(() => location.reload(), 800); // a família nova aparece no seletor
    return ok;
  });

  await Lw.executar(async () => {
    await carregarMinhas();
    if (admin) await carregarRecebidas();
  });
})();
