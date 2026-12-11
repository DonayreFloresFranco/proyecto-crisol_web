import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ClientQuotesPage from './ClientQuotesPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const summary = {
  idCotizacion: 200, codigo: 'COT-1', version: 1, idSolicitud: 100, codigoSolicitud: 'SOL-1',
  razonSocial: 'Empresa Prueba', fechaEmision: '2026-12-01T10:00:00', fechaVigencia: '2026-12-31',
  estado: 'ENVIADA', total: '118.00',
}
const detail = {
  ...summary, ruc: '20123456789', condiciones: 'Pago al contado', plazoEntregaDias: 5,
  subtotal: '100.00', igv: '18.00', total: '118.00', tipoRespuesta: null, comentarioRespuesta: null,
  lineas: [{
    idProducto: 19, codigo: 'LIB-019', titulo: 'Libro P4', cantidad: 2,
    precioUnitario: '50.00', subtotal: '100.00', disponibleActual: true,
  }],
}

const mocks = vi.hoisted(() => ({ mine: vi.fn(), mineDetail: vi.fn(), respond: vi.fn() }))
vi.mock('../../api/quotes.js', () => ({ quotesApi: mocks }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true, status: 200,
    json: () => Promise.resolve({
      idUsuario: 5, nombreCompleto: 'Carlos Cliente', correo: 'cliente@empresa.pe', rol: 'CLIENTE',
      idCliente: 7, razonSocialCliente: 'Empresa Prueba', permisos: ['CU01', 'CU04', 'CU05', 'CU08'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><ClientQuotesPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('ClientQuotesPage', () => {
  it('lists company quotes and displays full totals', async () => {
    mocks.mine.mockResolvedValue([summary])
    mocks.mineDetail.mockResolvedValue(detail)
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))

    expect(await screen.findByText('Pago al contado')).toBeInTheDocument()
    expect(screen.getAllByText('S/ 100.00')).toHaveLength(2)
    expect(screen.getByText('S/ 18.00')).toBeInTheDocument()
    expect(screen.getByText('S/ 118.00')).toBeInTheDocument()
  })

  it('asks for confirmation before accepting and records the response', async () => {
    vi.stubGlobal('confirm', vi.fn(() => true))
    mocks.mine.mockResolvedValue([summary])
    mocks.mineDetail.mockResolvedValue(detail)
    mocks.respond.mockResolvedValue({ ...detail, estado: 'ACEPTADA', tipoRespuesta: 'ACEPTACION' })
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar cotización' }))

    expect(window.confirm).toHaveBeenCalledOnce()
    await waitFor(() => expect(mocks.respond).toHaveBeenCalledWith(200, { accion: 'ACEPTAR', comentario: null }))
    expect(await screen.findByText('La cotización fue aceptada.')).toBeInTheDocument()
  })

  it('requires a comment to request changes and sends it when provided', async () => {
    mocks.mine.mockResolvedValue([summary])
    mocks.mineDetail.mockResolvedValue(detail)
    mocks.respond.mockResolvedValue({ ...detail, estado: 'CAMBIOS_SOLICITADOS', tipoRespuesta: 'SOLICITUD_CAMBIOS' })
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    const submitChanges = await screen.findByRole('button', { name: 'Solicitar cambios' })
    expect(submitChanges).toBeDisabled()

    fireEvent.change(screen.getByLabelText('Comentario para solicitar cambios'), {
      target: { value: 'Revisar plazo de entrega' },
    })
    expect(submitChanges).toBeEnabled()
    fireEvent.click(submitChanges)
    await waitFor(() => expect(mocks.respond)
      .toHaveBeenCalledWith(200, { accion: 'SOLICITAR_CAMBIOS', comentario: 'Revisar plazo de entrega' }))
  })

  it('shows a generic error and does not expose backend details', async () => {
    mocks.mine.mockResolvedValue([summary])
    mocks.mineDetail.mockResolvedValue(detail)
    mocks.respond.mockRejectedValue(new Error('internal SQL details'))
    vi.stubGlobal('confirm', vi.fn(() => true))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /COT-1 · v1/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar cotización' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo registrar tu respuesta')
    expect(screen.queryByText('internal SQL details')).not.toBeInTheDocument()
  })
})
