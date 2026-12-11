import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import App from '../../App.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

vi.mock('../../api/catalog.js', () => ({ catalogApi: { list: vi.fn().mockResolvedValue([]) } }))
vi.mock('../../api/requests.js', () => ({
  requestsApi: {
    create: vi.fn(), listPending: vi.fn().mockResolvedValue([]), get: vi.fn(),
    startEvaluation: vi.fn(), evaluate: vi.fn(), addObservation: vi.fn(),
  },
}))
vi.mock('../../api/quotes.js', () => ({
  quotesApi: {
    evaluatedRequests: vi.fn().mockResolvedValue([]), create: vi.fn(), list: vi.fn().mockResolvedValue([]),
    changeRequests: vi.fn().mockResolvedValue([]), get: vi.fn(), update: vi.fn(), send: vi.fn(),
    newVersion: vi.fn(), rejectChanges: vi.fn(), mine: vi.fn().mockResolvedValue([]),
    mineDetail: vi.fn(), respond: vi.fn(),
  },
}))
vi.mock('../../api/orders.js', () => ({
  ordersApi: {
    acceptedQuotes: vi.fn().mockResolvedValue([]), acceptedQuote: vi.fn(), create: vi.fn(),
    list: vi.fn().mockResolvedValue([]), get: vi.fn(), updateStatus: vi.fn(),
    mine: vi.fn().mockResolvedValue([]), mineDetail: vi.fn(),
  },
}))

const identities = {
  ADMINISTRADOR: { idUsuario: 1, nombreCompleto: 'Ana Admin', correo: 'admin@crisol.pe', rol: 'ADMINISTRADOR' },
  ASESOR: { idUsuario: 2, nombreCompleto: 'Luis Asesor', correo: 'asesor@crisol.pe', rol: 'ASESOR' },
  RESPONSABLE_PEDIDOS: { idUsuario: 3, nombreCompleto: 'Pedro Responsable', correo: 'pedidos@crisol.pe', rol: 'RESPONSABLE_PEDIDOS' },
  CLIENTE: { idUsuario: 4, nombreCompleto: 'Carlos Cliente', correo: 'cliente@empresa.pe', rol: 'CLIENTE', idCliente: 7, razonSocialCliente: 'Empresa Prueba' },
}

async function renderFor(role, path = '/') {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true, status: 200, json: () => Promise.resolve(identities[role]),
  }))
  render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider><App /></AuthProvider>
    </MemoryRouter>,
  )
  return within(await screen.findByRole('navigation', { name: 'Navegación principal' }))
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('navegación por rol', () => {
  it('muestra solo los accesos del administrador', async () => {
    const sidebar = await renderFor('ADMINISTRADOR')
    expect(await screen.findByRole('heading', { name: /Hola, Ana/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Clientes y usuarios/ })).toBeInTheDocument()
    expect(sidebar.queryByRole('link', { name: /Catálogo de productos/ })).not.toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Estado del sistema/ })).toBeInTheDocument()
  })

  it('muestra catálogo, solicitudes y cotizaciones al asesor', async () => {
    const sidebar = await renderFor('ASESOR')
    expect(await screen.findByRole('heading', { name: /Hola, Luis/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Catálogo de productos/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Solicitudes recibidas/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Cotizaciones/ })).toBeInTheDocument()
    expect(sidebar.queryByRole('link', { name: /Pedidos corporativos/ })).not.toBeInTheDocument()
  })

  it('muestra pedidos al responsable, sin accesos de solo lectura', async () => {
    const sidebar = await renderFor('RESPONSABLE_PEDIDOS')
    expect(await screen.findByRole('heading', { name: /Hola, Pedro/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Pedidos corporativos/ })).toBeInTheDocument()
    expect(sidebar.queryByRole('link', { name: /Mis pedidos/ })).not.toBeInTheDocument()
  })

  it('muestra al cliente solo sus accesos de lectura y solicitud', async () => {
    const sidebar = await renderFor('CLIENTE')
    expect(await screen.findByRole('heading', { name: /Hola, Carlos/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Nueva solicitud/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Mis cotizaciones/ })).toBeInTheDocument()
    expect(sidebar.getByRole('link', { name: /Mis pedidos/ })).toBeInTheDocument()
    expect(sidebar.queryByRole('link', { name: /Clientes y usuarios/ })).not.toBeInTheDocument()
  })

  it('resalta la sección activa y mantiene el cierre de sesión', async () => {
    await renderFor('ASESOR', '/catalog')
    expect(await screen.findByRole('heading', { name: 'Productos' })).toBeInTheDocument()
    const sidebar = screen.getByRole('navigation', { name: 'Navegación principal' })
    expect(within(sidebar).getByRole('link', { name: /Catálogo de productos/ }).className)
      .toContain('app-nav-link--active')
    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeInTheDocument()
  })

  it('usa el logotipo oficial sin filtros y ofrece salto al contenido', async () => {
    await renderFor('ASESOR')
    const logos = screen.getAllByAltText('Librerías Crisol')
    expect(logos).toHaveLength(1)
    logos.forEach((logo) => {
      expect(logo).toHaveAttribute('src', '/logo_crisol_blue.png')
      expect(logo).toHaveAttribute('width', '399')
      expect(logo).toHaveAttribute('height', '76')
      expect(logo.closest('.crisol-brand').className).not.toContain('inverse')
    })
    expect(screen.getByRole('link', { name: 'Saltar al contenido principal' })).toBeInTheDocument()
  })
})
