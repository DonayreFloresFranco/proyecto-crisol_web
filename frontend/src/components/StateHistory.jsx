import { useEffect, useState } from 'react'
import { historyApi } from '../api/history.js'
import { ApiError } from '../api/auth.js'

const labels = {
  SOLICITUD: 'Solicitud',
  COTIZACION: 'Cotización',
  PEDIDO: 'Pedido',
}

export default function StateHistory({ tipoEntidad, idEntidad }) {
  const [events, setEvents] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    historyApi.get(tipoEntidad, idEntidad)
      .then((result) => { if (active) setEvents(result) })
      .catch((requestError) => {
        if (active) setError(requestError instanceof ApiError
          ? requestError.message
          : 'No se pudo cargar el historial de estados.')
      })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [tipoEntidad, idEntidad])

  return (
    <section className="state-history" aria-label={`Historial de ${labels[tipoEntidad] || 'estados'}`}>
      <p className="panel-kicker">HISTORIAL</p>
      <h3>Cambios de estado</h3>
      {loading && <p role="status" className="quote-loading">Cargando historial…</p>}
      {error && <p role="alert" className="state-history__error">{error}</p>}
      {!loading && !error && events.length === 0 && (
        <p className="quote-empty">No hay cambios de estado registrados.</p>
      )}
      {!loading && !error && events.length > 0 && (
        <ol className="state-history__list">
          {events.map((event, index) => (
            <li className="state-history__event" key={`${event.fechaCambio}-${index}`}>
              <div className="state-history__change">
                {event.estadoAnterior
                  ? <><span className="state-history__old">{event.estadoAnterior}</span><span aria-hidden="true"> → </span></>
                  : <span className="state-history__old">Inicio</span>}
                <strong className="state-history__new">{event.estadoNuevo}</strong>
              </div>
              <time dateTime={event.fechaCambio}>
                {new Date(event.fechaCambio).toLocaleString('es-PE')}
              </time>
              {event.responsable && <span className="state-history__responsible">{event.responsable}</span>}
            </li>
          ))}
        </ol>
      )}
    </section>
  )
}
