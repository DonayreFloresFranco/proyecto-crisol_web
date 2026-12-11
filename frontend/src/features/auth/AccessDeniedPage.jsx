import { Link } from 'react-router-dom'
import { useAuth } from './AuthProvider.jsx'

export default function AccessDeniedPage() {
  const { user } = useAuth()
  return (
    <main className="auth-message-page">
      <div className="auth-message-mark" aria-hidden="true">!</div>
      <p className="panel-kicker">PERMISOS DE ACCESO</p>
      <h1>No tienes acceso a esta sección.</h1>
      <p>Tu cuenta está activa con el rol {user?.rol}. Si necesitas otro permiso, contacta al administrador.</p>
      <Link className="btn retry-button" to="/">Volver al inicio</Link>
    </main>
  )
}
