import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from './AuthProvider.jsx'

function SessionLoading() {
  return (
    <main className="auth-loading" role="status" aria-live="polite">
      <span className="spinner-border spinner-border-sm" aria-hidden="true" />
      <span>Comprobando tu sesión…</span>
    </main>
  )
}

export function RequireAuth({ children }) {
  const { user, status, refresh } = useAuth()
  const location = useLocation()

  if (status === 'loading') return <SessionLoading />
  if (status === 'error') {
    return (
      <main className="auth-loading auth-loading-error" role="alert">
        <p>No pudimos comprobar tu sesión.</p>
        <button className="btn btn-outline-success" onClick={refresh}>Reintentar</button>
      </main>
    )
  }
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />
  return children
}

export function RequireRole({ roles, children }) {
  const { user } = useAuth()
  if (!user || !roles.includes(user.rol)) return <Navigate to="/access-denied" replace />
  return children
}

export function PublicOnly({ children }) {
  const { user, status } = useAuth()
  if (status === 'loading') return <SessionLoading />
  if (user) return <Navigate to="/" replace />
  return children
}
