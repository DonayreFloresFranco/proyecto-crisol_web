import { afterEach, describe, expect, it, vi } from 'vitest'
import { quotesApi } from './quotes.js'

const apiRequestMock = vi.hoisted(() => vi.fn())
vi.mock('./auth.js', () => ({ apiRequest: apiRequestMock }))

afterEach(() => vi.clearAllMocks())

describe('quotes API', () => {
  it('reuses the shared HTTP client for advisor and client operations', async () => {
    apiRequestMock.mockResolvedValue({})
    await quotesApi.evaluatedRequests()
    await quotesApi.create({ idSolicitud: 100 })
    await quotesApi.list()
    await quotesApi.changeRequests()
    await quotesApi.get(200)
    await quotesApi.update(200, [])
    await quotesApi.send(200)
    await quotesApi.newVersion(200, {})
    await quotesApi.rejectChanges(200, 'no viable')
    await quotesApi.mine()
    await quotesApi.mineDetail(200)
    await quotesApi.respond(200, { accion: 'ACEPTAR' })

    expect(apiRequestMock.mock.calls.map(([path]) => path)).toEqual([
      '/quotes/requests/evaluated', '/quotes', '/quotes', '/quotes/change-requests',
      '/quotes/200', '/quotes/200', '/quotes/200/send', '/quotes/200/versions',
      '/quotes/200/reject-changes', '/quotes/mine', '/quotes/mine/200', '/quotes/200/respond',
    ])
    expect(apiRequestMock).toHaveBeenCalledWith('/quotes/200/send', { method: 'POST' })
  })
})
