import { afterEach, describe, expect, it, vi } from 'vitest'
import { historyApi } from './history.js'

vi.mock('./auth.js', () => ({ apiRequest: vi.fn() }))
import { apiRequest } from './auth.js'

afterEach(() => vi.clearAllMocks())

describe('historyApi', () => {
  it('requests history and encodes optional date filters', async () => {
    apiRequest.mockResolvedValue([])
    await historyApi.get('COTIZACION', 10, {
      desde: '2026-11-01T00:00:00', hasta: '2026-11-30T23:59:59',
    })
    expect(apiRequest).toHaveBeenCalledWith(
      '/history/COTIZACION/10?desde=2026-11-01T00%3A00%3A00&hasta=2026-11-30T23%3A59%3A59',
    )
  })

  it('propagates API failures to the caller', async () => {
    const failure = new Error('forbidden')
    apiRequest.mockRejectedValue(failure)
    await expect(historyApi.get('PEDIDO', 9)).rejects.toBe(failure)
  })
})
