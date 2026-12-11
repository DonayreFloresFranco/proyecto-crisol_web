import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import CatalogPage from './CatalogPage.jsx'
import { AuthProvider } from '../auth/AuthProvider.jsx'

const product = {
  idProducto: 8,
  codigo: 'LIB-008',
  titulo: 'Una historia de prueba',
  descripcion: 'Descripción breve',
  categoria: 'Literatura',
  precioReferencial: 29.9,
  disponible: true,
}

const catalogMocks = vi.hoisted(() => ({
  list: vi.fn(),
  create: vi.fn(),
  update: vi.fn(),
  setAvailability: vi.fn(),
}))

vi.mock('../../api/catalog.js', () => ({ catalogApi: catalogMocks }))

function renderCatalog() {
  vi.stubGlobal('fetch', vi.fn().mockResolvedValue({
    ok: true,
    status: 200,
    json: () => Promise.resolve({
      idUsuario: 3, nombreCompleto: 'Alicia Asesora', correo: 'asesora@crisol.pe', rol: 'ASESOR', permisos: ['CU01', 'CU03'],
    }),
  }))
  return render(<MemoryRouter><AuthProvider><CatalogPage /></AuthProvider></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  vi.clearAllMocks()
})

describe('CatalogPage', () => {
  it('lists product fields and availability', async () => {
    catalogMocks.list.mockResolvedValue([product])
    renderCatalog()

    expect(await screen.findByText('Una historia de prueba')).toBeInTheDocument()
    expect(screen.getByText('LIB-008')).toBeInTheDocument()
    expect(screen.getByText('Literatura')).toBeInTheDocument()
    expect(screen.getAllByText('Disponible')).toHaveLength(2)
  })

  it('searches only by the CU03 code/title query', async () => {
    catalogMocks.list.mockResolvedValue([])
    renderCatalog()

    fireEvent.change(await screen.findByLabelText('Buscar por código o título'), { target: { value: 'LIB-008' } })
    fireEvent.click(screen.getByRole('button', { name: 'Buscar' }))

    await waitFor(() => expect(catalogMocks.list).toHaveBeenLastCalledWith('LIB-008'))
  })

  it('creates a product with a positive reference price and explicit boolean availability', async () => {
    catalogMocks.list.mockResolvedValue([])
    catalogMocks.create.mockResolvedValue(product)
    renderCatalog()

    fireEvent.change(await screen.findByLabelText('Código'), { target: { value: 'LIB-009' } })
    fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'Nuevo libro' } })
    fireEvent.change(screen.getByLabelText('Categoría'), { target: { value: 'Ensayo' } })
    fireEvent.change(screen.getByLabelText('Precio referencial (S/)'), { target: { value: '15.50' } })
    fireEvent.change(screen.getByLabelText('Disponibilidad'), { target: { value: 'true' } })
    fireEvent.click(screen.getByRole('button', { name: 'Registrar producto' }))

    await waitFor(() => expect(catalogMocks.create).toHaveBeenCalledWith(expect.objectContaining({
      codigo: 'LIB-009', titulo: 'Nuevo libro', categoria: 'Ensayo', precioReferencial: 15.5, disponible: true,
    })))
    expect(await screen.findByText(/El producto quedó registrado en el catálogo/)).toBeInTheDocument()
  })

  it('edits an existing product', async () => {
    catalogMocks.list.mockResolvedValue([product])
    catalogMocks.update.mockResolvedValue({ ...product, titulo: 'Título editado' })
    renderCatalog()

    fireEvent.click(await screen.findByRole('button', { name: 'Editar' }))
    fireEvent.change(screen.getByLabelText('Título'), { target: { value: 'Título editado' } })
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(catalogMocks.update).toHaveBeenCalledWith(8, expect.objectContaining({
      titulo: 'Título editado', disponible: true,
    })))
  })

  it('changes availability with the dedicated operation and confirms turning it off', async () => {
    catalogMocks.list.mockResolvedValue([product])
    catalogMocks.setAvailability.mockResolvedValue({ ...product, disponible: false })
    vi.stubGlobal('confirm', vi.fn(() => true))
    renderCatalog()

    fireEvent.click(await screen.findByRole('button', { name: 'Marcar no disponible' }))

    await waitFor(() => expect(catalogMocks.setAvailability).toHaveBeenCalledWith(8, false))
    expect(window.confirm).toHaveBeenCalledOnce()
  })

  it('shows loading and a safe error if the catalog cannot be loaded', async () => {
    let finish
    catalogMocks.list.mockReturnValueOnce(new Promise((resolve) => { finish = resolve }))
    renderCatalog()
    expect(screen.getByRole('status')).toHaveTextContent('Cargando productos')

    finish(Promise.reject(new Error('private database details')))
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo cargar el catálogo')
    expect(screen.queryByText('private database details')).not.toBeInTheDocument()
  })
})
