import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { quotesApi } from '../../api/quotes.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'
import StateHistory from '../../components/StateHistory.jsx'

const money = (value) => Number(value || 0).toFixed(2)
const safeError = (error, fallback) => error instanceof ApiError ? error.message : fallback

export default function ClientQuotesPage() {
  const { user } = useAuth()
  const [quotes, setQuotes] = useState([])
  const [selected, setSelected] = useState(null)
  const [comment, setComment] = useState('')
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const reload = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setQuotes(await quotesApi.mine())
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudieron cargar tus cotizaciones.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { reload() }, [reload])

  async function openQuote(id) {
    setWorking(true)
    setError('')
    setNotice('')
    setComment('')
    try {
      setSelected(await quotesApi.mineDetail(id))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  async function respond(accion, needsComment) {
    if (!selected || working) return
    if (needsComment && !comment.trim()) {
      setError('Indica un comentario para continuar.')
      return
    }
    if (accion === 'ACEPTAR' && !window.confirm('¿Aceptas esta cotización? La decisión no se puede revertir desde esta pantalla.')) {
      return
    }
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const updated = await quotesApi.respond(selected.idCotizacion, {
        accion,
        comentario: comment.trim() || null,
      })
      setSelected(updated)
      setComment('')
      setNotice(accion === 'ACEPTAR'
        ? 'La cotización fue aceptada.'
        : accion === 'RECHAZAR'
          ? 'La cotización fue rechazada.'
          : 'Los cambios solicitados fueron registrados.')
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo registrar tu respuesta.'))
    } finally {
      setWorking(false)
    }
  }

  return (
    <main>

      <section className="quotes-content" aria-labelledby="my-quotes-title">
        <div className="eyebrow"><span /> CU08 · COTIZACIONES RECIBIDAS</div>
        <h1 id="my-quotes-title">Mis cotizaciones</h1>
        <p className="workspace-intro">Revisa las propuestas de Crisol y registra tu respuesta.</p>
        {notice && <div className="alert alert-success quote-alert" role="status">{notice}</div>}
        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {loading && <p className="quote-loading" role="status">Cargando cotizaciones…</p>}

        <div className="quotes-grid client-quotes-grid">
          <section className="quote-column" aria-label="Lista de cotizaciones">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">EMPRESA</p><h2>Cotizaciones de {user?.razonSocialCliente}</h2></div>
              <span className="count-badge">{quotes.length}</span>
            </div>
            <div className="quote-list">
              {quotes.map((quote) => (
                <button className="quote-list-item" key={quote.idCotizacion} type="button"
                  onClick={() => openQuote(quote.idCotizacion)} disabled={working}>
                  <span className="quote-item-top"><strong>{quote.codigo} · v{quote.version}</strong>
                    <span className={`request-state state-${quote.estado.toLowerCase()}`}>{quote.estado}</span></span>
                  <span className="quote-company">{quote.codigoSolicitud}</span>
                  <span className="quote-date">Vigencia: {quote.fechaVigencia} · S/ {money(quote.total)}</span>
                </button>
              ))}
              {quotes.length === 0 && <p className="quote-empty">Todavía no has recibido cotizaciones.</p>}
            </div>
          </section>

          <section className="quote-editor" aria-label="Detalle de cotización" aria-live="polite">
            <p className="panel-kicker">DETALLE</p>
            <h2>{selected ? `${selected.codigo} · versión ${selected.version}` : 'Selecciona una cotización'}</h2>
            {selected && (
              <>
                <div className="client-quote-facts">
                  <div><span>Solicitud</span><strong>{selected.codigoSolicitud}</strong></div>
                  <div><span>Vigencia</span><strong>{selected.fechaVigencia}</strong></div>
                  <div><span>Entrega</span><strong>{selected.plazoEntregaDias} días</strong></div>
                  <div><span>Estado</span><strong>{selected.estado}</strong></div>
                </div>
                <p className="quote-conditions"><strong>Condiciones:</strong> {selected.condiciones || 'Sin condiciones registradas.'}</p>

                <div className="quote-detail-lines">
                  {selected.lineas.map((line, index) => (
                    <div className="quote-line-static" key={`${line.idProducto}-${index}`}>
                      <div><strong>{line.titulo}</strong><small>{line.codigo}</small></div>
                      <span>{line.cantidad} × S/ {money(line.precioUnitario)}</span>
                      <strong>S/ {money(line.subtotal)}</strong>
                    </div>
                  ))}
                </div>

                <div className="quote-totals">
                  <div><span>Subtotal</span><strong>S/ {money(selected.subtotal)}</strong></div>
                  <div><span>IGV (18%)</span><strong>S/ {money(selected.igv)}</strong></div>
                  <div className="quote-total-final"><span>Total</span><strong>S/ {money(selected.total)}</strong></div>
                </div>

                {selected.tipoRespuesta && (
                  <p className="quote-answer"><strong>Tu respuesta:</strong> {selected.tipoRespuesta}
                    {selected.comentarioRespuesta ? ` — ${selected.comentarioRespuesta}` : ''}</p>
                )}
                <StateHistory tipoEntidad="COTIZACION" idEntidad={selected.idCotizacion} />

                {selected.estado === 'ENVIADA' && (
                  <div className="client-quote-actions">
                    <div className="form-actions">
                      <button className="btn admin-primary-button" type="button" disabled={working}
                        onClick={() => respond('ACEPTAR', false)}>Aceptar cotización</button>
                      <button className="btn admin-secondary-button" type="button" disabled={working}
                        onClick={() => respond('RECHAZAR', false)}>Rechazar</button>
                    </div>
                    <form className="quote-comment-form" onSubmit={(event) => { event.preventDefault(); respond('SOLICITAR_CAMBIOS', true) }}>
                      <label>Comentario para solicitar cambios
                        <textarea className="form-control" rows="3" maxLength={500} required value={comment}
                          onChange={(event) => setComment(event.target.value)} disabled={working} />
                      </label>
                      <button className="btn catalog-outline-button" type="submit" disabled={working || !comment.trim()}>
                        Solicitar cambios
                      </button>
                    </form>
                  </div>
                )}
              </>
            )}
          </section>
        </div>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Solo puedes responder cotizaciones de tu empresa.</span>
      </footer>
    </main>
  )
}
