import { apiRequest } from './auth.js'

export const adminApi = {
  listClients: () => apiRequest('/admin/clients'),
  createClient: (client) => apiRequest('/admin/clients', { method: 'POST', body: client }),
  updateClient: (id, client) => apiRequest(`/admin/clients/${id}`, { method: 'PUT', body: client }),
  deactivateClient: (id) => apiRequest(`/admin/clients/${id}/deactivate`, { method: 'POST' }),
  listUsers: () => apiRequest('/admin/users'),
  createUser: (user) => apiRequest('/admin/users', { method: 'POST', body: user }),
  updateUser: (id, user) => apiRequest(`/admin/users/${id}`, { method: 'PUT', body: user }),
  deactivateUser: (id) => apiRequest(`/admin/users/${id}/deactivate`, { method: 'POST' }),
}
