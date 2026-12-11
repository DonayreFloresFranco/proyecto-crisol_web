import { apiRequest } from './auth.js'

export const catalogApi = {
  list: (query = '') => {
    const value = query.trim()
    const suffix = value ? `?q=${encodeURIComponent(value)}` : ''
    return apiRequest(`/catalog/products${suffix}`)
  },
  create: (product) => apiRequest('/catalog/products', { method: 'POST', body: product }),
  update: (id, product) => apiRequest(`/catalog/products/${id}`, { method: 'PUT', body: product }),
  setAvailability: (id, disponible) => apiRequest(`/catalog/products/${id}/availability`, {
    method: 'PATCH',
    body: { disponible },
  }),
}
