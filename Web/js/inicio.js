// Início: resumo da carteira escolhida (como InicioViewModel do WPF) + gráfico dos últimos meses.
(async () => {
  const escopo = await Lw.iniciar('inicio');
  if (!escopo) return;
  const caminho = Lw.caminho();
  const filtroFamilia = escopo.familiaId ? `&familiaId=${escopo.familiaId}` : '';
  const hoje = new Date();
  Lw.$('#subtitulo').textContent = `${escopo.nome} · ${hoje.toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' })}`;

  const iso = (d) => d.toLocaleDateString('sv-SE');
  const relatorioDoMes = (ano, mes) => Lw.get(
    `relatorios?criterio=CAIXA&de=${iso(new Date(ano, mes, 1))}&ate=${iso(new Date(ano, mes + 1, 0))}${filtroFamilia}`);

  await Lw.executar(async () => {
    const contas = await Lw.listar(`${caminho}/contas`);
    const kpi = (n, rotulo, valor) => { Lw.$(`#rotulo${n}`).textContent = rotulo; Lw.$(`#valor${n}`).textContent = valor; };

    if (escopo.familiaId) {
      const caixa = await Lw.get(`${caminho}/caixa`);
      kpi(1, 'Saldo da Casa', Lw.dinheiro(caixa.saldoCentavos));
      kpi(2, 'Compromissos em aberto', Lw.dinheiro(caixa.compromissosAbertosCentavos));
      kpi(3, 'Reembolsos a devolver', Lw.dinheiro(caixa.reembolsosDevidosCentavos));
    } else {
      const ativas = contas.filter((c) => !c.arquivada);
      kpi(1, 'Saldo total', Lw.dinheiro(ativas.reduce((s, c) => s + Lw.centavos(c.saldoCentavos), 0)));
      kpi(2, 'Contas ativas', ativas.length);
      kpi(3, 'Contas no vermelho', ativas.filter((c) => c.saldoNegativo).length);
    }

    // Últimos 6 meses (o último é o mês atual)
    const meses = [...Array(6)].map((_, i) => new Date(hoje.getFullYear(), hoje.getMonth() - 5 + i, 1));
    const relatorios = await Promise.all(meses.map((m) => relatorioDoMes(m.getFullYear(), m.getMonth())));
    const atual = relatorios.at(-1);
    const receitas = Lw.centavos(atual.receitasCentavos), despesas = Lw.centavos(atual.despesasCentavos);
    Lw.$('#receitas').textContent = Lw.dinheiro(receitas);
    Lw.$('#despesas').textContent = Lw.dinheiro(despesas);
    Lw.$('#resultado').textContent = Lw.dinheiro(receitas - despesas);
    Lw.$('#resultado').className = `col-5 text-end fw-bold ${receitas >= despesas ? 'lw-pos' : 'lw-neg'}`;

    Graficos.desenhar('#grafico-meses', () => ({
      type: 'bar',
      data: {
        labels: meses.map((m) => m.toLocaleDateString('pt-BR', { month: 'short' })),
        datasets: [
          { label: 'Receitas', data: relatorios.map((r) => Lw.centavos(r.receitasCentavos)), backgroundColor: Graficos.cor('--lw-accent'), borderRadius: 4 },
          { label: 'Despesas', data: relatorios.map((r) => Lw.centavos(r.despesasCentavos)), backgroundColor: Graficos.cor('--lw-danger'), borderRadius: 4 }
        ]
      },
      options: { scales: { y: Graficos.eixoReais }, plugins: { tooltip: Graficos.dica } }
    }));

    const nomes = Object.fromEntries(contas.map((c) => [c.id, c.nome]));
    const lancamentos = await Lw.listar(`${caminho}/lancamentos?limit=10`);
    Lw.linhas('#ultimos', lancamentos, (l) => `<tr>
      <td>${Lw.data(l.competencia)}</td><td>${Lw.esc(nomes[l.contaId] || '')}</td>
      <td>${l.natureza === 'RECEITA' ? 'Receita' : 'Despesa'}</td><td>${Lw.esc(l.observacao || '')}</td>
      <td class="text-end ${l.natureza === 'RECEITA' ? 'lw-pos' : 'lw-neg'}">${l.natureza === 'RECEITA' ? '+' : '-'} ${Lw.dinheiro(l.valorCentavos)}</td></tr>`,
    'Nenhum lançamento ainda. Comece pela Carteira.');
  });
})();
