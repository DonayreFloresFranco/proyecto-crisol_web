import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiRequest, fetchCsrf, getCurrentUser, login } from './auth.js'

function response(body, status = 200) {
  return { status, ok: status >= 200 && status < 300, json: vi.fn().mockResolvedValue(body) }
}

afterEach(() => vi.unstubAllGlobals())

describe('auth API', () => {
  it('obtains CSRF data with the session cookie included', async () => {
    const fetchMock = vi.fn().mockResolvedValue(response({
      headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'masked-token',
    }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(fetchCsrf()).resolves.toMatchObject({ headerName: 'X-CSRF-TOKEN', token: 'masked-token' })
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/auth/csrf', expect.objectContaining({
      method: 'GET', credentials: 'include',
    }))
  })

  it('sends login with CSRF header and browser-managed session credentials', async () => {
    const identity = { idUsuario: 1, correo: 'admin@crisol.pe', rol: 'ADMINISTRADOR' }
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(response({ headerName: 'X-CSRF-TOKEN', token: 'csrf-value' }))
      .mockResolvedValueOnce(response(identity))
    vi.stubGlobal('fetch', fetchMock)

    await expect(login({ correo: 'admin@crisol.pe', contrasena: 'secret' })).resolves.toEqual(identity)
    expect(fetchMock.mock.calls[1][0]).toBe('/api/v1/auth/login')
    expect(fetchMock.mock.calls[1][1]).toMatchObject({
      method: 'POST', credentials: 'include',
      headers: expect.objectContaining({ 'X-CSRF-TOKEN': 'csrf-value' }),
    })
    expect(fetchMock.mock.calls[1][1].body).toBe(JSON.stringify({ correo: 'admin@crisol.pe', contrasena: 'secret' }))
  })

  it('treats a 401 from /me as an expired or absent session', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(response({ status: 401 }, 401)))
    await expect(getCurrentUser()).rejects.toMatchObject({ status: 401 })
  })

  it('signals session expiry for protected API requests', async () => {
    const fetchMock = vi.fn().mockResolvedValue(response({ detail: 'generic' }, 401))
    vi.stubGlobal('fetch', fetchMock)
    const expired = vi.fn()
    window.addEventListener('crisol:session-expired', expired)

    await expect(apiRequest('/admin/clients')).rejects.toMatchObject({ status: 401 })
    expect(expired).toHaveBeenCalledOnce()
    window.removeEventListener('crisol:session-expired', expired)
  })
})
