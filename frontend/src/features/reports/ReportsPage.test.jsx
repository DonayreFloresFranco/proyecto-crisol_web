import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import ReportsPage from './ReportsPage.jsx'

const api = vi.hoisted(() => ({ requests: vi.fn(), quotes: vi.fn(), orders: vi.fn() }))
vi.mock('../../api/reports.js', () => ({ reportsApi: api }))

afterEach(() => { cleanup(); vi.clearAllMocks() })

const requestReport = {
  total: 2, porEstado: [{ estado: 'REGISTRADA', cantidad: 2 }],
  porPeriodo: [{ fecha: '2026-12-03', cantidad: 2, montoTotal: 0 }],
}
const quoteReport = {
  total: 1, subtotalOfertado: 100, igvOfertado: 18, totalOfertado: 118,
  porEstado: [{ estado: 'ACEPTADA', cantidad: 1 }],
  porPeriodo: [{ fecha: '2026-12-03', cantidad: 1, montoTotal: 118 }],
}

describe('ReportsPage', () => {
  it('renders grouped request results and applies date and status filters', async () => {
    api.requests.mockResolvedValue(requestReport)
    api.quotes.mockResolvedValue(quoteReport)
    api.orders.mockResolvedValue({ total: 0, montoTotal: 0, porEstado: [], porPeriodo: [] })
    render(<ReportsPage />)
    expect(await screen.findByText('REGISTRADA')).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Desde'), { target: { value: '2026-12-01' } })
    fireEvent.change(screen.getByLabelText('Hasta'), { target: { value: '2026-12-31' } })
    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: 'REGISTRADA' } })
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar filtros' }))
    await vi.waitFor(() => expect(api.requests).toHaveBeenLastCalledWith({
      desde: '2026-12-01', hasta: '2026-12-31', estado: 'REGISTRADA',
    }))
  })

  it('shows loading, quote money totals, and empty results', async () => {
    let resolveRequests
    api.requests.mockReturnValue(new Promise((resolve) => { resolveRequests = resolve }))
    api.quotes.mockResolvedValue(quoteReport)
    api.orders.mockResolvedValue({ total: 0, montoTotal: 0, porEstado: [], porPeriodo: [] })
    const { rerender } = render(<ReportsPage />)
    expect(screen.getByRole('status')).toHaveTextContent('Cargando reporte')
    resolveRequests({ total: 0, porEstado: [], porPeriodo: [] })
    await screen.findByText(/No hay resultados para el período/)

    rerender(<ReportsPage key="quotes" />)
    fireEvent.change(screen.getByLabelText('Tipo de reporte'), { target: { value: 'quotes' } })
    expect(await screen.findByText('Total ofertado')).toBeInTheDocument()
    expect(screen.getAllByText('S/ 118.00').length).toBeGreaterThan(0)
  })

  it('shows request errors without leaking technical details', async () => {
    api.requests.mockRejectedValue(new Error('database password'))
    api.quotes.mockResolvedValue(quoteReport)
    api.orders.mockResolvedValue({ total: 0, montoTotal: 0, porEstado: [], porPeriodo: [] })
    render(<ReportsPage />)
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar el reporte')
    expect(screen.queryByText('database password')).not.toBeInTheDocument()
  })
})
