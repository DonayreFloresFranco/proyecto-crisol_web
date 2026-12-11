import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import App from '../../App.jsx'
import { AuthProvider } from './AuthProvider.jsx'

const admin = {
  idUsuario: 7,
  nombreCompleto: 'Ana Administradora',
  correo: 'ana@crisol.pe',
  rol: 'ADMINISTRADOR',
  idCliente: null,
  razonSocialCliente: null,
  permisos: ['CU01', 'CU02'],
}

function jsonResponse(body, status = 200) {
  return { ok: status >= 200 && status < 300, status, json: vi.fn().mockResolvedValue(body) }
}

function renderLogin() {
  return render(
    <MemoryRouter initialEntries={['/login']}>
      <AuthProvider><App /></AuthProvider>
    </MemoryRouter>,
  )
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('login flow', () => {
  it('renders the email, password and password visibility controls', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ detail: 'unauthenticated' }, 401)))
    renderLogin()

    expect(await screen.findByRole('heading', { name: /Inicia sesión/ })).toBeInTheDocument()
    expect(screen.getByLabelText(/Correo corporativo/)).toHaveAttribute('type', 'email')
    expect(screen.getByLabelText('Contraseña')).toHaveAttribute('type', 'password')
    fireEvent.click(screen.getByRole('button', { name: 'Mostrar contraseña' }))
    expect(screen.getByLabelText('Contraseña')).toHaveAttribute('type', 'text')
  })

  it('checks email format in the browser and does not submit empty fields', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(jsonResponse({ detail: 'unauthenticated' }, 401)))
    renderLogin()
    const email = await screen.findByLabelText(/Correo corporativo/)
    const password = screen.getByLabelText('Contraseña')

    fireEvent.change(email, { target: { value: 'not-an-email' } })
    fireEvent.change(password, { target: { value: 'password' } })

    expect(email).toBeInvalid()
    expect(screen.getByRole('button', { name: /Ingresar al portal/ })).toBeEnabled()
  })

  it('submits credentials, includes CSRF and shows the authenticated identity', async () => {
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(jsonResponse({ detail: 'unauthenticated' }, 401))
      .mockResolvedValueOnce(jsonResponse({ headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'masked' }))
      .mockResolvedValueOnce(jsonResponse(admin))
    vi.stubGlobal('fetch', fetchMock)
    renderLogin()

    fireEvent.change(await screen.findByLabelText(/Correo corporativo/), { target: { value: 'ANA@CRISOL.PE' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'valid-password' } })
    fireEvent.click(screen.getByRole('button', { name: /Ingresar al portal/ }))

    expect(await screen.findByRole('heading', { name: 'Hola, Ana.' })).toBeInTheDocument()
    expect(fetchMock.mock.calls[2][1]).toMatchObject({
      credentials: 'include',
      headers: expect.objectContaining({ 'X-CSRF-TOKEN': 'masked' }),
    })
    expect(fetchMock.mock.calls[2][1].body).toContain('ANA@CRISOL.PE')
  })

  it('shows a generic authentication error and prevents repeated submission while loading', async () => {
    let finishLogin
    const delayedLogin = new Promise((resolve) => { finishLogin = resolve })
    const fetchMock = vi.fn()
      .mockResolvedValueOnce(jsonResponse({ detail: 'unauthenticated' }, 401))
      .mockResolvedValueOnce(jsonResponse({ headerName: 'X-CSRF-TOKEN', parameterName: '_csrf', token: 'csrf' }))
      .mockReturnValueOnce(delayedLogin)
    vi.stubGlobal('fetch', fetchMock)
    renderLogin()

    fireEvent.change(await screen.findByLabelText(/Correo corporativo/), { target: { value: 'ana@crisol.pe' } })
    fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: 'incorrect' } })
    fireEvent.click(screen.getByRole('button', { name: /Ingresar al portal/ }))

    const submit = await screen.findByRole('button', { name: /validando/i })
    expect(submit).toBeDisabled()
    expect(fetchMock).toHaveBeenCalledTimes(3)

    finishLogin(jsonResponse({ detail: 'credentials rejected' }, 401))
    expect(await screen.findByRole('alert')).toHaveTextContent('No se pudo iniciar sesión')
    expect(screen.queryByText('credentials rejected')).not.toBeInTheDocument()
    await waitFor(() => expect(screen.getByRole('button', { name: /Ingresar al portal/ })).toBeEnabled())
  })
})
