import { apiRequest } from './auth.js'

export const ordersApi = {
  acceptedQuotes: () => apiRequest('/orders/accepted-quotes'),
  acceptedQuote: (id) => apiRequest(`/orders/accepted-quotes/${id}`),
  create: (idQuote) => apiRequest(`/orders/from-quote/${idQuote}`, { method: 'POST' }),
  list: () => apiRequest('/orders'),
  get: (id) => apiRequest(`/orders/${id}`),
  updateStatus: (id, estado, observacion) => apiRequest(`/orders/${id}/status`, {
    method: 'PATCH',
    body: { estado, observacion: observacion.trim() || null },
  }),
  mine: () => apiRequest('/orders/mine'),
  mineDetail: (id) => apiRequest(`/orders/mine/${id}`),
}
