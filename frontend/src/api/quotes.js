import { apiRequest } from './auth.js'

export const quotesApi = {
  evaluatedRequests: () => apiRequest('/quotes/requests/evaluated'),
  create: (quote) => apiRequest('/quotes', { method: 'POST', body: quote }),
  list: () => apiRequest('/quotes'),
  changeRequests: () => apiRequest('/quotes/change-requests'),
  get: (id) => apiRequest(`/quotes/${id}`),
  update: (id, lineas) => apiRequest(`/quotes/${id}`, { method: 'PUT', body: { lineas } }),
  send: (id) => apiRequest(`/quotes/${id}/send`, { method: 'POST' }),
  newVersion: (id, quote) => apiRequest(`/quotes/${id}/versions`, { method: 'POST', body: quote }),
  rejectChanges: (id, motivo) => apiRequest(`/quotes/${id}/reject-changes`, {
    method: 'POST', body: { motivo },
  }),
  mine: () => apiRequest('/quotes/mine'),
  mineDetail: (id) => apiRequest(`/quotes/mine/${id}`),
  respond: (id, respuesta) => apiRequest(`/quotes/${id}/respond`, { method: 'POST', body: respuesta }),
}
