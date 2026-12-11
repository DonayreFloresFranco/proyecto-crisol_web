import { apiRequest } from './auth.js'

function params({ desde, hasta, estado }) {
  const query = new URLSearchParams({ desde, hasta })
  if (estado) query.set('estado', estado)
  return query.toString()
}

export const reportsApi = {
  requests: (filters) => apiRequest(`/reports/requests?${params(filters)}`),
  quotes: (filters) => apiRequest(`/reports/quotes?${params(filters)}`),
  orders: (filters) => apiRequest(`/reports/orders?${params(filters)}`),
}
