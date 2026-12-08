// Gráficos com Chart.js usando as cores do tema (refaz quando troca claro/escuro).
const Graficos = {
  cor: (nome) => getComputedStyle(document.documentElement).getPropertyValue(nome).trim(),

  /** Cria (ou recria) um gráfico num <canvas>. montar() devolve a configuração do Chart.js. */
  desenhar(canvas, montar) {
    const alvo = typeof canvas === 'string' ? document.querySelector(canvas) : canvas;
    const criar = () => {
      Chart.getChart(alvo)?.destroy();
      Chart.defaults.color = Graficos.cor('--lw-muted');
      Chart.defaults.borderColor = Graficos.cor('--lw-line');
      Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
      new Chart(alvo, montar());
    };
    criar();
    if (!alvo.dataset.ligado) {
      alvo.dataset.ligado = '1';
      document.addEventListener('lw:tema', criar);
    }
  },

  /** Eixo em reais (os valores chegam em centavos). */
  eixoReais: {
    ticks: { callback: (v) => (v / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL', maximumFractionDigits: 0 }) }
  },
  dica: {
    callbacks: { label: (c) => `${c.dataset.label}: ${Lw.dinheiro(c.raw)}` }
  }
};
