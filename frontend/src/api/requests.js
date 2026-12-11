import { apiRequest } from './auth.js'

export const requestsApi = {
  create: (request) => apiRequest('/requests', { method: 'POST', body: request }),
  listPending: () => apiRequest('/requests'),
  get: (id) => apiRequest(`/requests/${id}`),
  mine: () => apiRequest('/requests/mine'),
  mineDetail: (id) => apiRequest(`/requests/mine/${id}`),
  tracking: (id) => apiRequest(`/requests/mine/${id}/tracking`),
  startEvaluation: (id) => apiRequest(`/requests/${id}/start-evaluation`, { method: 'POST' }),
  evaluate: (id, evaluation) => apiRequest(`/requests/${id}/evaluate`, {
    method: 'POST',
    body: evaluation,
  }),
  addObservation: (id, observacion) => apiRequest(`/requests/${id}/observations`, {
    method: 'POST',
    body: { observacion },
  }),
}
