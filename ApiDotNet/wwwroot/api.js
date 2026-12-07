const TOKEN_KEY = "luminous-jwt-token";

export class ApiError extends Error {
  constructor(message, status, code) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

export function setToken(token) {
  try {
    if (token) sessionStorage.setItem(TOKEN_KEY, token);
    else sessionStorage.removeItem(TOKEN_KEY);
  } catch { /* Storage opcional. */ }
}

export function getToken() {
  try {
    return sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function resetSession() {
  setToken(null);
}

async function send(path, options) {
  let response;
  try {
    response = await fetch("/api" + path, {
      ...options,
      cache: "no-store",
      signal: AbortSignal.timeout(15_000),
    });
  } catch (error) {
    const message = error.name === "TimeoutError" ? "A solicitação demorou demais." : "Não foi possível conectar à API.";
    throw new ApiError(message, 0, "CONEXAO");
  }
  const json = response.headers.get("content-type")?.includes("application/json");
  const data = json ? await response.json() : null;
  if (!response.ok) throw new ApiError(data?.erro || data?.message || "A solicitação não pôde ser concluída.", response.status, data?.codigo || data?.code);
  return data;
}

export async function request(path, { method = "GET", body, key } = {}) {
  const headers = { Accept: "application/json" };
  const token = getToken();
  if (token) headers["Authorization"] = `Bearer ${token}`;
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (key) headers["Idempotency-Key"] = key;
  const options = { method, headers, body: body === undefined ? undefined : JSON.stringify(body) };
  return send(path, options);
}

export async function list(path, { limit = 50, offset = 0 } = {}) {
  return request(path + "?" + new URLSearchParams({ limit, offset }));
}

export async function collect(path, include = () => true, max = Infinity) {
  const items = [];
  let offset = 0;
  do {
    const page = await list(path, { offset });
    items.push(...page.itens.filter(include));
    offset = page.proximoOffset;
  } while (offset !== null && items.length < max);
  return items.slice(0, max);
}
