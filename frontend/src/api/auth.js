const API_ROOT = '/api/v1'
const SESSION_EXPIRED_EVENT = 'crisol:session-expired'

export class ApiError extends Error {
  constructor(status, message) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

function safeMessage(status, responseBody) {
  if (status === 401) {
    return 'No se pudo iniciar sesión. Revisa tus credenciales o contacta al administrador.'
  }
  if (status === 403) {
    return 'No tienes permiso para realizar esta acción.'
  }
  if (status === 404) {
    return 'No se encontró el recurso solicitado.'
  }
  if (status === 409 || status === 400) {
    return responseBody?.detail || 'Revisa los datos enviados.'
  }
  return 'No fue posible completar la solicitud. Inténtalo nuevamente.'
}

async function readJson(response) {
  if (response.status === 204) return null
  try {
    return await response.json()
  } catch {
    return null
  }
}

export async function fetchCsrf() {
  let response
  try {
    response = await fetch(`${API_ROOT}/auth/csrf`, {
      method: 'GET',
      credentials: 'include',
      headers: { Accept: 'application/json' },
    })
  } catch {
    throw new ApiError(0, 'No fue posible conectar con el servidor. Inténtalo nuevamente.')
  }

  const body = await readJson(response)
  if (!response.ok || !body?.headerName || !body?.token) {
    throw new ApiError(response.status, safeMessage(response.status, body))
  }
  return body
}

export async function apiRequest(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const headers = { Accept: 'application/json', ...options.headers }
  const request = { method, credentials: 'include', headers }

  if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
    request.body = JSON.stringify(options.body)
  }

  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const csrf = await fetchCsrf()
    headers[csrf.headerName] = csrf.token
  }

  let response
  try {
    response = await fetch(`${API_ROOT}${path}`, request)
  } catch {
    throw new ApiError(0, 'No fue posible conectar con el servidor. Inténtalo nuevamente.')
  }

  const body = await readJson(response)
  if (!response.ok) {
    if (response.status === 401 && options.expireOnUnauthorized !== false) {
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
    }
    throw new ApiError(response.status, safeMessage(response.status, body))
  }
  return body
}

export function getCurrentUser() {
  return apiRequest('/auth/me', { expireOnUnauthorized: false })
}

export function login(credentials) {
  return apiRequest('/auth/login', {
    method: 'POST',
    body: credentials,
    expireOnUnauthorized: false,
  })
}

export function logout() {
  return apiRequest('/auth/logout', { method: 'POST', expireOnUnauthorized: false })
}

export const sessionExpiredEvent = SESSION_EXPIRED_EVENT
