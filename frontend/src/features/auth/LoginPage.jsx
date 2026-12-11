import { useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from './AuthProvider.jsx'
import BrandBar from '../../components/BrandBar.jsx'

export default function LoginPage() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [correo, setCorreo] = useState('')
  const [contrasena, setContrasena] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [remember, setRemember] = useState(false)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function submit(event) {
    event.preventDefault()
    if (loading) return
    setError('')
    setLoading(true)
    try {
      await login({ correo: correo.trim(), contrasena })
      const destination = location.state?.from?.pathname || '/'
      navigate(destination, { replace: true })
    } catch (requestError) {
      setError(requestError.message || 'No se pudo iniciar sesión. Inténtalo nuevamente.')
    } finally {
      setLoading(false)
    }
  }

  const supportNav = (
    <nav className="st-nav" aria-label="Navegación de soporte">
      <a className="st-nav__support" href="#ayuda">
        <span className="material-symbols-outlined st-icon-20" aria-hidden="true">support_agent</span>
        <span>Atención a empresas</span>
      </a>
      <a className="st-nav__store" href="https://www.crisol.com.pe/" target="_blank" rel="noreferrer">
        <span>Ir a Crisol.com.pe</span>
        <span className="material-symbols-outlined st-icon-20" aria-hidden="true">open_in_new</span>
      </a>
    </nav>
  )

  return (
    <main className="login-page st-login">
      <BrandBar variant="stitch" homeTo="/login" right={supportNav} />

      <div className="st-main">
        <div className="st-main__inner">
          <section className="st-card" aria-labelledby="login-title">
            <div className="st-card__head">
              <h1 id="login-title">Inicia sesión en tu cuenta corporativa</h1>
              <p className="st-card__intro">
                Solicita cotizaciones corporativas y consulta el avance de solicitudes y pedidos desde un solo lugar.
              </p>
            </div>

            <form className="st-form" onSubmit={submit}>
              <label className="st-field" htmlFor="login-email">
                <span className="st-label">Correo corporativo</span>
                <span className="st-input-wrap">
                  <span className="material-symbols-outlined st-input-icon" aria-hidden="true">mail</span>
                  <input
                    id="login-email"
                    className="st-input"
                    type="email"
                    name="correo"
                    required
                    autoComplete="email"
                    inputMode="email"
                    placeholder="compras@empresa.com.pe"
                    maxLength={120}
                    value={correo}
                    onChange={(event) => setCorreo(event.target.value)}
                    disabled={loading}
                  />
                </span>
              </label>

              <div className="st-field">
                <div className="st-field__head">
                  <label className="st-label" htmlFor="login-password">Contraseña</label>
                  <a className="st-field-link" href="#recuperar">¿Olvidaste tu contraseña?</a>
                </div>
                <div className="st-input-wrap">
                  <span className="material-symbols-outlined st-input-icon" aria-hidden="true">lock</span>
                  <input
                    id="login-password"
                    className="st-input st-input--password"
                    type={showPassword ? 'text' : 'password'}
                    name="contrasena"
                    required
                    autoComplete="current-password"
                    placeholder="Ingresa tu contraseña"
                    maxLength={256}
                    value={contrasena}
                    onChange={(event) => setContrasena(event.target.value)}
                    disabled={loading}
                  />
                  <button
                    className="st-icon-button"
                    type="button"
                    aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                    aria-pressed={showPassword}
                    onClick={() => setShowPassword((visible) => !visible)}
                    disabled={loading}
                  >
                    <span className="material-symbols-outlined st-icon-20" aria-hidden="true">
                      {showPassword ? 'visibility_off' : 'visibility'}
                    </span>
                  </button>
                </div>
              </div>

              <div className="st-remember">
                <label className="st-remember" htmlFor="login-remember">
                  <input
                    id="login-remember"
                    className="st-checkbox"
                    type="checkbox"
                    checked={remember}
                    onChange={(event) => setRemember(event.target.checked)}
                  />
                  <span>Mantener sesión iniciada</span>
                </label>
              </div>

              {error && (
                <div className="st-feedback st-feedback--error" role="alert">
                  <span className="material-symbols-outlined st-icon-20" aria-hidden="true">error</span>
                  <span>{error}</span>
                </div>
              )}
              {!error && loading && (
                <div className="st-feedback" role="status">
                  <span className="material-symbols-outlined st-icon-20" aria-hidden="true">check_circle</span>
                  <span>Validando credenciales corporativas...</span>
                </div>
              )}

              <button className="st-submit" type="submit" disabled={loading}>
                <span>{loading ? 'Validando…' : 'Ingresar al portal'}</span>
                {!loading && <span className="material-symbols-outlined st-icon-20" aria-hidden="true">arrow_forward</span>}
                {loading && <span className="spinner-border spinner-border-sm" aria-hidden="true" />}
              </button>
            </form>

            <div className="st-card__footer">
              <span>¿Tu empresa aún no tiene cuenta?</span>
              <a className="st-link-inline" href="#solicitar-acceso">
                <span>Solicitar acceso corporativo</span>
                <span className="material-symbols-outlined st-icon-20" aria-hidden="true">business_center</span>
              </a>
            </div>
          </section>

          <aside className="st-showcase">
            <div className="st-showcase__head">
              <h2>Bibliotecas, regalos literarios y cultura lectora para tu equipo</h2>
            </div>

            <figure className="st-showcase__art">
              <img
                src="/assets/crisol_plaza_lima_sur.webp"
                alt="Interior de una librería Crisol con estanterías de libros"
                width="900"
                height="506"
              />
              <figcaption>Librerías Crisol · Plaza Lima Sur</figcaption>
            </figure>

            <div className="st-benefits">
              <div className="st-benefit">
                <span className="st-benefit__value">Catálogo</span>
                <span className="st-benefit__label">Productos para solicitudes</span>
              </div>
              <div className="st-benefit">
                <span className="st-benefit__value">Cotizaciones</span>
                <span className="st-benefit__label">Solicita y revisa propuestas</span>
              </div>
              <div className="st-benefit">
                <span className="st-benefit__value">Seguimiento</span>
                <span className="st-benefit__label">Solicitudes y pedidos</span>
              </div>
            </div>
          </aside>
        </div>
      </div>

      <footer className="st-footer">
        <div className="st-footer__inner">
          <span>© 2026 Librerías Crisol S.A.C. · División Ventas Corporativas</span>
          <span className="st-footer__mail">corporativo@crisol.com.pe</span>
        </div>
      </footer>
    </main>
  )
}
