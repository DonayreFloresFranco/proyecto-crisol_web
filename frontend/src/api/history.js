import { apiRequest } from './auth.js'

export const historyApi = {
  get: (tipoEntidad, idEntidad, filters = {}) => {
    const query = new URLSearchParams()
    if (filters.desde) query.set('desde', filters.desde)
    if (filters.hasta) query.set('hasta', filters.hasta)
    const suffix = query.size ? `?${query.toString()}` : ''
    return apiRequest(`/history/${encodeURIComponent(tipoEntidad)}/${idEntidad}${suffix}`)
  },
}
