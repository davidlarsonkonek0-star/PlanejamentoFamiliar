// Meu perfil (igual ao WPF): cartão do perfil, informações pessoais, informações da conta e segurança.
(async () => {
  if (!await Lw.iniciar('perfil')) return;
  let perfil = null, foto = null, email = '';
  const meuDispositivo = sessionStorage.getItem('lw.dispositivoId');

  function desenharCartao() {
    const nome = Lw.$('#nome').value.trim() || perfil?.nome || email;
    Lw.$('#cartao-nome').textContent = nome;
    Lw.$('#cartao-email').textContent = email;
    const avatar = Lw.$('#avatar');
    avatar.innerHTML = foto
      ? `<img src="data:${foto.tipo};base64,${foto.base64}" alt="Sua foto" class="w-100 h-100 object-fit-cover">`
      : Lw.esc((nome || 'U').charAt(0).toUpperCase());
    Lw.$('#remover-foto').classList.toggle('d-none', !foto);
  }

  async function carregarPerfil() {
    perfil = await Lw.get('me/perfil');
    foto = perfil.foto;
    Lw.$('#nome').value = perfil.nome || '';
    Lw.$('#apelido').value = perfil.apelido || '';
  }

  async function salvar() {
    const resposta = await Lw.put('me/perfil', {
      nome: Lw.$('#nome').value.trim() || null, apelido: Lw.$('#apelido').value.trim() || null, foto, expectedRevision: perfil.revision
    });
    perfil = resposta?.recurso ?? resposta;
    if (perfil?.revision === undefined) await carregarPerfil();
    desenharCartao();
  }

  Lw.formulario('#form-perfil', async () => { await Lw.executar(salvar, 'Alterações salvas.'); return false; });

  async function trocarFoto(nova, mensagem) {
    const anterior = foto;
    foto = nova;
    desenharCartao();
    if (!await Lw.executar(salvar, mensagem)) { foto = anterior; desenharCartao(); }
  }

  Lw.$('#arquivo-foto').onchange = async (e) => {
    const arquivo = e.target.files[0];
    e.target.value = '';
    if (!arquivo) return;
    if (!['image/png', 'image/jpeg'].includes(arquivo.type)) { Lw.aviso('Use uma imagem PNG ou JPG.', true); return; }
    if (arquivo.size > 512 * 1024) { Lw.aviso('A foto deve ter até 512 KB.', true); return; }
    const base64 = await new Promise((ok) => {
      const leitor = new FileReader();
      leitor.onload = () => ok(String(leitor.result).split(',')[1]);
      leitor.readAsDataURL(arquivo);
    });
    await trocarFoto({ tipo: arquivo.type, base64 }, 'Foto atualizada.');
  };
  Lw.$('#remover-foto').onclick = () => confirm('Remover sua foto?') && trocarFoto(null, 'Foto removida.');

  async function carregarAparelhos() {
    const acessos = await Lw.get('me/dispositivos');
    const dispositivos = acessos?.dispositivos?.itens ?? [];
    const datas = dispositivos.map((d) => d.criadoEm).sort();
    Lw.$('#info-desde').textContent = datas.length ? Lw.dataHora(datas[0]).slice(0, 10) : '—';
    Lw.linhas('#lista-dispositivos', dispositivos, (d) => `<tr>
      <td>${Lw.esc(d.nome)}${d.id === meuDispositivo ? ' <span class="badge lw-badge ms-1">Este navegador</span>' : ''}</td>
      <td>${Lw.dataHora(d.criadoEm)}</td>
      <td>${d.revogadoEm ? '<span class="badge lw-badge-alerta">Desconectado</span>' : '<span class="badge lw-badge">Ativo</span>'}</td>
      <td class="text-end">${d.revogadoEm || d.id === meuDispositivo ? '' : `<button class="btn btn-sm btn-link text-danger" data-acao="revogar" data-id="${d.id}">Desconectar</button>`}</td></tr>`,
    'Nenhum aparelho.');
  }

  Lw.acoes('#lista-dispositivos', {
    revogar: async (id) => {
      if (!confirm('Desconectar este aparelho? Ele vai precisar da senha para entrar de novo.')) return;
      await Lw.executar(async () => { await Lw.post(`me/dispositivos/${id}/revogar`); await carregarAparelhos(); }, 'Aparelho desconectado.');
    }
  });

  await Lw.executar(async () => {
    const [eu] = await Promise.all([Lw.get('me'), carregarPerfil(), carregarAparelhos()]);
    email = eu.email;
    Lw.$('#email').value = eu.email;
    Lw.$('#info-id').textContent = eu.id;
    const familias = (Lw.escopos || []).filter((e) => e.familiaId);
    Lw.$('#cartao-papel').textContent = familias.length ? 'Membro da carteira familiar' : 'Carteira pessoal';
    desenharCartao();
  });
})();
