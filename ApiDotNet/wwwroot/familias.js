import { novoUuid } from "./uuid.js";

const tela = (id) => document.getElementById(id);
const estados = { PENDENTE: "Aguardando aprovação", APROVADA: "Aprovada", RECUSADA: "Recusada" };
const rotulosPagamento = { CONTRIBUICAO: "Contribuição", REEMBOLSAVEL: "Reembolsável", CAIXA: "Caixa da Casa" };
const tentativas = new Map();
const codigos = new Map();
let sessao = null;
let ocupado = false;

class ErroApi extends Error {
  constructor(status, mensagem) {
    super(mensagem);
    this.status = status;
  }
}

async function api(caminho, dados, chave) {
  const headers = { Accept: "application/json" };
  if (sessao?.token) headers["Authorization"] = "Bearer " + sessao.token;
  if (dados !== undefined) headers["Content-Type"] = "application/json";
  if (chave) headers["Idempotency-Key"] = chave;
  const resposta = await fetch("/api" + caminho, {
    method: dados === undefined ? "GET" : "POST", headers,
    body: dados === undefined ? undefined : JSON.stringify(dados),
    cache: "no-store", redirect: "error"
  });
  if (resposta.status === 204) return null;
  const corpo = await resposta.json();
  if (!resposta.ok) throw new ErroApi(resposta.status, corpo.erro || corpo.message || "Falha ao consultar a API.");
  return corpo;
}

async function comando(caminho, dados) {
  const assinatura = caminho + JSON.stringify(dados);
  const chave = tentativas.get(assinatura) ?? novoUuid();
  tentativas.set(assinatura, chave);
  try {
    const resposta = await api(caminho, dados, chave);
    if (resposta.idempotencyReceipt !== chave) throw new Error("Recibo de operação inesperado.");
    tentativas.delete(assinatura);
    return resposta.recurso;
  } catch (erro) {
    if (erro instanceof ErroApi && erro.status >= 400 && erro.status < 500 && ![401, 408, 429].includes(erro.status)) {
      tentativas.delete(assinatura);
    }
    throw erro;
  }
}

async function listar(caminho) {
  const itens = [];
  let offset = 0;
  while (offset !== null) {
    const pagina = await api(caminho + "?offset=" + offset + "&limit=100");
    itens.push(...pagina.itens);
    if (pagina.proximoOffset !== null && pagina.proximoOffset <= offset) throw new Error("Paginação inválida.");
    offset = pagina.proximoOffset;
  }
  return itens;
}

function mensagem(texto) { tela("status").textContent = texto; }
function visibilidade() {
  tela("acesso").hidden = !!sessao;
  tela("painel").hidden = !sessao;
  tela("identidade").textContent = sessao?.identidade.email ?? "";
}

function limpar() {
  sessao = null;
  tentativas.clear();
  codigos.clear();
  tela("familia").replaceChildren();
  tela("casa").hidden = true;
  exibirCodigo();
  for (const id of ["pedidos", "compromissos", "pagamentos"]) tela(id).replaceChildren();
  visibilidade();
}

async function executar(acao) {
  if (ocupado) return;
  ocupado = true;
  document.querySelectorAll("button, select").forEach((item) => { item.disabled = true; });
  try { await acao(); }
  catch (erro) {
    if (sessao && erro instanceof ErroApi && erro.status === 401) limpar();
    mensagem(erro.message);
  } finally {
    ocupado = false;
    document.querySelectorAll("button, select").forEach((item) => { item.disabled = false; });
  }
}

function caminhoCasa() { return "/familias/" + tela("familia").value; }
function lista(id, itens, vazio, renderizar) {
  tela(id).replaceChildren(...(itens.length ? itens.map(renderizar) : [linha(vazio)]));
}
function linha(texto) {
  const item = document.createElement("li");
  item.textContent = texto;
  return item;
}

function dinheiro(centavos) {
  const valor = BigInt(centavos);
  return "R$ " + (valor / 100n).toLocaleString("pt-BR") + "," + String(valor % 100n).padStart(2, "0");
}

function exibirCodigo(codigo = "", expira = "") {
  tela("codigo").value = codigo;
  tela("codigo-rotulo").hidden = !codigo;
  tela("expiracao").textContent = expira ? "Válido até " + new Date(expira).toLocaleString("pt-BR") : "";
}

async function atualizarCasa() {
  const id = tela("familia").value;
  tela("casa").hidden = !id;
  if (!id) return;
  const raiz = caminhoCasa();
  const [pedidos, compromissos, pagamentos, integrantes] = await Promise.all([
    listar(raiz + "/solicitacoes-entrada"), listar(raiz + "/compromissos"), listar(raiz + "/pagamentos"), listar(raiz + "/integrantes")
  ]);
  const escolhido = tela("atribuir").value;
  const emails = new Map(pedidos.filter((p) => p.estado === "APROVADA").map((p) => [p.identidadeId, p.email]));
  tela("atribuir").replaceChildren(new Option("Sem integrante atribuído", ""), ...integrantes.map((m) =>
    new Option(emails.get(m.identidadeId) ?? m.papel + " · " + m.identidadeId.slice(0, 8), m.identidadeId)));
  if (integrantes.some((m) => m.identidadeId === escolhido)) tela("atribuir").value = escolhido;
  lista("pedidos", pedidos, "Nenhum pedido de entrada.", (pedido) => {
    const item = linha(pedido.email + " · " + estados[pedido.estado]);
    if (pedido.estado === "PENDENTE") {
      for (const [rotulo, acao] of [["Aprovar", "APROVAR"], ["Recusar", "RECUSAR"]]) {
        const botao = document.createElement("button");
        botao.type = "button";
        botao.textContent = rotulo;
        botao.setAttribute("aria-label", rotulo + " pedido de " + pedido.email);
        botao.addEventListener("click", () => executar(async () => {
          await comando(raiz + "/solicitacoes-entrada/" + pedido.id + "/decisoes", { acao, expectedRevision: pedido.revision });
          mensagem(acao === "APROVAR" ? "Pedido aprovado." : "Pedido recusado.");
          await atualizarCasa();
        }));
        item.append(botao);
      }
    }
    return item;
  });
  lista("compromissos", compromissos, "Nenhum compromisso cadastrado.", (c) => linha(c.nome + " · Em aberto " + dinheiro(c.abertoCentavos)));
  lista("pagamentos", pagamentos, "Nenhum pagamento registrado.", (p) =>
    linha(p.data + " · " + (rotulosPagamento[p.classificacao] ?? p.classificacao) + " · " + dinheiro(p.valorCentavos)));
}

async function atualizarFamilias(selecionar) {
  const atual = selecionar ?? tela("familia").value;
  const familias = (await listar("/familias")).filter((f) => ["RESPONSAVEL", "ADMINISTRADOR"].includes(f.papel));
  tela("familia").replaceChildren(...familias.map((f) => new Option(f.familia.nome, f.familia.id)));
  if (familias.some((f) => f.familia.id === atual)) tela("familia").value = atual;
  exibirCodigo();
  await atualizarCasa();
}

tela("entrar").addEventListener("submit", (evento) => {
  evento.preventDefault();
  const formulario = evento.currentTarget;
  const dados = Object.fromEntries(new FormData(formulario));
  formulario.elements.senha.value = "";
  executar(async () => {
    sessao = await api("/auth/sessoes", { ...dados, nomeDispositivo: "Administração web de homologação" });
    visibilidade();
    mensagem("Sessão iniciada.");
    await atualizarFamilias();
  });
});
tela("sair").addEventListener("click", () => executar(async () => {
  await api("/me/sessoes/" + sessao.sessaoId + "/revogar", {});
  limpar();
  mensagem("Sessão encerrada.");
}));
tela("criar-familia").addEventListener("submit", (evento) => {
  evento.preventDefault();
  const formulario = evento.currentTarget;
  const nome = formulario.elements.nome.value.trim();
  executar(async () => {
    const familia = await comando("/familias", { nome, fusoHorario: "America/Sao_Paulo" });
    formulario.reset();
    mensagem("Família criada.");
    await atualizarFamilias(familia.id);
  });
});
tela("familia").addEventListener("change", () => executar(async () => {
  exibirCodigo();
  for (const id of ["pedidos", "compromissos", "pagamentos"]) tela(id).replaceChildren();
  await atualizarCasa();
}));
tela("atualizar").addEventListener("click", () => executar(atualizarCasa));
tela("gerar").addEventListener("click", () => executar(async () => {
  const id = tela("familia").value;
  const codigo = codigos.get(id) ?? novoUuid();
  codigos.set(id, codigo);
  const resultado = await comando(caminhoCasa() + "/codigos-entrada", { codigo });
  codigos.delete(id);
  exibirCodigo(id + ":" + codigo, resultado.expiraEm);
  mensagem("Código de entrada gerado.");
}));
tela("criar-compromisso").addEventListener("submit", (evento) => {
  evento.preventDefault();
  const formulario = evento.currentTarget;
  const dados = Object.fromEntries(new FormData(formulario));
  executar(async () => {
    const valor = dados.valor.trim().replace(",", ".");
    if (!/^[0-9]+(\.[0-9]{1,2})?$/.test(valor)) throw new Error("Informe um valor em reais com até duas casas decimais.");
    const [inteiro, decimal = ""] = valor.split(".");
    const centavos = BigInt(inteiro + decimal.padEnd(2, "0"));
    if (centavos <= 0n || centavos > 9223372036854775807n) throw new Error("Informe um valor válido.");
    await comando(caminhoCasa() + "/compromissos", { nome: dados.nome.trim(), valorCentavos: String(centavos), vencimento: dados.vencimento, atribuidoId: dados.atribuido || null });
    formulario.reset();
    mensagem("Compromisso cadastrado.");
    await atualizarCasa();
  });
});
