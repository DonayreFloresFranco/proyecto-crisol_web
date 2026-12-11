import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import App from './App.jsx'
import { AuthProvider } from './features/auth/AuthProvider.jsx'

vi.mock('./api/catalog.js', () => ({ catalogApi: { list: vi.fn().mockResolvedValue([]) } }))
vi.mock('./api/requests.js', () => ({
  requestsApi: {
    create: vi.fn(), listPending: vi.fn().mockResolvedValue([]), get: vi.fn(),
    startEvaluation: vi.fn(), evaluate: vi.fn(), addObservation: vi.fn(),
  },
}))
vi.mock('./api/orders.js', () => ({
  ordersApi: {
    acceptedQuotes: vi.fn().mockResolvedValue([]), acceptedQuote: vi.fn(), create: vi.fn(),
    list: vi.fn().mockResolvedValue([]), get: vi.fn(), updateStatus: vi.fn(),
    mine: vi.fn().mockResolvedValue([]), mineDetail: vi.fn(),
  },
}))
vi.mock('./api/reports.js', () => ({ reportsApi: {
  requests: vi.fn().mockResolvedValue({ total: 0, porEstado: [], porPeriodo: [] }),
  quotes: vi.fn().mockResolvedValue({ total: 0, subtotalOfertado: 0, igvOfertado: 0, totalOfertado: 0, porEstado: [], porPeriodo: [] }),
  orders: vi.fn().mockResolvedValue({ total: 0, montoTotal: 0, porEstado: [], porPeriodo: [] }),
} }))
vi.mock('./api/quotes.js', () => ({
  quotesApi: {
    evaluatedRequests: vi.fn().mockResolvedValue([]), create: vi.fn(), list: vi.fn().mockResolvedValue([]),
    changeRequests: vi.fn().mockResolvedValue([]), get: vi.fn(), update: vi.fn(), send: vi.fn(),
    newVersion: vi.fn(), rejectChanges: vi.fn(), mine: vi.fn().mockResolvedValue([]),
    mineDetail: vi.fn(), respond: vi.fn(),
  },
}))

const identities = {
  ADMINISTRADOR: {
    idUsuario: 1, nombreCompleto: 'Alicia Admin', correo: 'admin@crisol.pe', rol: 'ADMINISTRADOR',
    idCliente: null, razonSocialCliente: null, permisos: ['CU01', 'CU02'],
  },
  CLIENTE: {
    idUsuario: 2, nombreCompleto: 'Carlos Cliente', correo: 'cliente@empresa.pe', rol: 'CLIENTE',
    idCliente: 14, razonSocialCliente: 'Empresa Prueba', permisos: ['CU01', 'CU04', 'CU05', 'CU08'],
  },
  ASESOR: {
    idUsuario: 3, nombreCompleto: 'Alicia Asesora', correo: 'asesora@crisol.pe', rol: 'ASESOR',
    idCliente: null, razonSocialCliente: null, permisos: ['CU01', 'CU03', 'CU06', 'CU07', 'CU09', 'CU13'],
  },
  RESPONSABLE_PEDIDOS: {
    idUsuario: 4, nombreCompleto: 'Pedro Responsable', correo: 'responsable@crisol.pe',
    rol: 'RESPONSABLE_PEDIDOS', idCliente: null, razonSocialCliente: null,
    permisos: ['CU01', 'CU10', 'CU11', 'CU13'],
  },
}

function jsonResponse(body, status = 200) {
  return { status, ok: status >= 200 && status < 300, json: vi.fn().mockResolvedValue(body) }
}

function renderApp(initialEntry = '/') {
  return render(
    <MemoryRouter initialEntries={[initialEntry]}>
      <AuthProvider><App /></AuthProvider>
    </MemoryRouter>,
  )
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('session and route guards', () => {
  it('redirects an unauthenticated visit to the login page', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ status: 401 }, 401)))
    renderApp('/admin/clients')

    expect(await screen.findByRole('heading', { name: /Inicia sesión/ })).toBeInTheDocument()
  })

  it('loads identity and permissions from /me before allowing an administrator route', async () => {
    const fetchMock = vi.fn((url) => {
      if (url === '/api/v1/auth/me') return Promise.resolve(jsonResponse(identities.ADMINISTRADOR))
      if (url === '/api/v1/admin/clients' || url === '/api/v1/admin/users') return Promise.resolve(jsonResponse([]))
      return Promise.resolve(jsonResponse({ detail: 'not found' }, 404))
    })
    vi.stubGlobal('fetch', fetchMock)
    renderApp('/admin/clients')

    expect(await screen.findByRole('heading', { name: 'Clientes y usuarios' })).toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledWith('/api/v1/auth/me', expect.objectContaining({ credentials: 'include' }))
  })

  it('denies the administrator route to a CLIENTE', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/admin/clients')

    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Clientes y usuarios' })).not.toBeInTheDocument()
  })

  it('allows only an ASESOR to open the catalog route', async () => {
    const fetchAdvisor = vi.fn((url) => {
      if (url === '/api/v1/auth/me') return Promise.resolve(jsonResponse(identities.ASESOR))
      if (url === '/api/v1/catalog/products') return Promise.resolve(jsonResponse([]))
      return Promise.resolve(jsonResponse({ detail: 'not found' }, 404))
    })
    vi.stubGlobal('fetch', fetchAdvisor)
    renderApp('/catalog')
    expect(await screen.findByRole('heading', { name: 'Productos' })).toBeInTheDocument()

    cleanup()
    for (const identity of [identities.CLIENTE, identities.ADMINISTRADOR]) {
      vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identity)))
      renderApp('/catalog')
      expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
      cleanup()
    }
  })

  it('allows only a CLIENTE to open the new request route', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/requests/new')
    expect(await screen.findByRole('heading', { name: 'Nueva solicitud' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.ASESOR)))
    renderApp('/requests/new')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
  })

  it('allows only an ASESOR to open the received requests route', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.ASESOR)))
    renderApp('/requests')
    expect(await screen.findByRole('heading', { name: 'Solicitudes recibidas' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/requests')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
  })

  it('exposes quote routes only to ASESOR and CLIENTE', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.ASESOR)))
    renderApp('/quotes')
    expect(await screen.findByRole('heading', { name: 'Cotizaciones' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/quotes')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.ADMINISTRADOR)))
    renderApp('/quotes/mine')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
  })

  it('restricts order routes to RESPONSABLE_PEDIDOS and CLIENTE', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.RESPONSABLE_PEDIDOS)))
    renderApp('/orders')
    expect(await screen.findByRole('heading', { name: 'Pedidos' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/orders')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.CLIENTE)))
    renderApp('/orders/mine')
    expect(await screen.findByRole('heading', { name: 'Mis pedidos' })).toBeInTheDocument()

    cleanup()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse(identities.ASESOR)))
    renderApp('/orders/mine')
    expect(await screen.findByRole('heading', { name: 'No tienes acceso a esta sección.' })).toBeInTheDocument()
  })

  it('clears local identity and requests login after a protected API reports 401', async () => {
    const fetchMock = vi.fn((url) => {
      if (url === '/api/v1/auth/me') return Promise.resolve(jsonResponse(identities.ADMINISTRADOR))
      if (url === '/api/v1/admin/clients' || url === '/api/v1/admin/users') {
        return Promise.resolve(jsonResponse({ status: 401 }, 401))
      }
      return Promise.resolve(jsonResponse({ status: 401 }, 401))
    })
    vi.stubGlobal('fetch', fetchMock)
    renderApp('/admin/clients')

    expect(await screen.findByRole('heading', { name: /Inicia sesión/ })).toBeInTheDocument()
  })

  it('closes the server session through CSRF-protected logout', async () => {
    const fetchMock = vi.fn((url) => {
      if (url === '/api/v1/auth/me') return Promise.resolve(jsonResponse(identities.ADMINISTRADOR))
      if (url === '/api/v1/auth/csrf') {
        return Promise.resolve(jsonResponse({ headerName: 'X-CSRF-TOKEN', token: 'csrf' }))
      }
      if (url === '/api/v1/auth/logout') return Promise.resolve({ status: 204, ok: true })
      return Promise.resolve(jsonResponse({ detail: 'unexpected' }, 404))
    })
    vi.stubGlobal('fetch', fetchMock)
    renderApp('/')

    expect(await screen.findByRole('heading', { name: 'Hola, Alicia.' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(await screen.findByRole('heading', { name: /Inicia sesión/ })).toBeInTheDocument()
    expect(fetchMock.mock.calls.find(([url]) => url === '/api/v1/auth/logout')[1]).toMatchObject({
      method: 'POST', credentials: 'include', headers: expect.objectContaining({ 'X-CSRF-TOKEN': 'csrf' }),
    })
  })
})
