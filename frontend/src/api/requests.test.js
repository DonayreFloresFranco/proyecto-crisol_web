import { afterEach, describe, expect, it, vi } from 'vitest'
import { requestsApi } from './requests.js'

const apiRequestMock = vi.hoisted(() => vi.fn())
vi.mock('./auth.js', () => ({ apiRequest: apiRequestMock }))

afterEach(() => vi.clearAllMocks())

describe('requests API', () => {
  it('registers a request through the existing HTTP client with CSRF already handled', async () => {
    const payload = { productos: [{ idProducto: 19, cantidad: 2 }], plazoRequerido: '2026-12-31' }
    apiRequestMock.mockResolvedValue({ codigo: 'SOL-1' })

    await expect(requestsApi.create(payload)).resolves.toEqual({ codigo: 'SOL-1' })
    expect(apiRequestMock).toHaveBeenCalledWith('/requests', { method: 'POST', body: payload })
  })

  it('exposes evaluation operations without duplicating HTTP logic', async () => {
    apiRequestMock.mockResolvedValue({})
    await requestsApi.listPending()
    await requestsApi.get(100)
    await requestsApi.startEvaluation(100)
    await requestsApi.evaluate(100, { viable: false, motivo: 'Sin stock' })
    await requestsApi.addObservation(100, 'Falta información')

    expect(apiRequestMock.mock.calls.map(([path]) => path)).toEqual([
      '/requests', '/requests/100', '/requests/100/start-evaluation',
      '/requests/100/evaluate', '/requests/100/observations',
    ])
  })

  it('exposes own request list, detail, and tracking endpoints', async () => {
    apiRequestMock.mockResolvedValue([])
    await requestsApi.mine()
    await requestsApi.mineDetail(100)
    await requestsApi.tracking(100)

    expect(apiRequestMock.mock.calls.map(([path]) => path)).toEqual([
      '/requests/mine', '/requests/mine/100', '/requests/mine/100/tracking',
    ])
  })
})
