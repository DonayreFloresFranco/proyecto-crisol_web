import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { quotesApi } from '../../api/quotes.js'
import { requestsApi } from '../../api/requests.js'
import { catalogApi } from '../../api/catalog.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'

const money = (value) => Number(value || 0).toFixed(2)
const safeError = (error, fallback) => error instanceof ApiError ? error.message : fallback

export default function AdvisorQuotesPage() {
  const { user } = useAuth()
  const [evaluated, setEvaluated] = useState([])
  const [quotes, setQuotes] = useState([])
  const [changeRequests, setChangeRequests] = useState([])
  const [catalog, setCatalog] = useState([])
  const [requestDetail, setRequestDetail] = useState(null)
  const [quoteDetail, setQuoteDetail] = useState(null)
  const [versionSource, setVersionSource] = useState(null)
  const [lineas, setLineas] = useState([])
  const [condiciones, setCondiciones] = useState('')
  const [fechaVigencia, setFechaVigencia] = useState('')
  const [plazoEntregaDias, setPlazoEntregaDias] = useState('')
  const [rejectMotivo, setRejectMotivo] = useState('')
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const reload = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [evaluatedList, quoteList, changeList, catalogList] = await Promise.all([
        quotesApi.evaluatedRequests(), quotesApi.list(), quotesApi.changeRequests(), catalogApi.list(),
      ])
      setEvaluated(evaluatedList)
      setQuotes(quoteList)
      setChangeRequests(changeList)
      setCatalog(catalogList)
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo cargar la información de cotizaciones.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { reload() }, [reload])

  const referencePrices = useMemo(() => new Map(catalog.map((product) => [product.idProducto, product.precioReferencial])), [catalog])
  const preview = useMemo(() => {
    const subtotal = lineas.reduce((sum, line) =>
      sum + Number(line.cantidad || 0) * Number(line.precioUnitario || 0), 0)
    const igv = subtotal * 0.18
    return { subtotal, igv, total: subtotal + igv }
  }, [lineas])

  function fillForm(items) {
    setLineas(items.map((item) => ({
      idProducto: item.idProducto,
      cantidad: item.cantidad,
      precioUnitario: referencePrices.get(item.idProducto) ?? item.precioUnitario ?? '',
    })))
    setCondiciones('')
    setFechaVigencia('')
    setPlazoEntregaDias('')
    setError('')
    setNotice('')
  }

  async function openEvaluated(id) {
    setWorking(true)
    setError('')
    try {
      const detail = await requestsApi.get(id)
      setRequestDetail(detail)
      setVersionSource(null)
      setQuoteDetail(null)
      fillForm(detail.productos)
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir la solicitud.'))
    } finally {
      setWorking(false)
    }
  }

  async function openChangeRequest(id) {
    setWorking(true)
    setError('')
    try {
      const detail = await quotesApi.get(id)
      setVersionSource(detail)
      setRequestDetail(null)
      setQuoteDetail(null)
      fillForm(detail.lineas)
      setCondiciones(detail.condiciones || '')
      setFechaVigencia(detail.fechaVigencia)
      setPlazoEntregaDias(String(detail.plazoEntregaDias))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  async function viewQuote(id) {
    setWorking(true)
    setError('')
    try {
      setQuoteDetail(await quotesApi.get(id))
      setRequestDetail(null)
      setVersionSource(null)
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  function payload() {
    return {
      idSolicitud: versionSource ? versionSource.idSolicitud : requestDetail?.idSolicitud,
      lineas: lineas.map((line) => ({
        idProducto: Number(line.idProducto),
        cantidad: Number(line.cantidad),
        precioUnitario: Number(line.precioUnitario),
      })),
      condiciones: condiciones.trim() || null,
      fechaVigencia,
      plazoEntregaDias: Number(plazoEntregaDias),
    }
  }

  async function saveDraft(event, sendAfter) {
    event?.preventDefault()
    if (working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const created = versionSource
        ? await quotesApi.newVersion(versionSource.idCotizacion, payload())
        : await quotesApi.create(payload())
      if (sendAfter) {
        const sent = await quotesApi.send(created.idCotizacion)
        setNotice(`La cotización ${sent.codigo} fue enviada al cliente.`)
        setQuoteDetail(sent)
      } else {
        setNotice(`La cotización ${created.codigo} quedó guardada como borrador.`)
        setQuoteDetail(created)
      }
      setVersionSource(null)
      setRequestDetail(null)
      setLineas([])
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo guardar la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  async function sendExisting(id) {
    if (working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const sent = await quotesApi.send(id)
      setNotice(`La cotización ${sent.codigo} fue enviada al cliente.`)
      setQuoteDetail(sent)
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo enviar la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  async function rejectChanges(event) {
    event.preventDefault()
    if (!versionSource || working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      await quotesApi.rejectChanges(versionSource.idCotizacion, rejectMotivo.trim())
      setNotice('Los cambios fueron rechazados y la solicitud pasó a INVIABLE.')
      setVersionSource(null)
      setRejectMotivo('')
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo registrar el rechazo de los cambios.'))
    } finally {
      setWorking(false)
    }
  }

  function updateLine(index, field, value) {
    setLineas((items) => items.map((line, lineIndex) =>
      lineIndex === index ? { ...line, [field]: value } : line))
  }

  return (
    <main>

      <section className="quotes-content" aria-labelledby="quotes-title">
        <div className="eyebrow"><span /> CU07 / CU09 · COTIZACIONES</div>
        <h1 id="quotes-title">Cotizaciones</h1>
        <p className="workspace-intro">Elabora, envía y reevalúa cotizaciones de solicitudes evaluadas.</p>
        {notice && <div className="alert alert-success quote-alert" role="status">{notice}</div>}
        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {loading && <p className="quote-loading" role="status">Cargando cotizaciones…</p>}

        <div className="quotes-grid">
          <section className="quote-column" aria-labelledby="evaluated-title">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">CU07</p><h2 id="evaluated-title">Solicitudes evaluadas</h2></div>
              <span className="count-badge">{evaluated.length}</span>
            </div>
            <div className="quote-list">
              {evaluated.map((request) => (
                <button className="quote-list-item" key={request.idSolicitud} type="button"
                  onClick={() => openEvaluated(request.idSolicitud)} disabled={working}>
                  <span className="quote-item-top"><strong>{request.codigo}</strong><span className="request-state state-evaluada">EVALUADA</span></span>
                  <span className="quote-company">{request.razonSocial}</span>
                  <span className="quote-date">{new Date(request.fechaRegistro).toLocaleDateString('es-PE')}</span>
                </button>
              ))}
              {evaluated.length === 0 && <p className="quote-empty">No hay solicitudes evaluadas pendientes de cotizar.</p>}
            </div>

            <div className="quote-column-heading second-heading">
              <div><p className="panel-kicker">CU09</p><h2 id="changes-title">Cambios solicitados</h2></div>
              <span className="count-badge">{changeRequests.length}</span>
            </div>
            <div className="quote-list">
              {changeRequests.map((quote) => (
                <button className="quote-list-item" key={quote.idCotizacion} type="button"
                  onClick={() => openChangeRequest(quote.idCotizacion)} disabled={working}>
                  <span className="quote-item-top"><strong>{quote.codigo} · v{quote.version}</strong>
                    <span className="request-state state-cambiossolicitados">CAMBIOS_SOLICITADOS</span></span>
                  <span className="quote-company">{quote.razonSocial}</span>
                </button>
              ))}
              {changeRequests.length === 0 && <p className="quote-empty">No hay cotizaciones con cambios solicitados.</p>}
            </div>
          </section>

          <section className="quote-editor" aria-labelledby="editor-title">
            <p className="panel-kicker">ELABORAR COTIZACIÓN</p>
            <h2 id="editor-title">
              {versionSource ? `Nueva versión de ${versionSource.codigo}` : 'Nueva cotización'}
            </h2>
            {requestDetail && <p className="quote-context"><strong>{requestDetail.razonSocial}</strong> · {requestDetail.codigo}</p>}
            {versionSource && <p className="quote-context"><strong>Comentario del cliente:</strong> {versionSource.comentarioRespuesta || 'Sin comentario.'}</p>}

            {lineas.length === 0 ? (
              <p className="quote-empty">Selecciona una solicitud evaluada o una cotización con cambios para empezar.</p>
            ) : (
              <form onSubmit={(event) => saveDraft(event, false)}>
                <div className="quote-lines">
                  {lineas.map((line, index) => (
                    <div className="quote-line" key={`${line.idProducto}-${index}`}>
                      <label>Producto
                        <select className="form-select" value={line.idProducto} disabled
                          onChange={(event) => updateLine(index, 'idProducto', event.target.value)}>
                          <option value={line.idProducto}>
                            {catalog.find((product) => product.idProducto === line.idProducto)?.titulo || `Producto ${line.idProducto}`}
                          </option>
                        </select>
                      </label>
                      <label>Cantidad
                        <input className="form-control" type="number" min="1" step="1" required value={line.cantidad}
                          onChange={(event) => updateLine(index, 'cantidad', event.target.value)} />
                      </label>
                      <label>Precio unitario (S/)
                        <input className="form-control" type="number" min="0.01" step="0.01" required value={line.precioUnitario}
                          onChange={(event) => updateLine(index, 'precioUnitario', event.target.value)} />
                      </label>
                    </div>
                  ))}
                </div>

                <div className="quote-extra">
                  <label>Condiciones
                    <textarea className="form-control" rows="2" maxLength={500} value={condiciones}
                      onChange={(event) => setCondiciones(event.target.value)} />
                  </label>
                  <label>Fecha de vigencia
                    <input className="form-control" type="date" required value={fechaVigencia}
                      onChange={(event) => setFechaVigencia(event.target.value)} />
                  </label>
                  <label>Plazo de entrega (días)
                    <input className="form-control" type="number" min="1" step="1" required value={plazoEntregaDias}
                      onChange={(event) => setPlazoEntregaDias(event.target.value)} />
                  </label>
                </div>

                <div className="quote-totals" aria-label="Importes calculados por el servidor al guardar">
                  <div><span>Subtotal</span><strong>S/ {money(preview.subtotal)}</strong></div>
                  <div><span>IGV (18%)</span><strong>S/ {money(preview.igv)}</strong></div>
                  <div className="quote-total-final"><span>Total</span><strong>S/ {money(preview.total)}</strong></div>
                </div>
                <p className="quote-hint">El servidor recalcula y guarda estos importes con precisión monetaria.</p>

                <div className="form-actions">
                  <button className="btn admin-secondary-button" type="submit" disabled={working}>Guardar borrador</button>
                  <button className="btn admin-primary-button" type="button" disabled={working}
                    onClick={(event) => saveDraft(event, true)}>Guardar y enviar</button>
                </div>
              </form>
            )}

            {versionSource && (
              <form className="quote-reject-form" onSubmit={rejectChanges}>
                <label>Motivo si los cambios no son viables
                  <textarea className="form-control" rows="2" maxLength={500} required value={rejectMotivo}
                    onChange={(event) => setRejectMotivo(event.target.value)} />
                </label>
                <button className="btn btn-outline-danger" type="submit" disabled={working}>Rechazar cambios</button>
              </form>
            )}
          </section>

          <section className="quote-column" aria-labelledby="drafts-title">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">SEGUIMIENTO ASESOR</p><h2 id="drafts-title">Cotizaciones gestionadas</h2></div>
              <span className="count-badge">{quotes.length}</span>
            </div>
            <div className="quote-list">
              {quotes.map((quote) => (
                <div className="quote-list-item static-item" key={quote.idCotizacion}>
                  <button className="quote-item-button" type="button" onClick={() => viewQuote(quote.idCotizacion)} disabled={working}>
                    <span className="quote-item-top"><strong>{quote.codigo} · v{quote.version}</strong>
                      <span className={`request-state state-${quote.estado.toLowerCase()}`}>{quote.estado}</span></span>
                    <span className="quote-company">{quote.razonSocial}</span>
                    <span className="quote-date">S/ {money(quote.total)}</span>
                  </button>
                  {quote.estado === 'BORRADOR' && (
                    <button className="btn catalog-action" type="button" onClick={() => sendExisting(quote.idCotizacion)}
                      disabled={working}>Enviar</button>
                  )}
                </div>
              ))}
              {quotes.length === 0 && <p className="quote-empty">Aún no hay cotizaciones registradas.</p>}
            </div>

            {quoteDetail && (
              <div className="quote-detail-mini" role="status">
                <strong>{quoteDetail.codigo} · versión {quoteDetail.version}</strong>
                <p>Subtotal S/ {money(quoteDetail.subtotal)} · IGV S/ {money(quoteDetail.igv)} · Total S/ {money(quoteDetail.total)}</p>
                <p>Vigencia: {quoteDetail.fechaVigencia} · Estado: {quoteDetail.estado}</p>
              </div>
            )}
          </section>
        </div>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Precios históricos por versión; no se recalculan.</span>
      </footer>
    </main>
  )
}
