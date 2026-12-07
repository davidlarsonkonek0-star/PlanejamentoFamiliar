import { request, setToken, getToken, resetSession, list, collect } from "./api.js";
import { novoUuid } from "./uuid.js";

const $ = id => document.getElementById(id);
const screens = {
  visao: ["Visão geral", "Resumo do caixa e próximos compromissos da família."],
  contas: ["Contas", "Saldos e contas do caixa doméstico."],
  compromissos: ["Compromissos", "Acompanhe vencimentos e registre pagamentos da casa."],
  reembolsos: ["Reembolsos", "Consulte valores a devolver aos integrantes."],
};
const types = { CORRENTE: "Conta corrente", POUPANCA: "Poupança", CARTEIRA: "Carteira" };
const statuses = { PREVISTO: "Em aberto", PARCIALMENTE_PAGO: "Pago em parte", QUITADO: "Quitado", CANCELADO_RESTANTE: "Cancelado" };
const admins = new Set(["RESPONSAVEL", "ADMINISTRADOR"]);
const state = { profile: null, families: [], family: null, screen: "visao", offset: 0, sequence: 0, registering: false };
const integer = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 0 });

function node(tag, text, className) {
  const element = document.createElement(tag);
  if (text !== undefined) element.textContent = text;
  if (className) element.className = className;
  return element;
}

function button(text, action, classes = "secondary") {
  const element = node("button", text, "button " + classes);
  element.type = "button";
  element.addEventListener("click", action);
  return element;
}

function link(text, screen) {
  const element = node("a", text, "button secondary small");
  element.href = "#" + screen;
  return element;
}

function message(element, text) {
  element.textContent = text || "";
  element.hidden = !text;
}

function brl(cents) {
  const value = BigInt(cents);
  const absolute = value < 0n ? -value : value;
  return (value < 0n ? "−" : "") + "R$\u00a0" + integer.format(absolute / 100n) + "," + String(absolute % 100n).padStart(2, "0");
}

function decimal(cents) {
  const value = BigInt(cents);
  const absolute = value < 0n ? -value : value;
  return (value < 0n ? "-" : "") + (absolute / 100n) + "," + String(absolute % 100n).padStart(2, "0");
}

function toCents(raw, positive = false) {
  const parts = /^(-?)(\d{1,17})(?:[,.](\d{1,2}))?$/.exec(raw.trim());
  if (!parts) throw new Error("Informe o valor em reais. Exemplo 125,50.");
  const value = (BigInt(parts[2]) * 100n + BigInt((parts[3] || "").padEnd(2, "0"))) * (parts[1] ? -1n : 1n);
  if (value < -9223372036854775808n || value > 9223372036854775807n) throw new Error("Valor acima do limite suportado.");
  if (positive && value <= 0n) throw new Error("Informe um valor maior que zero.");
  return String(value);
}

function formattedDate(date) {
  return date.split("-").reverse().join("/");
}

function today(timeZone) {
  let formatter;
  const options = { year: "numeric", month: "2-digit", day: "2-digit" };
  try { formatter = new Intl.DateTimeFormat("en-CA", { ...options, timeZone }); }
  catch { formatter = new Intl.DateTimeFormat("en-CA", options); }
  const parts = Object.fromEntries(formatter.formatToParts().map(({ type, value }) => [type, value]));
  return [parts.year, parts.month, parts.day].join("-");
}

function familyPath() {
  return "/familias/" + encodeURIComponent(state.family.familia.id);
}

function isOpen(item) {
  return item.situacao === "PREVISTO" || item.situacao === "PARCIALMENTE_PAGO";
}

function setAuthMode(registering) {
  state.registering = registering;
  $("auth-title").textContent = registering ? "Crie sua conta" : "Entre na sua conta";
  $("auth-description").textContent = registering ? "Use pelo menos 8 caracteres na senha." : "Acesse o painel financeiro da sua casa.";
  $("auth-submit").textContent = registering ? "Criar conta" : "Entrar";
  $("auth-switch-label").textContent = registering ? "Já tem conta?" : "Primeiro acesso?";
  $("auth-mode").textContent = registering ? "Entrar" : "Criar acesso";
  $("password").autocomplete = registering ? "new-password" : "current-password";
  $("password").minLength = registering ? 8 : 0;
  message($("auth-error"), "");
}

function showAuth(text) {
  state.sequence++;
  renderProfile(null);
  state.families = [];
  state.family = null;
  state.loadingFamilies = false;
  resetSession();
  $("startup").hidden = true;
  $("workspace").hidden = true;
  $("skip").hidden = true;
  $("view").replaceChildren();
  $("family-selector").replaceChildren();
  message($("notice"), "");
  if ($("editor").open) $("editor").close();
  $("auth").hidden = false;
  $("password").value = "";
  setAuthMode(false);
  message($("auth-error"), text);
}

function renderProfile(profile) {
  state.profile = profile;
  const label = profile?.apelido ?? profile?.nome ?? profile?.email ?? "";
  $("profile").textContent = label;
  $("profile-name").textContent = profile?.nome ?? "";
  $("profile-name").hidden = !profile?.nome || profile.nome === label;
  $("avatar-initials").textContent = Array.from(label).slice(0, 2).join("").toLocaleUpperCase("pt-BR");
  $("avatar-initials").hidden = !!profile?.foto;
  const photo = $("avatar-photo");
  photo.hidden = !profile?.foto;
  if (profile?.foto) photo.src = `data:${profile.foto.tipo};base64,${profile.foto.base64}`;
  else photo.removeAttribute("src");
}

async function openWorkspace(identity) {
  renderProfile({ ...identity, ...await request("/me/perfil") });
  $("auth").hidden = true;
  $("startup").hidden = true;
  $("workspace").hidden = false;
  $("skip").hidden = false;
  setScreen();
  await loadFamilies();
}

async function loadFamilies(selected) {
  const sequence = ++state.sequence;
  state.loadingFamilies = true;
  const existing = selected ?? state.family?.familia.id;
  const selector = $("family-selector");
  selector.disabled = true;
  $("page-actions").replaceChildren();
  $("view").replaceChildren(node("p", "Carregando famílias…", "empty"));
  try {
    const contexts = await collect("/familias");
    if (sequence !== state.sequence) return;
    state.families = contexts.filter(context => admins.has(context.papel));
    state.family = state.families.find(context => context.familia.id === existing) ?? state.families[0] ?? null;
    state.offset = 0;
    selector.replaceChildren();
    for (const { familia } of state.families) selector.add(new Option(familia.nome, familia.id));
    if (state.family) selector.value = state.family.familia.id;
    else selector.add(new Option("Nenhuma família administrável", ""));
    selector.disabled = !state.family;
    state.loadingFamilies = false;
    await loadView();
  } catch (error) {
    if (sequence !== state.sequence) return;
    state.loadingFamilies = false;
    if (error.status === 401) showAuth("Sua sessão terminou. Entre novamente.");
    else renderFailure(error, () => loadFamilies(selected));
  }
}

function setScreen() {
  const value = location.hash.slice(1);
  state.screen = Object.hasOwn(screens, value) ? value : "visao";
  state.offset = 0;
  for (const item of document.querySelectorAll("[data-screen]")) {
    if (item.dataset.screen === state.screen) item.setAttribute("aria-current", "page");
    else item.removeAttribute("aria-current");
  }
  $("page-title").textContent = screens[state.screen][0];
  $("page-description").textContent = screens[state.screen][1];
}

function panel(title, ...actions) {
  const section = node("section", undefined, "panel");
  const heading = node("div", undefined, "panel-title");
  heading.append(node("h2", title), ...actions);
  section.append(heading);
  return section;
}

function empty(parent, text, action) {
  const section = node("div", undefined, "empty");
  section.append(node("p", text));
  if (action) section.append(action);
  parent.append(section);
}

function renderFailure(error, retry) {
  const section = panel("Dados indisponíveis");
  empty(section, error.message, button("Tentar novamente", retry));
  $("view").replaceChildren(section);
}

function table(labels, rows, caption) {
  const wrapper = node("div", undefined, "table-scroll");
  wrapper.tabIndex = 0;
  wrapper.setAttribute("aria-label", caption);
  const grid = node("table");
  const headings = grid.createTHead().insertRow();
  for (const label of labels) {
    const header = node("th", label);
    header.scope = "col";
    headings.append(header);
  }
  const body = grid.createTBody();
  for (const values of rows) {
    const row = body.insertRow();
    for (const value of values) row.insertCell().append(value);
  }
  wrapper.append(grid);
  return wrapper;
}

function metric(label, cents, primary = false) {
  const section = node("section", undefined, "metric" + (primary ? " primary" : ""));
  section.append(node("h2", label, "metric-label"), node("p", brl(cents), "amount"));
  return section;
}

function obligationRows(items, actions) {
  return items.map(item => {
    const cells = [
      item.nome,
      node("span", formattedDate(item.vencimento), "date"),
      node("span", brl(item.abertoCentavos), "amount"),
      node("span", statuses[item.situacao] ?? item.situacao, "chip " + (isOpen(item) ? "open" : "closed")),
    ];
    if (actions) cells.push(isOpen(item) ? button("Pagar", () => paymentDialog(item, false), "secondary small") : "—");
    return cells;
  });
}

function renderOverview(cash, obligations, accounts) {
  const metrics = node("div", undefined, "metrics");
  metrics.append(
    metric("Saldo em contas", cash.saldoCentavos, true),
    metric("Compromissos em aberto", cash.compromissosAbertosCentavos),
    metric("Reembolsos pendentes", cash.reembolsosDevidosCentavos),
  );
  const columns = node("div", undefined, "overview-grid");
  const upcoming = panel("Próximos compromissos", link("Ver compromissos", "compromissos"));
  if (obligations.length) upcoming.append(table(["Compromisso", "Vencimento", "Em aberto", "Situação"], obligationRows(obligations, false), "Próximos compromissos"));
  else empty(upcoming, "Nenhum compromisso em aberto.", button("Cadastrar compromisso", obligationDialog, "secondary small"));
  const accountPanel = panel("Contas do caixa", link("Ver contas", "contas"));
  if (accounts.length) {
    const items = node("ul", undefined, "account-list");
    for (const account of accounts) {
      const row = node("li");
      const name = node("div", undefined, "account-name");
      name.append(node("strong", account.nome), node("small", types[account.tipo] ?? account.tipo));
      row.append(name, node("strong", brl(account.saldoCentavos), "amount"));
      items.append(row);
    }
    accountPanel.append(items);
  } else empty(accountPanel, "Nenhuma conta ativa.", button("Cadastrar conta", accountDialog, "secondary small"));
  columns.append(upcoming, accountPanel);
  $("view").replaceChildren(metrics, columns);
}

function renderList(page, title, labels, rows, emptyText) {
  const section = panel(title);
  if (page.itens.length) section.append(table(labels, rows, title));
  else empty(section, emptyText);
  if (state.offset > 0 || page.proximoOffset !== null) {
    const paging = node("div", undefined, "paging");
    if (state.offset > 0) paging.append(button("Página anterior", () => { state.offset = Math.max(0, state.offset - 50); loadView(); }, "secondary small"));
    if (page.proximoOffset !== null) paging.append(button("Próxima página", () => { state.offset = page.proximoOffset; loadView(); }, "secondary small"));
    section.append(paging);
  }
  $("view").replaceChildren(section);
}

async function loadView() {
  const sequence = ++state.sequence;
  const screen = state.screen;
  $("page-actions").replaceChildren();
  if (!state.family) {
    const section = panel("Configure sua família");
    empty(section, "Crie uma família para começar a organizar o caixa doméstico.", button("Criar família", familyDialog, "primary"));
    $("view").replaceChildren(section);
    return;
  }
  if (screen === "visao" || screen === "compromissos") {
    $("page-actions").append(button("Novo compromisso", obligationDialog, "primary"));
  } else if (screen === "contas") $("page-actions").append(button("Nova conta", accountDialog, "primary"));
  $("view").replaceChildren(node("p", "Carregando dados da família…", "empty"));
  const path = familyPath();
  try {
    if (screen === "visao") {
      const result = await Promise.all([
        request(path + "/caixa"), collect(path + "/compromissos", isOpen, 5),
        collect(path + "/contas", account => !account.arquivada, 5),
      ]);
      if (sequence === state.sequence) renderOverview(...result);
      return;
    }
    const [page, members] = await Promise.all([
      list(path + "/" + screen, { offset: state.offset }),
      screen === "reembolsos" ? collect(path + "/integrantes") : [],
    ]);
    if (sequence !== state.sequence) return;
    if (screen === "contas") {
      renderList(page, "Contas da família", ["Conta", "Tipo", "Saldo", "Situação"],
        page.itens.map(account => [account.nome, types[account.tipo] ?? account.tipo, node("span", brl(account.saldoCentavos), "amount"),
          node("span", account.arquivada ? "Arquivada" : "Ativa", "chip")]), "Nenhuma conta cadastrada.");
    } else if (screen === "compromissos") {
      renderList(page, "Agenda da casa", ["Compromisso", "Vencimento", "Em aberto", "Situação", "Ação"],
        obligationRows(page.itens, true), "Nenhum compromisso cadastrado.");
    } else {
      const active = new Set(members.map(member => member.identidadeId));
      renderList(page, "Valores a devolver", ["Beneficiário", "Valor original", "Devido", "Ação"], page.itens.map(item => [
        active.has(item.beneficiarioId) ? "Integrante · " + item.beneficiarioId.slice(0, 8) : "Ex-integrante · " + item.beneficiarioId.slice(0, 8),
        node("span", brl(item.principalCentavos), "amount"), node("span", brl(item.devidoCentavos), "amount"),
        BigInt(item.devidoCentavos) > 0n ? button("Registrar devolução", () => paymentDialog(item, true), "secondary small") : "Quitado",
      ]), "Nenhum reembolso registrado.");
    }
  } catch (error) {
    if (sequence !== state.sequence) return;
    if (error.status === 401) showAuth("Sua sessão terminou. Entre novamente.");
    else renderFailure(error, loadView);
  }
}

let draft;
function edit({ title, description, fields, submit, path, method = "POST", encode, onSuccess, refresh = loadView }) {
  $("dialog-title").textContent = title;
  message($("dialog-description"), description);
  message($("dialog-error"), "");
  $("dialog-submit").textContent = submit;
  $("dialog-submit").disabled = false;
  const inputs = $("dialog-fields");
  inputs.replaceChildren();
  for (const field of fields) {
    const label = node("label", field.label);
    label.htmlFor = "field-" + field.name;
    const input = node(field.options ? "select" : "input");
    input.id = label.htmlFor;
    input.name = field.name;
    input.required = field.required ?? true;
    input.autofocus = !inputs.hasChildNodes();
    if (field.options) {
      for (const [value, title] of field.options) input.add(new Option(title, value));
    } else {
      input.type = field.type ?? "text";
      if (field.mode) input.inputMode = field.mode;
      if (field.max) input.maxLength = field.max;
      if (field.accept) input.accept = field.accept;
      if (field.value !== undefined && field.value !== null) input.value = field.value;
    }
    if (field.type === "checkbox") {
      label.className = "check-field";
      label.prepend(input);
      inputs.append(label);
    } else {
      inputs.append(label, input);
    }
  }
  draft = { path, method, encode, onSuccess, refresh, pending: null, saving: false };
  $("editor").showModal();
}

async function readProfilePhoto(file) {
  if (!["image/png", "image/jpeg"].includes(file.type) || file.size > 512 * 1024) {
    throw new Error("Selecione uma foto PNG ou JPEG de até 512 KiB.");
  }
  const data = await new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result);
    reader.onerror = () => reject(new Error("Não foi possível ler a foto."));
    reader.readAsDataURL(file);
  });
  return { tipo: file.type, base64: data.slice(data.indexOf(",") + 1) };
}

function profileDialog() {
  const profile = state.profile;
  const fields = [
    { name: "nome", label: "Nome", max: 120, value: profile.nome, required: false },
    { name: "apelido", label: "Apelido", max: 60, value: profile.apelido, required: false },
    { name: "foto", label: "Foto de perfil", type: "file", accept: "image/png,image/jpeg", required: false },
  ];
  if (profile.foto) fields.push({ name: "removerFoto", label: "Remover foto atual", type: "checkbox", required: false });
  edit({
    title: "Editar perfil", description: "Foto em PNG ou JPEG, até 512 KiB.", fields, submit: "Salvar perfil",
    path: "/me/perfil", method: "PUT",
    encode: async ({ nome, apelido, foto, removerFoto }) => {
      if (foto.size && removerFoto) throw new Error("Escolha uma nova foto ou marque a remoção da foto atual.");
      return {
        nome: nome.trim() || null, apelido: apelido.trim() || null,
        foto: foto.size ? await readProfilePhoto(foto) : removerFoto ? null : profile.foto,
        expectedRevision: profile.revision,
      };
    },
    onSuccess: result => renderProfile({ ...profile, ...result }),
    refresh: async () => {
      const result = await request("/me/perfil");
      if (state.profile === profile) renderProfile({ ...profile, ...result });
    },
  });
}

function familyDialog() {
  edit({
    title: "Nova família", fields: [{ name: "nome", label: "Nome da família", max: 120 }], submit: "Criar família",
    path: "/familias", encode: values => ({ nome: values.nome, fusoHorario: "America/Sao_Paulo" }),
    onSuccess: result => loadFamilies(result.recurso.id),
  });
}

function accountDialog() {
  edit({
    title: "Nova conta", fields: [
      { name: "nome", label: "Nome da conta", max: 120 },
      { name: "tipo", label: "Tipo", options: Object.entries(types) },
      { name: "saldo", label: "Saldo inicial em reais", mode: "decimal", value: "0,00" },
    ], submit: "Criar conta", path: familyPath() + "/contas",
    encode: values => ({ nome: values.nome, tipo: values.tipo, saldoInicialCentavos: toCents(values.saldo) }),
    onSuccess: loadView,
  });
}

function obligationDialog() {
  edit({
    title: "Novo compromisso", fields: [
      { name: "nome", label: "Nome do compromisso", max: 120 },
      { name: "valor", label: "Valor em reais", mode: "decimal" },
      { name: "vencimento", label: "Vencimento", type: "date", value: today(state.family.familia.fusoHorario) },
    ], submit: "Cadastrar compromisso", path: familyPath() + "/compromissos",
    encode: values => ({ nome: values.nome, valorCentavos: toCents(values.valor, true), vencimento: values.vencimento }),
    onSuccess: loadView,
  });
}

async function paymentDialog(item, refund) {
  const sequence = state.sequence;
  const family = familyPath();
  try {
    const accounts = await collect(family + "/contas", account => !account.arquivada);
    if (sequence !== state.sequence || $("editor").open) return;
    if (accounts.length === 0) {
      message($("notice"), "Cadastre uma conta ativa no caixa para registrar o pagamento.");
      return;
    }
    const amount = refund ? item.devidoCentavos : item.abertoCentavos;
    edit({
      title: refund ? "Registrar devolução" : "Pagar compromisso",
      description: (refund ? "Valor devido " : item.nome + " · Em aberto ") + brl(amount),
      fields: [
        { name: "contaId", label: "Conta de pagamento", options: accounts.map(account => [account.id, account.nome + " · " + brl(account.saldoCentavos)]) },
        { name: "valor", label: "Valor em reais", mode: "decimal", value: decimal(amount) },
        { name: "data", label: "Data do pagamento", type: "date", value: today(state.family.familia.fusoHorario) },
      ],
      submit: refund ? "Confirmar devolução" : "Confirmar pagamento",
      path: family + (refund ? "/reembolsos/" + item.id + "/quitacoes" : "/compromissos/" + item.id + "/pagamentos"),
      encode: values => ({
        contaId: values.contaId, valorCentavos: toCents(values.valor, true), data: values.data,
        expectedRevision: item.revision, contaRevision: accounts.find(account => account.id === values.contaId).revision,
      }),
      onSuccess: loadView,
    });
  } catch (error) {
    if (sequence !== state.sequence) return;
    if (error.status === 401) showAuth("Sua sessão terminou. Entre novamente.");
    else message($("notice"), error.message);
  }
}

$("editor-form").addEventListener("submit", async event => {
  event.preventDefault();
  if (!draft || draft.saving) return;
  const edit = draft;
  edit.saving = true;
  $("dialog-submit").disabled = true;
  message($("dialog-error"), "");
  try {
    const body = await edit.encode(Object.fromEntries(new FormData(event.currentTarget)));
    const fingerprint = JSON.stringify(body);
    if (edit.pending?.uncertain && edit.pending.fingerprint !== fingerprint) {
      throw new Error("O envio anterior ficou sem confirmação. Tente novamente com os mesmos dados.");
    }
    if (edit.pending?.fingerprint !== fingerprint) {
      edit.pending = { fingerprint, key: edit.method === "POST" ? novoUuid() : undefined };
    }
    const result = await request(edit.path, { method: edit.method, body, key: edit.pending.key });
    $("editor").close();
    message($("notice"), "Registro salvo.");
    await edit.onSuccess(result);
  } catch (error) {
    if (error.status === 401) showAuth("Sua sessão terminou. Entre novamente.");
    else if (error.status === 409 && error.code === "REVISAO_CONFLITANTE") {
      message($("dialog-error"), "Os dados foram atualizados. Feche o formulário e tente com a versão atual.");
      await refreshEditorContext(edit);
    } else {
      if ((error.status === 0 || error.status >= 500) && edit.pending) edit.pending.uncertain = true;
      message($("dialog-error"), error.message + (edit.pending?.uncertain ? " Tente novamente com os mesmos dados." : ""));
    }
  } finally {
    edit.saving = false;
    $("dialog-submit").disabled = false;
  }
});

async function refreshEditorContext(edit) {
  try {
    await edit.refresh();
  } catch (error) {
    if (error.status === 401) showAuth("Sua sessão terminou. Entre novamente.");
    else message($("notice"), error.message);
  }
}

function dismiss() {
  if (!draft?.saving) {
    if (draft?.pending?.uncertain) {
      message($("notice"), "O último envio ficou sem confirmação. Confira os registros antes de cadastrar novamente.");
      refreshEditorContext(draft);
    }
    $("editor").close();
  }
}
$("dialog-close").addEventListener("click", dismiss);
$("dialog-cancel").addEventListener("click", dismiss);
$("editor").addEventListener("cancel", event => { event.preventDefault(); dismiss(); });
$("editor").addEventListener("close", () => { if (!$("editor").open) draft = null; });

$("edit-profile").addEventListener("click", profileDialog);
$("avatar-photo").addEventListener("error", () => {
  $("avatar-photo").hidden = true;
  $("avatar-initials").hidden = false;
});
$("new-family").addEventListener("click", familyDialog);
$("family-selector").addEventListener("change", () => {
  state.family = state.families.find(context => context.familia.id === $("family-selector").value) ?? null;
  state.offset = 0;
  message($("notice"), "");
  loadView();
});
window.addEventListener("hashchange", () => {
  if (!state.profile || location.hash === "#principal") return;
  setScreen();
  message($("notice"), "");
  if (!state.loadingFamilies) loadView();
});

$("auth-mode").addEventListener("click", () => setAuthMode(!state.registering));
$("sign-in").addEventListener("submit", async event => {
  event.preventDefault();
  $("auth-submit").disabled = true;
  $("auth-mode").disabled = true;
  message($("auth-error"), "");
  const credentials = { email: $("email").value, senha: $("password").value };
  try {
    if (state.registering) {
      await request("/auth/cadastros", { method: "POST", body: credentials });
      setAuthMode(false);
    }
    const login = await request("/auth/sessoes", { method: "POST", body: { ...credentials, nomeDispositivo: "Painel Luminous" } });
    setToken(login.token);
    $("password").value = "";
    await openWorkspace(login.identidade);
  } catch (error) {
    message($("auth-error"), error.message);
  } finally {
    $("auth-submit").disabled = false;
    $("auth-mode").disabled = false;
  }
});
$("sign-out").addEventListener("click", async () => {
  $("sign-out").disabled = true;
  try {
    await request("/me/sessoes/atual/revogar", { method: "POST" });
    showAuth();
  } catch (error) {
    if (error.status === 401) showAuth();
    else message($("notice"), error.message);
  } finally {
    $("sign-out").disabled = false;
  }
});

for (const [id, name] of [["contrast", "high-contrast"], ["uppercase", "uppercase"]]) {
  const key = "luminous-appearance-" + id;
  try { $(id).checked = localStorage.getItem(key) === "1"; } catch { /* Preferences are optional. */ }
  document.documentElement.classList.toggle(name, $(id).checked);
  $(id).addEventListener("change", () => {
    document.documentElement.classList.toggle(name, $(id).checked);
    try { localStorage.setItem(key, $(id).checked ? "1" : "0"); } catch { /* Preferences are optional. */ }
  });
}

if (getToken()) {
  try {
    await openWorkspace(await request("/me"));
  } catch (error) {
    showAuth(error.status === 401 ? "" : error.message);
  }
} else {
  showAuth("");
}
