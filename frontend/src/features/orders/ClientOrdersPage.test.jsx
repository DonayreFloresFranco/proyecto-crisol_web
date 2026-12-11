import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ClientOrdersPage from './ClientOrdersPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const summary = {
  idPedido: 300, codigo: 'PED-1', codigoCotizacion: 'COT-1', razonSocial: 'Empresa Prueba',
  monto: '118.00', fechaGeneracion: '2026-12-02T10:00:00', estado: 'EN_ATENCION',
}
const detail = {
  ...summary, fechaGeneracion: '2026-12-02T10:00:00', observaciones: 'En revisión', nombreResponsable: 'Responsable',
  cotizacion: {
    idCotizacion: 200, codigo: 'COT-1', version: 1, razonSocial: 'Empresa Prueba', ruc: '20123456789',
    subtotal: '100.00', igv: '18.00', total: '118.00', condiciones: 'Pago al contado', plazoEntregaDias: 5,
    estado: 'ACEPTADA', lineas: [{
      idProducto: 19, codigo: 'LIB-19', titulo: 'Libro', cantidad: 2,
      precioUnitario: '50.00', subtotal: '100.00', disponibleActual: true,
    }],
  },
}
const mocks = vi.hoisted(() => ({ mine: vi.fn(), mineDetail: vi.fn() }))
vi.mock('../../api/orders.js', () => ({ ordersApi: mocks }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true, status: 200,
    json: () => Promise.resolve({
      idUsuario: 5, nombreCompleto: 'Cliente', correo: 'cliente@empresa.pe', rol: 'CLIENTE',
      idCliente: 7, razonSocialCliente: 'Empresa Prueba', permisos: ['CU01', 'CU04', 'CU05', 'CU08'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><ClientOrdersPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('ClientOrdersPage', () => {
  it('lists own orders and shows state, related quote and manager observations', async () => {
    mocks.mine.mockResolvedValue([summary])
    mocks.mineDetail.mockResolvedValue(detail)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /PED-1/ }))

    expect(await screen.findByText('En revisión')).toBeInTheDocument()
    expect(screen.getAllByText('S/ 118.00')).toHaveLength(2)
    expect(screen.getAllByText('EN_ATENCION')).toHaveLength(2)
  })

  it('shows an empty state when the company has no orders', async () => {
    mocks.mine.mockResolvedValue([])
    renderPage()

    expect(await screen.findByText('Todavía no hay pedidos para tu empresa.')).toBeInTheDocument()
  })

  it('shows a generic error and hides backend details', async () => {
    mocks.mine.mockRejectedValue(new Error('private sql details'))
    renderPage()

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudieron cargar tus pedidos')
    expect(screen.queryByText('private sql details')).not.toBeInTheDocument()
  })
})
