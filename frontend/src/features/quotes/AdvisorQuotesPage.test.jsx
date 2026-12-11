import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import AdvisorQuotesPage from './AdvisorQuotesPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const evaluated = [{
  idSolicitud: 100, codigo: 'SOL-1', razonSocial: 'Empresa Prueba',
  fechaRegistro: '2026-12-01T10:00:00', plazoRequerido: '2026-12-31', estado: 'EVALUADA',
}]
const requestDetail = {
  idSolicitud: 100, codigo: 'SOL-1', razonSocial: 'Empresa Prueba', ruc: '20123456789',
  fechaRegistro: '2026-12-01T10:00:00', plazoRequerido: '2026-12-31', observaciones: null,
  estado: 'EVALUADA', idCliente: 7, nombreRegistrador: 'Cliente',
  productos: [{
    idProducto: 19, codigo: 'LIB-019', titulo: 'Libro P4', categoria: 'Literatura',
    cantidad: 2, observacion: null, disponible: true,
  }],
}
const created = {
  idCotizacion: 200, codigo: 'COT-1', version: 1, idSolicitud: 100, codigoSolicitud: 'SOL-1',
  razonSocial: 'Empresa Prueba', ruc: '20123456789', fechaEmision: '2026-12-01T10:00:00',
  fechaVigencia: '2026-12-31', condiciones: null, plazoEntregaDias: 5,
  subtotal: '100.00', igv: '18.00', total: '118.00', estado: 'BORRADOR',
  tipoRespuesta: null, comentarioRespuesta: null,
  lineas: [{
    idProducto: 19, codigo: 'LIB-019', titulo: 'Libro P4', cantidad: 2,
    precioUnitario: '50.00', subtotal: '100.00', disponibleActual: true,
  }],
}

const mocks = vi.hoisted(() => ({
  evaluatedRequests: vi.fn(),
  list: vi.fn(),
  changeRequests: vi.fn(),
  get: vi.fn(),
  create: vi.fn(),
  send: vi.fn(),
  newVersion: vi.fn(),
  rejectChanges: vi.fn(),
  requestGet: vi.fn(),
  catalogList: vi.fn(),
}))

vi.mock('../../api/quotes.js', () => ({
  quotesApi: {
    evaluatedRequests: mocks.evaluatedRequests,
    list: mocks.list,
    changeRequests: mocks.changeRequests,
    get: mocks.get,
    create: mocks.create,
    send: mocks.send,
    newVersion: mocks.newVersion,
    rejectChanges: mocks.rejectChanges,
  },
}))
vi.mock('../../api/requests.js', () => ({ requestsApi: { get: mocks.requestGet } }))
vi.mock('../../api/catalog.js', () => ({ catalogApi: { list: mocks.catalogList } }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true, status: 200,
    json: () => Promise.resolve({
      idUsuario: 3, nombreCompleto: 'Ana Asesora', correo: 'asesora@crisol.pe',
      rol: 'ASESOR', permisos: ['CU01', 'CU03', 'CU06', 'CU07'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><AdvisorQuotesPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

function baseMocks() {
  mocks.evaluatedRequests.mockResolvedValue(evaluated)
  mocks.list.mockResolvedValue([])
  mocks.changeRequests.mockResolvedValue([])
  mocks.catalogList.mockResolvedValue([{
    idProducto: 19, codigo: 'LIB-019', titulo: 'Libro P4', categoria: 'Literatura',
    precioReferencial: 50, disponible: true,
  }])
}

describe('AdvisorQuotesPage', () => {
  it('lists evaluated requests and prefills prices from the catalog', async () => {
    baseMocks()
    mocks.requestGet.mockResolvedValue(requestDetail)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1/ }))

    expect(await screen.findByText('Empresa Prueba')).toBeInTheDocument()
    expect(screen.getByLabelText('Precio unitario (S/)')).toHaveValue(50)
    expect(screen.getByText('S/ 100.00')).toBeInTheDocument()
    expect(screen.getByText('S/ 18.00')).toBeInTheDocument()
    expect(screen.getByText('S/ 118.00')).toBeInTheDocument()
  })

  it('creates and sends a quote with the entered conditions', async () => {
    baseMocks()
    mocks.requestGet.mockResolvedValue(requestDetail)
    mocks.create.mockResolvedValue(created)
    mocks.send.mockResolvedValue({ ...created, estado: 'ENVIADA' })
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1/ }))
    fireEvent.change(await screen.findByLabelText('Condiciones'), { target: { value: 'Pago al contado' } })
    fireEvent.change(screen.getByLabelText('Fecha de vigencia'), { target: { value: '2026-12-31' } })
    fireEvent.change(screen.getByLabelText('Plazo de entrega (días)'), { target: { value: '5' } })
    fireEvent.click(screen.getByRole('button', { name: 'Guardar y enviar' }))

    await waitFor(() => expect(mocks.create).toHaveBeenCalledWith(expect.objectContaining({
      idSolicitud: 100,
      condiciones: 'Pago al contado',
      fechaVigencia: '2026-12-31',
      plazoEntregaDias: 5,
      lineas: [{ idProducto: 19, cantidad: 2, precioUnitario: 50 }],
    })))
    await waitFor(() => expect(mocks.send).toHaveBeenCalledWith(200))
    expect(await screen.findByText(/fue enviada al cliente/)).toBeInTheDocument()
  })

  it('allows reevaluating a change request and rejecting it as not viable', async () => {
    baseMocks()
    mocks.changeRequests.mockResolvedValue([{
      idCotizacion: 200, codigo: 'COT-1', version: 1, razonSocial: 'Empresa Prueba',
      estado: 'CAMBIOS_SOLICITADOS', total: '118.00',
    }])
    mocks.get.mockResolvedValue({ ...created, estado: 'CAMBIOS_SOLICITADOS', comentarioRespuesta: 'Revisar plazo' })
    mocks.rejectChanges.mockResolvedValue({ ...created, estado: 'CAMBIOS_SOLICITADOS' })
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    expect(await screen.findByText(/Revisar plazo/)).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Motivo si los cambios no son viables'), {
      target: { value: 'No se puede cumplir' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Rechazar cambios' }))

    await waitFor(() => expect(mocks.rejectChanges).toHaveBeenCalledWith(200, 'No se puede cumplir'))
  })

  it('handles and hides technical error details', async () => {
    baseMocks()
    mocks.evaluatedRequests.mockRejectedValue(new Error('private sql details'))
    renderPage()

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar la información')
    expect(screen.queryByText('private sql details')).not.toBeInTheDocument()
  })
})
