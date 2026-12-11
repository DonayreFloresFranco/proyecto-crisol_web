import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ClientRequestTrackingPage from './ClientRequestTrackingPage.jsx'

const api = vi.hoisted(() => ({ mine: vi.fn(), tracking: vi.fn() }))
vi.mock('../../api/requests.js', () => ({ requestsApi: api }))
vi.mock('../../components/StateHistory.jsx', () => ({
  default: ({ tipoEntidad }) => <div data-testid={`history-${tipoEntidad}`}>Historial {tipoEntidad}</div>,
}))

const request = {
  idSolicitud: 100, codigo: 'SOL-100', fechaRegistro: '2026-12-01T10:00:00',
  plazoRequerido: '2026-12-20', observaciones: 'Entrega coordinada', estado: 'EVALUADA',
  nombreRegistrador: 'Cliente', productos: [{ idProducto: 2, codigo: 'LIB-2', titulo: 'Libro', cantidad: 4 }],
}
const quote = {
  idCotizacion: 200, codigo: 'COT-200', version: 2, fechaEmision: '2026-12-02T10:00:00',
  fechaVigencia: '2026-12-15', subtotal: 100, igv: 18, total: 118, estado: 'ACEPTADA',
  tipoRespuesta: 'ACEPTACION', comentarioRespuesta: 'De acuerdo', condiciones: 'Pago contado',
}

afterEach(() => { cleanup(); vi.clearAllMocks() })

function renderPage() {
  return render(<MemoryRouter><ClientRequestTrackingPage /></MemoryRouter>)
}

describe('ClientRequestTrackingPage', () => {
  it('lists own requests and opens the full tracking detail', async () => {
    api.mine.mockResolvedValue([request])
    api.tracking.mockResolvedValue({ solicitud: request, cotizaciones: [quote], pedidos: [], historial: [] })
    renderPage()
    fireEvent.click(await screen.findByRole('button', { name: /SOL-100/ }))

    expect(await screen.findByText('Entrega coordinada')).toBeInTheDocument()
    expect(screen.getByText('Libro')).toBeInTheDocument()
    expect(screen.getByText(/COT-200 · versión 2/)).toBeInTheDocument()
    expect(screen.getByText((_, element) => element.tagName === 'P'
      && element.textContent.includes('Tu respuesta: ACEPTACION'))).toBeInTheDocument()
    expect(screen.getByTestId('history-SOLICITUD')).toBeInTheDocument()
  })

  it('shows empty list and the no-match state for filters', async () => {
    api.mine.mockResolvedValue([request])
    renderPage()
    fireEvent.change(await screen.findByLabelText('Buscar por código'), { target: { value: 'ausente' } })
    expect(await screen.findByText('No hay solicitudes que coincidan con los filtros.')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: 'REGISTRADA' } })
    expect(await screen.findByText('No hay solicitudes que coincidan con los filtros.')).toBeInTheDocument()
  })

  it('shows empty quote and order sections for a request without either', async () => {
    api.mine.mockResolvedValue([request])
    api.tracking.mockResolvedValue({ solicitud: request, cotizaciones: [], pedidos: [], historial: [] })
    renderPage()
    fireEvent.click(await screen.findByRole('button', { name: /SOL-100/ }))
    expect(await screen.findByText('Esta solicitud todavía no tiene cotizaciones disponibles.')).toBeInTheDocument()
    expect(screen.getByText('No se ha generado un pedido para esta solicitud.')).toBeInTheDocument()
  })

  it('renders the related order and reports loading and errors', async () => {
    api.mine.mockResolvedValue([request])
    api.tracking.mockResolvedValue({ solicitud: request, cotizaciones: [quote], pedidos: [{
      idPedido: 300, codigo: 'PED-300', estado: 'EN_ATENCION', fechaGeneracion: '2026-12-03T10:00:00',
      cotizacion: { codigo: 'COT-200', version: 2 },
    }], historial: [] })
    const { unmount } = renderPage()
    fireEvent.click(await screen.findByRole('button', { name: /SOL-100/ }))
    expect(await screen.findByText('PED-300')).toBeInTheDocument()

    api.mine.mockRejectedValue(new Error('private'))
    unmount()
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudieron cargar tus solicitudes')
    expect(screen.queryByText('private')).not.toBeInTheDocument()
  })
})
