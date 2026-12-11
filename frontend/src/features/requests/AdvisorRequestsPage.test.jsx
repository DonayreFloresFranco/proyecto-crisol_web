import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import AdvisorRequestsPage from './AdvisorRequestsPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const queueItem = {
  idSolicitud: 100,
  codigo: 'SOL-1234567890123456',
  razonSocial: 'Empresa Prueba',
  fechaRegistro: '2026-12-01T10:00:00',
  plazoRequerido: '2026-12-31',
  estado: 'REGISTRADA',
}

const detail = (estado, observaciones = null) => ({
  idSolicitud: 100,
  codigo: 'SOL-1234567890123456',
  fechaRegistro: '2026-12-01T10:00:00',
  plazoRequerido: '2026-12-31',
  observaciones,
  estado,
  idCliente: 12,
  razonSocial: 'Empresa Prueba',
  ruc: '20123456789',
  nombreRegistrador: 'Carlos Cliente',
  productos: [{
    idProducto: 19, codigo: 'LIB-019', titulo: 'Libro de prueba',
    categoria: 'Literatura', cantidad: 3, observacion: null, disponible: true,
  }],
})

const requestsMock = vi.hoisted(() => ({
  create: vi.fn(),
  listPending: vi.fn(),
  get: vi.fn(),
  startEvaluation: vi.fn(),
  evaluate: vi.fn(),
  addObservation: vi.fn(),
}))
vi.mock('../../api/requests.js', () => ({ requestsApi: requestsMock }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    json: () => Promise.resolve({
      idUsuario: 6, nombreCompleto: 'Ana Asesora', correo: 'asesora@crisol.pe',
      rol: 'ASESOR', permisos: ['CU01', 'CU03', 'CU06', 'CU07'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><AdvisorRequestsPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('AdvisorRequestsPage', () => {
  it('lists pending requests and shows their detail', async () => {
    requestsMock.listPending.mockResolvedValue([queueItem])
    requestsMock.get.mockResolvedValue(detail('REGISTRADA'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1234567890123456/ }))

    expect(await screen.findByText('20123456789')).toBeInTheDocument()
    expect(screen.getByText('Libro de prueba')).toBeInTheDocument()
    expect(screen.getByText(/Cantidad: 3/)).toBeInTheDocument()
    expect(screen.getByText('Registrada')).toBeInTheDocument()
  })

  it('starts evaluation and marks the request as viable', async () => {
    requestsMock.listPending.mockResolvedValue([queueItem])
    requestsMock.get.mockResolvedValue(detail('REGISTRADA'))
    requestsMock.startEvaluation.mockResolvedValue(detail('EN_EVALUACION'))
    requestsMock.evaluate.mockResolvedValue(detail('EVALUADA'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1234567890123456/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Iniciar evaluación' }))

    await waitFor(() => expect(requestsMock.startEvaluation).toHaveBeenCalledWith(100))
    fireEvent.click(await screen.findByRole('button', { name: 'Marcar viable' }))
    await waitFor(() => expect(requestsMock.evaluate).toHaveBeenCalledWith(100, { viable: true, motivo: null }))
    expect(await screen.findByText('La solicitud quedó EVALUADA.')).toBeInTheDocument()
  })

  it('requires a motive to mark the request as not viable', async () => {
    requestsMock.listPending.mockResolvedValue([queueItem])
    requestsMock.get.mockResolvedValue(detail('EN_EVALUACION'))
    requestsMock.evaluate.mockResolvedValue(detail('INVIABLE', 'Motivo de inviabilidad: Sin stock'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1234567890123456/ }))
    const notViableButton = await screen.findByRole('button', { name: 'Marcar no viable' })
    expect(notViableButton).toBeDisabled()

    fireEvent.change(screen.getByLabelText('Motivo de no viabilidad'), { target: { value: 'Sin stock' } })
    fireEvent.click(notViableButton)
    await waitFor(() => expect(requestsMock.evaluate)
      .toHaveBeenCalledWith(100, { viable: false, motivo: 'Sin stock' }))
  })

  it('records an observation without changing the state', async () => {
    requestsMock.listPending.mockResolvedValue([queueItem])
    requestsMock.get.mockResolvedValue(detail('EN_EVALUACION'))
    requestsMock.addObservation.mockResolvedValue(detail('EN_EVALUACION', 'Observación del asesor: Confirmar plazo'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1234567890123456/ }))
    fireEvent.change(await screen.findByLabelText('Observación si falta información'), {
      target: { value: 'Confirmar plazo' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar observación' }))

    await waitFor(() => expect(requestsMock.addObservation).toHaveBeenCalledWith(100, 'Confirmar plazo'))
    expect(requestsMock.evaluate).not.toHaveBeenCalled()
  })

  it('shows a generic error when evaluation fails', async () => {
    requestsMock.listPending.mockResolvedValue([queueItem])
    requestsMock.get.mockResolvedValue(detail('REGISTRADA'))
    requestsMock.startEvaluation.mockRejectedValue(new Error('internal transition detail'))
    renderPage()

    fireEvent.click(await screen.findByRole('button', { name: /SOL-1234567890123456/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Iniciar evaluación' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo iniciar la evaluación')
    expect(screen.queryByText('internal transition detail')).not.toBeInTheDocument()
  })
})
