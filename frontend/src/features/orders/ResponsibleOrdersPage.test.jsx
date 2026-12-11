import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ResponsibleOrdersPage from './ResponsibleOrdersPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const accepted = [{
  idCotizacion: 200, codigo: 'COT-1', version: 1, razonSocial: 'Empresa Prueba',
  fechaEmision: '2026-12-01T10:00:00', fechaVigencia: '2026-12-31', estado: 'ACEPTADA', total: '118.00',
}]
const quoteDetail = {
  ...accepted[0], ruc: '20123456789', condiciones: 'Pago al contado', plazoEntregaDias: 5,
  subtotal: '100.00', igv: '18.00', tipoRespuesta: 'ACEPTACION', comentarioRespuesta: null,
  lineas: [{
    idProducto: 19, codigo: 'LIB-19', titulo: 'Libro', cantidad: 2,
    precioUnitario: '50.00', subtotal: '100.00', disponibleActual: true,
  }],
}
const orderCreated = {
  idPedido: 300, codigo: 'PED-1', estado: 'GENERADO', fechaGeneracion: '2026-12-02T10:00:00',
  observaciones: null, nombreResponsable: 'Responsable',
  cotizacion: quoteDetail,
}
const orderSummary = {
  idPedido: 300, codigo: 'PED-1', codigoCotizacion: 'COT-1', razonSocial: 'Empresa Prueba',
  monto: '118.00', fechaGeneracion: '2026-12-02T10:00:00', estado: 'GENERADO',
}

const mocks = vi.hoisted(() => ({
  acceptedQuotes: vi.fn(), acceptedQuote: vi.fn(), create: vi.fn(), list: vi.fn(),
  get: vi.fn(), updateStatus: vi.fn(),
}))
vi.mock('../../api/orders.js', () => ({ ordersApi: mocks }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true, status: 200,
    json: () => Promise.resolve({
      idUsuario: 9, nombreCompleto: 'Responsable', correo: 'responsable@crisol.pe',
      rol: 'RESPONSABLE_PEDIDOS', permisos: ['CU01', 'CU10', 'CU11', 'CU13'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><ResponsibleOrdersPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

function baseMocks() {
  mocks.acceptedQuotes.mockResolvedValue(accepted)
  mocks.list.mockResolvedValue([])
}

describe('ResponsibleOrdersPage', () => {
  it('lists accepted quotes and reviews their detail before generating', async () => {
    baseMocks()
    mocks.acceptedQuote.mockResolvedValue(quoteDetail)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))

    expect(await screen.findByText('Empresa Prueba')).toBeInTheDocument()
    expect(screen.getAllByText('S/ 118.00')).toHaveLength(2)
    expect(screen.getByRole('button', { name: 'Confirmar y generar pedido' })).toBeInTheDocument()
  })

  it('confirms generation and shows the generated code', async () => {
    vi.stubGlobal('confirm', vi.fn(() => true))
    baseMocks()
    mocks.acceptedQuote.mockResolvedValue(quoteDetail)
    mocks.create.mockResolvedValue(orderCreated)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Confirmar y generar pedido' }))

    expect(window.confirm).toHaveBeenCalledOnce()
    await waitFor(() => expect(mocks.create).toHaveBeenCalledWith(200))
    expect(await screen.findByText(/Pedido PED-1 generado correctamente/)).toBeInTheDocument()
  })

  it('does not create anything when generation is cancelled', async () => {
    vi.stubGlobal('confirm', vi.fn(() => false))
    baseMocks()
    mocks.acceptedQuote.mockResolvedValue(quoteDetail)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Confirmar y generar pedido' }))

    expect(mocks.create).not.toHaveBeenCalled()
  })

  it('updates status with an optional observation', async () => {
    baseMocks()
    mocks.list.mockResolvedValue([orderSummary])
    mocks.get.mockResolvedValue(orderCreated)
    mocks.updateStatus.mockResolvedValue({ ...orderCreated, estado: 'EN_ATENCION', observaciones: 'En revisión' })
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /PED-1/ }))
    fireEvent.change(await screen.findByLabelText('Observación (opcional)'), {
      target: { value: 'En revisión' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Poner en atención' }))

    await waitFor(() => expect(mocks.updateStatus)
      .toHaveBeenCalledWith(300, 'EN_ATENCION', 'En revisión'))
  })

  it('shows empty lists and generic errors', async () => {
    mocks.acceptedQuotes.mockResolvedValue([])
    mocks.list.mockResolvedValue([])
    renderPage()

    expect(await screen.findByText(/No hay cotizaciones aceptadas pendientes/)).toBeInTheDocument()
    expect(screen.getByText(/Todavía no se han generado pedidos/)).toBeInTheDocument()
  })
})
