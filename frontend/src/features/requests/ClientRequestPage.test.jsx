import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import ClientRequestPage from './ClientRequestPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const products = [{
  idProducto: 19,
  codigo: 'LIB-019',
  titulo: 'Libro de prueba',
  categoria: 'Literatura',
  precioReferencial: 20,
  disponible: true,
}]

const catalogMock = vi.hoisted(() => ({ list: vi.fn() }))
const requestsMock = vi.hoisted(() => ({
  create: vi.fn(),
  listPending: vi.fn(),
  get: vi.fn(),
  startEvaluation: vi.fn(),
  evaluate: vi.fn(),
  addObservation: vi.fn(),
}))

vi.mock('../../api/catalog.js', () => ({ catalogApi: catalogMock }))
vi.mock('../../api/requests.js', () => ({ requestsApi: requestsMock }))

function renderPage() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    json: () => Promise.resolve({
      idUsuario: 5,
      nombreCompleto: 'Carlos Cliente',
      correo: 'cliente@empresa.pe',
      rol: 'CLIENTE',
      idCliente: 12,
      razonSocialCliente: 'Empresa Prueba',
      permisos: ['CU01', 'CU04', 'CU05', 'CU08'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><ClientRequestPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('ClientRequestPage', () => {
  it('loads available products and shows company data from the session', async () => {
    catalogMock.list.mockResolvedValue(products)
    renderPage()

    expect(await screen.findByText('Empresa Prueba')).toBeInTheDocument()
    expect(screen.getByRole('option', { name: /LIB-019 · Libro de prueba/ })).toBeInTheDocument()
    expect(screen.getByText('Desde tu sesión')).toBeInTheDocument()
  })

  it('registers one or more products with quantities and shows the generated code', async () => {
    catalogMock.list.mockResolvedValue(products)
    requestsMock.create.mockResolvedValue({ codigo: 'SOL-CREADA-0001' })
    renderPage()

    fireEvent.change(await screen.findByLabelText('Producto'), { target: { value: '19' } })
    fireEvent.change(screen.getByLabelText('Cantidad'), { target: { value: '3' } })
    fireEvent.change(screen.getByLabelText('Plazo requerido'), { target: { value: '2026-12-31' } })
    fireEvent.change(screen.getByLabelText(/Observaciones/), { target: { value: 'Entrega en Lima' } })
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar solicitud' }))

    await waitFor(() => expect(requestsMock.create).toHaveBeenCalledWith({
      productos: [{ idProducto: 19, cantidad: 3 }],
      plazoRequerido: '2026-12-31',
      observaciones: 'Entrega en Lima',
    }))
    expect(await screen.findByText('SOL-CREADA-0001')).toBeInTheDocument()
  })

  it('adds and removes product lines before submitting', async () => {
    catalogMock.list.mockResolvedValue(products)
    renderPage()

    await screen.findByLabelText('Producto')
    fireEvent.click(screen.getByRole('button', { name: /Agregar producto/ }))
    expect(screen.getAllByLabelText('Producto')).toHaveLength(2)

    fireEvent.click(screen.getAllByRole('button', { name: /Quitar producto/ })[1])
    await waitFor(() => expect(screen.getAllByLabelText('Producto')).toHaveLength(1))
  })

  it('shows a loading indicator and a generic error from the catalog', async () => {
    let finish
    catalogMock.list.mockReturnValueOnce(new Promise((resolve) => { finish = resolve }))
    renderPage()

    expect(screen.getByRole('status')).toHaveTextContent('Cargando productos disponibles')
    finish(Promise.reject(new Error('private database detail')))

    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar el catálogo disponible')
    expect(screen.queryByText('private database detail')).not.toBeInTheDocument()
  })
})
