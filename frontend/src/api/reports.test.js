import { afterEach, describe, expect, it, vi } from 'vitest'
import { reportsApi } from './reports.js'

const apiRequestMock = vi.hoisted(() => vi.fn())
vi.mock('./auth.js', () => ({ apiRequest: apiRequestMock }))

afterEach(() => vi.clearAllMocks())

describe('reports API', () => {
  it('sends date and optional status filters for each report type', async () => {
    apiRequestMock.mockResolvedValue({ total: 1 })
    const filters = { desde: '2026-12-01', hasta: '2026-12-31', estado: 'ACEPTADA' }
    await reportsApi.requests(filters)
    await reportsApi.quotes(filters)
    await reportsApi.orders({ ...filters, estado: '' })
    expect(apiRequestMock.mock.calls.map(([path]) => path)).toEqual([
      '/reports/requests?desde=2026-12-01&hasta=2026-12-31&estado=ACEPTADA',
      '/reports/quotes?desde=2026-12-01&hasta=2026-12-31&estado=ACEPTADA',
      '/reports/orders?desde=2026-12-01&hasta=2026-12-31',
    ])
  })

  it('passes through API failures', async () => {
    const failure = new Error('forbidden')
    apiRequestMock.mockRejectedValue(failure)
    await expect(reportsApi.quotes({ desde: '2026-12-01', hasta: '2026-12-31' })).rejects.toBe(failure)
  })
})
