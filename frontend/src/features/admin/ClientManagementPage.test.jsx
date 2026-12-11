import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import ClientManagementPage from './ClientManagementPage.jsx'
import { adminApi } from '../../api/admin.js'

vi.mock('../../api/admin.js', () => ({ adminApi: {
  listClients: vi.fn(), listUsers: vi.fn(), createClient: vi.fn(), updateClient: vi.fn(),
  deactivateClient: vi.fn(), createUser: vi.fn(), updateUser: vi.fn(), deactivateUser: vi.fn(),
} }))

const account = {
  idUsuario: 8,
  nombreCompleto: 'Ana Cliente',
  correo: 'ana@empresa.pe',
  rol: 'CLIENTE',
  idCliente: 3,
  razonSocialCliente: 'Empresa Uno',
  estado: 'ACTIVO',
}

beforeEach(() => {
  vi.mocked(adminApi.listClients).mockResolvedValue([
    { idCliente: 3, razonSocial: 'Empresa Uno', ruc: '20123456789', estado: 'ACTIVO' },
  ])
  vi.mocked(adminApi.listUsers).mockResolvedValue([account])
})

afterEach(cleanup)

describe('user management', () => {
  it('updates user details and role through the admin API', async () => {
    vi.mocked(adminApi.updateUser).mockResolvedValue({ ...account, nombreCompleto: 'Ana Asesora', rol: 'ASESOR' })
    render(<ClientManagementPage />)

    fireEvent.click(await screen.findByRole('tab', { name: /Usuarios/ }))
    fireEvent.click((await screen.findAllByRole('button', { name: 'Editar' }))[0])
    fireEvent.change(screen.getByLabelText('Nombre completo'), { target: { value: 'Ana Asesora' } })
    fireEvent.change(screen.getByLabelText('Rol'), { target: { value: 'ASESOR' } })
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    await waitFor(() => expect(adminApi.updateUser).toHaveBeenCalledWith(8, {
      nombreCompleto: 'Ana Asesora', correo: 'ana@empresa.pe', rol: 'ASESOR', idCliente: null,
    }))
    expect(await screen.findByRole('status')).toHaveTextContent('Se actualizaron los datos')
  })

  it('shows API errors and keeps the edit form available', async () => {
    vi.mocked(adminApi.updateUser).mockRejectedValue(new Error('El correo ya está registrado.'))
    render(<ClientManagementPage />)

    fireEvent.click(await screen.findByRole('tab', { name: /Usuarios/ }))
    fireEvent.click((await screen.findAllByRole('button', { name: 'Editar' }))[0])
    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('El correo ya está registrado.')
    expect(screen.getByRole('heading', { name: 'Editar usuario' })).toBeInTheDocument()
  })
})
