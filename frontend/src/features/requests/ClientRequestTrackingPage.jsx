import { useCallback, useEffect, useMemo, useState } from 'react'
import { requestsApi } from '../../api/requests.js'
import { ApiError } from '../../api/auth.js'
import StateHistory from '../../components/StateHistory.jsx'

const money = (value) => Number(value || 0).toFixed(2)
const safeError = (error, fallback) => error instanceof ApiError ? error.message : fallback

export default function ClientRequestTrackingPage() {
  const [requests, setRequests] = useState([])
  const [selectedId, setSelectedId] = useState(null)
  const [tracking, setTracking] = useState(null)
  const [query, setQuery] = useState('')
  const [status, setStatus] = useState('')
  const [loading, setLoading] = useState(true)
  const [opening, setOpening] = useState(false)
  const [error, setError] = useState('')

  const reload = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const result = await requestsApi.mine()
      setRequests(result)
      setSelectedId((currentId) => {
        if (currentId && !result.some((request) => request.idSolicitud === currentId)) {
          setTracking(null)
          return null
        }
        return currentId
      })
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudieron cargar tus solicitudes.'))
    } finally {
      setLoading(false)
    }
  }, [selectedId])

  useEffect(() => { reload() }, [reload])

  async function openTracking(id) {
    setSelectedId(id)
    setTracking(null)
    setOpening(true)
    setError('')
    try {
      setTracking(await requestsApi.tracking(id))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo cargar el seguimiento de la solicitud.'))
    } finally {
      setOpening(false)
    }
  }

  const filtered = useMemo(() => requests.filter((request) => {
    const matchesQuery = `${request.codigo} ${request.estado}`.toLowerCase().includes(query.trim().toLowerCase())
    return matchesQuery && (!status || request.estado === status)
  }), [requests, query, status])

  return (
    <main>
      <section className="quotes-content" aria-labelledby="request-tracking-title">
        <div className="eyebrow"><span /> CU05 · SEGUIMIENTO</div>
        <h1 id="request-tracking-title">Mis solicitudes</h1>
        <p className="workspace-intro">Consulta el estado, las cotizaciones y los pedidos vinculados a tus solicitudes.</p>
        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {loading && <p className="quote-loading" role="status">Cargando solicitudes…</p>}
        {!loading && requests.length === 0 && !error && (
          <p className="quote-empty">Todavía no has registrado solicitudes.</p>
        )}

        {requests.length > 0 && (
          <div className="quotes-grid client-quotes-grid">
            <section className="quote-column" aria-label="Solicitudes propias">
              <div className="quote-column-heading">
                <div><p className="panel-kicker">EMPRESA</p><h2>Solicitudes registradas</h2></div>
                <span className="count-badge">{filtered.length}</span>
              </div>
              <div className="request-tracking-filters">
                <label>Buscar por código
                  <input className="form-control" value={query} onChange={(event) => setQuery(event.target.value)} />
                </label>
                <label>Estado
                  <select className="form-select" value={status} onChange={(event) => setStatus(event.target.value)}>
                    <option value="">Todos</option>
                    {[...new Set(requests.map((request) => request.estado))].sort().map((value) => (
                      <option key={value} value={value}>{value.replaceAll('_', ' ')}</option>
                    ))}
                  </select>
                </label>
              </div>
              <div className="quote-list">
                {filtered.map((request) => (
                  <button className="quote-list-item" key={request.idSolicitud} type="button"
                    onClick={() => openTracking(request.idSolicitud)} disabled={opening} aria-current={selectedId === request.idSolicitud ? 'true' : undefined}>
                    <span className="quote-item-top"><strong>{request.codigo}</strong>
                      <span className={`request-state state-${request.estado.toLowerCase()}`}>{request.estado}</span></span>
                    <span className="quote-date">Registrada: {new Date(request.fechaRegistro).toLocaleDateString('es-PE')}</span>
                  </button>
                ))}
                {filtered.length === 0 && <p className="quote-empty">No hay solicitudes que coincidan con los filtros.</p>}
              </div>
            </section>

            <section className="quote-editor request-tracking-detail" aria-label="Seguimiento de solicitud" aria-live="polite">
              <p className="panel-kicker">SEGUIMIENTO</p>
              <h2>{tracking?.solicitud.codigo || (selectedId ? 'Solicitud seleccionada' : 'Selecciona una solicitud')}</h2>
              {opening && <p role="status" className="quote-loading">Cargando seguimiento…</p>}
              {tracking && (
                <>
                  <div className="client-quote-facts">
                    <div><span>Estado actual</span><strong>{tracking.solicitud.estado}</strong></div>
                    <div><span>Fecha de registro</span><strong>{new Date(tracking.solicitud.fechaRegistro).toLocaleString('es-PE')}</strong></div>
                    <div><span>Plazo requerido</span><strong>{tracking.solicitud.plazoRequerido}</strong></div>
                    <div><span>Registrada por</span><strong>{tracking.solicitud.nombreRegistrador}</strong></div>
                  </div>
                  {tracking.solicitud.observaciones && (
                    <p className="quote-answer"><strong>Observaciones:</strong> {tracking.solicitud.observaciones}</p>
                  )}
                  <h3>Productos solicitados</h3>
                  <div className="quote-detail-lines">
                    {tracking.solicitud.productos.map((product, index) => (
                      <div className="quote-line-static" key={`${product.idProducto}-${index}`}>
                        <div><strong>{product.titulo}</strong><small>{product.codigo}</small></div>
                        <span>Cantidad: {product.cantidad}</span>
                      </div>
                    ))}
                  </div>

                  <h3>Cotizaciones y versiones</h3>
                  {tracking.cotizaciones.length === 0
                    ? <p className="quote-empty">Esta solicitud todavía no tiene cotizaciones disponibles.</p>
                    : tracking.cotizaciones.map((quote) => (
                      <article className="request-tracking-card" key={quote.idCotizacion}>
                        <div className="quote-item-top"><strong>{quote.codigo} · versión {quote.version}</strong>
                          <span className={`request-state state-${quote.estado.toLowerCase()}`}>{quote.estado}</span></div>
                        <p>Emisión: {new Date(quote.fechaEmision).toLocaleDateString('es-PE')} · Vigencia: {quote.fechaVigencia}</p>
                        <p>Subtotal S/ {money(quote.subtotal)} · IGV S/ {money(quote.igv)} · Total S/ {money(quote.total)}</p>
                        {quote.condiciones && <p><strong>Condiciones:</strong> {quote.condiciones}</p>}
                        {quote.tipoRespuesta && (
                          <p className="quote-answer"><strong>Tu respuesta:</strong> {quote.tipoRespuesta}
                            {quote.comentarioRespuesta ? ` · ${quote.comentarioRespuesta}` : ''}</p>
                        )}
                        <StateHistory tipoEntidad="COTIZACION" idEntidad={quote.idCotizacion} />
                      </article>
                    ))}

                  <h3>Pedido relacionado</h3>
                  {tracking.pedidos.length === 0
                    ? <p className="quote-empty">No se ha generado un pedido para esta solicitud.</p>
                    : tracking.pedidos.map((order) => (
                      <article className="request-tracking-card" key={order.idPedido}>
                        <div className="quote-item-top"><strong>{order.codigo}</strong>
                          <span className={`request-state state-${order.estado.toLowerCase()}`}>{order.estado}</span></div>
                        <p>Generado: {new Date(order.fechaGeneracion).toLocaleString('es-PE')} · Cotización {order.cotizacion.codigo} · versión {order.cotizacion.version}</p>
                        {order.observaciones && <p><strong>Actualizaciones:</strong> {order.observaciones}</p>}
                        <StateHistory tipoEntidad="PEDIDO" idEntidad={order.idPedido} />
                      </article>
                    ))}
                  <StateHistory tipoEntidad="SOLICITUD" idEntidad={tracking.solicitud.idSolicitud} />
                </>
              )}
            </section>
          </div>
        )}
      </section>
      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Información de solicitudes asociada a tu empresa.</span>
      </footer>
    </main>
  )
}
