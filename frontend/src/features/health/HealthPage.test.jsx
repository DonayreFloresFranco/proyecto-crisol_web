import { afterEach, describe, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { BrowserRouter } from 'react-router-dom'
import HealthPage from './HealthPage.jsx'

function renderPage() {
  return render(<BrowserRouter><HealthPage /></BrowserRouter>)
}

function jsonResponse(body, status = 200) {
  return Promise.resolve({ ok: status >= 200 && status < 300, status, json: () => Promise.resolve(body) })
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('HealthPage', () => {
  it('shows a loading state while the health check is in progress', () => {
    vi.stubGlobal('fetch', vi.fn(() => new Promise(() => {})))
    renderPage()

    expect(screen.getByText('Comprobando servicios')).toBeInTheDocument()
    expect(screen.getAllByText('Verificando')).toHaveLength(2)
  })

  it('shows the healthy API and PostgreSQL statuses', async () => {
    vi.stubGlobal('fetch', vi.fn(() => jsonResponse({ status: 'UP', api: 'UP', database: 'UP' })))
    renderPage()

    expect(await screen.findByText('La plataforma está lista')).toBeInTheDocument()
    expect(screen.getAllByText('Operativo')).toHaveLength(2)
  })

  it('shows a generic error when the API cannot be reached', async () => {
    vi.stubGlobal('fetch', vi.fn(() => Promise.reject(new Error('private network detail'))))
    renderPage()

    expect(await screen.findByRole('alert')).toHaveTextContent('No pudimos comprobar los servicios')
    expect(screen.queryByText('private network detail')).not.toBeInTheDocument()
    expect(screen.getAllByText('Sin verificar')).toHaveLength(2)
  })

  it('shows API and database separately when PostgreSQL is unavailable', async () => {
    vi.stubGlobal('fetch', vi.fn(() => jsonResponse({ status: 'DOWN', api: 'UP', database: 'DOWN' }, 503)))
    renderPage()

    expect(await screen.findByText('Operativo')).toBeInTheDocument()
    expect(screen.getByText('No disponible')).toBeInTheDocument()
    expect(screen.getByRole('alert')).toHaveTextContent('la base de datos no está disponible')
  })

  it('retries the health check when requested', async () => {
    const fetchMock = vi.fn()
      .mockImplementationOnce(() => Promise.reject(new Error('offline')))
      .mockImplementationOnce(() => jsonResponse({ status: 'UP', api: 'UP', database: 'UP' }))
    vi.stubGlobal('fetch', fetchMock)
    renderPage()

    expect(await screen.findByRole('alert')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /volver a comprobar/i }))

    expect(await screen.findByText('La plataforma está lista')).toBeInTheDocument()
    await waitFor(() => expect(fetchMock).toHaveBeenCalledTimes(2))
  })
})
