const BASE = import.meta.env.VITE_API_URL || "/api";
const KEY = "votaciones.session";

export const API_BASE = BASE;

export const loadSession = () => {
  try {
    return JSON.parse(localStorage.getItem(KEY));
  } catch {
    return null;
  }
};

export const saveSession = (s) =>
  s
    ? localStorage.setItem(KEY, JSON.stringify(s))
    : localStorage.removeItem(KEY);

export class ApiError extends Error {
  constructor(message, status) {
    super(message);
    this.status = status;
  }
}

async function request(path, { method = "GET", body, anonymous = false } = {}) {
  const headers = {};
  if (body) headers["Content-Type"] = "application/json";
  const session = anonymous ? null : loadSession();
  if (session?.token) headers.Authorization = `Bearer ${session.token}`;

  let res;
  try {
    res = await fetch(BASE + path, {
      method,
      headers,
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(
      "No se pudo conectar con la API. Verifica que esté encendida en el puerto 8080.",
      0,
    );
  }

  if (res.status === 204) return null;
  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    /* respuesta sin JSON */
  }

  if (!res.ok) {
    let message = data?.error || `Error ${res.status}`;
    if (data?.details) message = Object.values(data.details).join(". ");
    if (res.status === 401 && session) {
      window.dispatchEvent(new Event("session-expired"));
      message = "Tu sesión expiró. Inicia sesión de nuevo.";
    }
    if (res.status === 403) message = "No tienes permisos para esta acción.";
    throw new ApiError(message, res.status);
  }
  return data;
}

const resource = (path) => ({
  list: (size = 100) => request(`${path}?page=0&size=${size}`),
  get: (id) => request(`${path}/${id}`),
  create: (body) => request(path, { method: "POST", body }),
  remove: (id) => request(`${path}/${id}`, { method: "DELETE" }),
});

export const api = {
  login: (body) =>
    request("/auth/login", { method: "POST", body, anonymous: true }),
  register: (body) =>
    request("/auth/register", { method: "POST", body, anonymous: true }),
  // Consulta el estado actualizado de aprobacion (PENDING / APPROVED / REJECTED)
  me: () => request("/auth/me"),
  elections: resource("/elections"),
  parties: resource("/parties"),
  candidates: resource("/candidates"),
  voters: {
    ...resource("/voters"),
    // Obtiene la foto de cedula del votante (solo ADMIN)
    getPhoto: (id) => request(`/voters/${id}/photo`),
    // Aprueba o rechaza la solicitud de un votante (solo ADMIN)
    review: (id, body) =>
      request(`/voters/${id}/review`, { method: "POST", body }),
  },
  votes: {
    list: () => request("/votes"),
    cast: (body) => request("/votes", { method: "POST", body }),
  },
  statistics: () => request("/votes/statistics"),
  admin: {
    streamUrl: (token) =>
      `${BASE}/admin/stream?token=${encodeURIComponent(token)}`,
    disconnect: () => request("/admin/stream/disconnect", { method: "POST" }),
    extensions: {
      list: () => request("/admin/extensions"),
      create: (body) => request("/admin/extensions", { method: "POST", body }),
      respond: (id, approved) =>
        request(`/admin/extensions/${id}/respond`, {
          method: "POST",
          body: { approved },
        }),
    },
  },
};
