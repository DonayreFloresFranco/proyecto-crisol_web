import { useCallback, useEffect, useState } from 'react'
import { fetchHealth, HealthRequestError } from '../../api/health.js'
import Brand from '../../components/Brand.jsx'
import Icon from '../../components/Icon.jsx'

const serviceLabels = {
  api: 'API de Crisol Empresas',
  database: 'Base de datos PostgreSQL',
}

function ServiceStatus({ name, value, loading }) {
  const isUp = value === 'UP'
  const isDown = value === 'DOWN'
  const statusText = loading ? 'Verificando' : isUp ? 'Operativo' : isDown ? 'No disponible' : 'Sin verificar'

  return (
    <div className="service-row">
      <div className="service-name">
        <span className={`service-dot ${isUp ? 'is-up' : isDown ? 'is-down' : 'is-idle'}`} aria-hidden="true" />
        <span>{serviceLabels[name]}</span>
      </div>
      <span className={`service-value ${isUp ? 'text-success-emphasis' : isDown ? 'text-danger' : 'text-secondary'}`}>
        {statusText}
      </span>
    </div>
  )
}

export default function HealthPage() {
  const [health, setHealth] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)

  const checkHealth = useCallback(async () => {
    setLoading(true)
    setError(false)
    try {
      setHealth(await fetchHealth())
    } catch (requestError) {
      setError(true)
      setHealth(requestError instanceof HealthRequestError ? requestError.health : null)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    checkHealth()
  }, [checkHealth])

  const isHealthy = !loading && !error && health?.status === 'UP'
  const hasDegradedService = !loading && health?.api === 'UP' && health?.database === 'DOWN'

  return (
    <main className="health-shell">
      <header className="topbar">
        <a href="/" aria-label="Crisol Empresas, inicio">
          <Brand />
        </a>
        <span className="environment-label"><span className="environment-dot" /> Plataforma empresarial</span>
      </header>

      <section className="health-content" aria-labelledby="page-title">
        <div className="eyebrow"><span /> FUNDACIÓN DE PLATAFORMA</div>
        <h1 id="page-title">Todo conectado,<br className="title-break" /> desde el inicio.</h1>
        <p className="intro-copy">
          Estamos comprobando que los servicios esenciales de Crisol Empresas estén disponibles.
        </p>

        <section className="status-panel" aria-label="Estado de los servicios" aria-live="polite">
          <div className="panel-heading">
            <div>
              <p className="panel-kicker">ESTADO DEL SISTEMA</p>
              <h2>{loading ? 'Comprobando servicios' : isHealthy ? 'La plataforma está lista' : 'Hay una conexión pendiente'}</h2>
            </div>
            <span className={`overall-indicator ${loading ? 'checking' : isHealthy ? 'healthy' : 'attention'}`} aria-hidden="true">
              {loading ? <span className="spinner-border spinner-border-sm" /> : isHealthy ? <Icon name="check" size={20} /> : '!'}
            </span>
          </div>

          <div className="service-list">
            <ServiceStatus name="api" value={health?.api} loading={loading} />
            <ServiceStatus name="database" value={health?.database} loading={loading} />
          </div>

          {!loading && (error || hasDegradedService) && (
            <p className="status-message" role="alert">
              {hasDegradedService
                ? 'La aplicación responde, pero la base de datos no está disponible. Revisa su configuración e inténtalo de nuevo.'
                : 'No pudimos comprobar los servicios. Verifica que la aplicación esté iniciada e inténtalo de nuevo.'}
            </p>
          )}

          <div className="panel-footer">
            <span className="privacy-note"><Icon name="lock" size={14} /> No se muestran datos sensibles</span>
            <button className="btn retry-button" type="button" onClick={checkHealth} disabled={loading}>
              {loading ? 'Comprobando…' : 'Volver a comprobar'}
              {!loading && <Icon name="external" size={15} />}
            </button>
          </div>
        </section>

        <p className="supporting-note">Un entorno claro y confiable para construir relaciones que crecen.</p>
      </section>

      <footer className="page-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Una nueva forma de hacer negocios juntos.</span>
      </footer>
    </main>
  )
}
