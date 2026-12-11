import { afterEach, describe, expect, it, vi } from 'vitest'
import { ordersApi } from './orders.js'

const apiRequestMock = vi.hoisted(() => vi.fn())
vi.mock('./auth.js', () => ({ apiRequest: apiRequestMock }))

afterEach(() => vi.clearAllMocks())

describe('orders API', () => {
  it('uses the shared client for manager and customer operations', async () => {
    apiRequestMock.mockResolvedValue({})
    await ordersApi.acceptedQuotes()
    await ordersApi.acceptedQuote(200)
    await ordersApi.create(200)
    await ordersApi.list()
    await ordersApi.get(300)
    await ordersApi.updateStatus(300, 'EN_ATENCION', 'En revisión')
    await ordersApi.mine()
    await ordersApi.mineDetail(300)

    expect(apiRequestMock.mock.calls.map(([path]) => path)).toEqual([
      '/orders/accepted-quotes', '/orders/accepted-quotes/200', '/orders/from-quote/200',
      '/orders', '/orders/300', '/orders/300/status', '/orders/mine', '/orders/mine/300',
    ])
    expect(apiRequestMock).toHaveBeenCalledWith('/orders/300/status', {
      method: 'PATCH', body: { estado: 'EN_ATENCION', observacion: 'En revisión' },
    })
  })
})
