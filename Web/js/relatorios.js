// Relatórios: período atual x anterior (GET /relatorios), gráfico e exportações (PDF e CSV).
(async () => {
  const escopo = await Lw.iniciar('relatorios');
  if (!escopo) return;
  Lw.$('#subtitulo').textContent = `${escopo.nome}: receitas, despesas e comparação com o período anterior.`;
  if (escopo.familiaId) Lw.$('#bloco-csv').classList.add('d-none'); // CSV é da carteira pessoal (/me/lancamentos)

  const iso = (d) => d.toLocaleDateString('sv-SE');
  const somarDias = (texto, dias) => { const d = new Date(texto + 'T12:00:00'); d.setDate(d.getDate() + dias); return iso(d); };

  function aplicarPeriodo() {
    const h = new Date(), a = h.getFullYear(), m = h.getMonth();
    const faixas = {
      mes: [new Date(a, m, 1), new Date(a, m + 1, 0)],
      anterior: [new Date(a, m - 1, 1), new Date(a, m, 0)],
      tri: [new Date(a, m - 2, 1), new Date(a, m + 1, 0)],
      ano: [new Date(a, 0, 1), new Date(a, 11, 31)]
    };
    const faixa = faixas[Lw.$('#periodo').value];
    Lw.$('#de').disabled = Lw.$('#ate').disabled = !!faixa;
    if (faixa) { Lw.$('#de').value = iso(faixa[0]); Lw.$('#ate').value = iso(faixa[1]); }
  }
  Lw.$('#periodo').onchange = aplicarPeriodo;
  aplicarPeriodo();

  const filtro = (de, ate) => `criterio=${Lw.$('#criterio').value}&de=${de}&ate=${ate}` + (escopo.familiaId ? `&familiaId=${escopo.familiaId}` : '');

  function variacao(alvo, atual, anterior, menorMelhor = false) {
    if (!anterior) { Lw.$(alvo).textContent = 'sem dados do período anterior'; return; }
    const pct = Math.round(100 * (atual - anterior) / Math.abs(anterior));
    const bom = menorMelhor ? pct <= 0 : pct >= 0;
    Lw.$(alvo).innerHTML = `<span class="${bom ? 'lw-pos' : 'lw-neg'}">${pct >= 0 ? '▲' : '▼'} ${Math.abs(pct)}%</span> x anterior`;
  }

  async function gerar() {
    const de = Lw.$('#de').value, ate = Lw.$('#ate').value;
    if (!de || !ate || de > ate) { Lw.aviso('Confira as datas do período.', true); return; }
    const dias = Math.round((new Date(ate) - new Date(de)) / 86400000) + 1;
    const [atual, anterior] = await Promise.all([
      Lw.get(`relatorios?${filtro(de, ate)}`),
      Lw.get(`relatorios?${filtro(somarDias(de, -dias), somarDias(de, -1))}`)
    ]);
    const c = Lw.centavos;
    const saldo = (r) => c(r.receitasCentavos) - c(r.despesasCentavos);
    Lw.$('#kpi-receitas').textContent = Lw.dinheiro(atual.receitasCentavos);
    Lw.$('#kpi-despesas').textContent = Lw.dinheiro(atual.despesasCentavos);
    Lw.$('#kpi-saldo').textContent = Lw.dinheiro(saldo(atual));
    Lw.$('#kpi-saldo').className = `valor ${saldo(atual) >= 0 ? 'lw-pos' : 'lw-neg'}`;
    Lw.$('#kpi-poupanca').textContent = atual.taxaPoupancaPercentual == null ? '—' : `${Number(atual.taxaPoupancaPercentual).toFixed(0)}%`;
    variacao('#var-receitas', c(atual.receitasCentavos), c(anterior.receitasCentavos));
    variacao('#var-despesas', c(atual.despesasCentavos), c(anterior.despesasCentavos), true);
    variacao('#var-saldo', saldo(atual), saldo(anterior));

    const itens = [
      ['Receitas', 'receitasCentavos'], ['Despesas', 'despesasCentavos'], ['Faturas de cartão', 'principalFaturasCentavos'],
      ['Juros e encargos', 'encargosCartaoCentavos'], ['Taxas', 'taxasCentavos'], ['Ajustes', 'ajustesCentavos'],
      ['Reembolsos recebidos', 'reembolsosRecebidosCentavos'], ['Reembolsos pagos', 'reembolsosPagosCentavos']
    ];
    Lw.linhas('#detalhes', itens, ([rotulo, campo]) => `<tr><td>${rotulo}</td><td class="text-end">${Lw.dinheiro(atual[campo])}</td></tr>`);

    const usados = itens.slice(0, 4);
    Graficos.desenhar('#grafico-comparativo', () => ({
      type: 'bar',
      data: {
        labels: usados.map(([r]) => r),
        datasets: [
          { label: 'Este período', data: usados.map(([, k]) => c(atual[k])), backgroundColor: Graficos.cor('--lw-accent'), borderRadius: 4 },
          { label: 'Anterior', data: usados.map(([, k]) => c(anterior[k])), backgroundColor: Graficos.cor('--lw-line'), borderRadius: 4 }
        ]
      },
      options: { scales: { y: Graficos.eixoReais }, plugins: { tooltip: Graficos.dica } }
    }));
  }

  Lw.formulario('#form-filtro', async () => { await Lw.executar(gerar); return false; });

  Lw.$('#baixar-pdf').onclick = () => Lw.executar(() =>
    Lw.baixar(`relatorios/exportacoes/pdf?${filtro(Lw.$('#de').value, Lw.$('#ate').value)}`, `relatorio-${Lw.$('#de').value}.pdf`), 'PDF baixado.');
  Lw.$('#baixar-csv').onclick = () => {
    const contaId = Lw.$('#csv-conta').value;
    if (!contaId) { Lw.aviso('Escolha uma conta.', true); return; }
    Lw.executar(() => Lw.baixar(`me/lancamentos/exportacoes/csv?contaId=${contaId}`, 'lancamentos.csv'), 'CSV baixado.');
  };

  await Lw.executar(async () => {
    if (!escopo.familiaId) Lw.opcoes('#csv-conta', (await Lw.listar('me/contas')).filter((x) => !x.arquivada), (x) => x.nome);
    await gerar();
  });
})();
