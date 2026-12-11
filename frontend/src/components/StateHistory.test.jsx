import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, render, screen } from '@testing-library/react'
import StateHistory from './StateHistory.jsx'

const historyMock = vi.hoisted(() => ({ get: vi.fn() }))
vi.mock('../api/history.js', () => ({ historyApi: historyMock }))

afterEach(() => {
  cleanup()
  vi.clearAllMocks()
})

describe('StateHistory', () => {
  it('renders old and new states, timestamp, and responsible user', async () => {
    historyMock.get.mockResolvedValue([{
      tipoEntidad: 'SOLICITUD', idEntidad: 42, estadoAnterior: 'REGISTRADA',
      estadoNuevo: 'EN_EVALUACION', fechaCambio: '2026-11-02T10:00:00', responsable: 'Ana Asesora',
    }])
    render(<StateHistory tipoEntidad="SOLICITUD" idEntidad={42} />)

    expect(await screen.findByText('REGISTRADA')).toBeInTheDocument()
    expect(screen.getByText('EN_EVALUACION')).toBeInTheDocument()
    expect(screen.getByText('Ana Asesora')).toBeInTheDocument()
    expect(screen.getByText(/2\/11\/2026/)).toBeInTheDocument()
  })

  it('shows the empty state', async () => {
    historyMock.get.mockResolvedValue([])
    render(<StateHistory tipoEntidad="PEDIDO" idEntidad={12} />)
    expect(await screen.findByText('No hay cambios de estado registrados.')).toBeInTheDocument()
  })

  it('shows loading and error states', async () => {
    let rejectRequest
    historyMock.get.mockReturnValue(new Promise((resolve, reject) => { rejectRequest = reject }))
    render(<StateHistory tipoEntidad="COTIZACION" idEntidad={20} />)
    expect(screen.getByRole('status')).toHaveTextContent('Cargando historial')
    rejectRequest(new Error('network'))
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar el historial')
  })
})
