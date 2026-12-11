import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ordersApi } from '../../api/orders.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'

const money = (value) => Number(value || 0).toFixed(2)
const safeError = (error, fallback) => error instanceof ApiError ? error.message : fallback

export default function ResponsibleOrdersPage() {
  const { user } = useAuth()
  const [accepted, setAccepted] = useState([])
  const [orders, setOrders] = useState([])
  const [selectedQuote, setSelectedQuote] = useState(null)
  const [selectedOrder, setSelectedOrder] = useState(null)
  const [createdCode, setCreatedCode] = useState('')
  const [observation, setObservation] = useState('')
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const reload = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [quoteList, orderList] = await Promise.all([ordersApi.acceptedQuotes(), ordersApi.list()])
      setAccepted(quoteList)
      setOrders(orderList)
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo cargar la información de pedidos.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { reload() }, [reload])

  async function reviewQuote(id) {
    setWorking(true)
    setError('')
    setNotice('')
    setSelectedOrder(null)
    try {
      setSelectedQuote(await ordersApi.acceptedQuote(id))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo revisar la cotización.'))
    } finally {
      setWorking(false)
    }
  }

  async function createOrder() {
    if (!selectedQuote || working) return
    if (!window.confirm(`¿Generar el pedido desde la cotización ${selectedQuote.codigo}?`)) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const created = await ordersApi.create(selectedQuote.idCotizacion)
      setCreatedCode(created.codigo)
      setNotice(`Pedido ${created.codigo} generado correctamente.`)
      setSelectedQuote(null)
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo generar el pedido.'))
    } finally {
      setWorking(false)
    }
  }

  async function openOrder(id) {
    setWorking(true)
    setError('')
    setNotice('')
    setObservation('')
    setSelectedQuote(null)
    try {
      setSelectedOrder(await ordersApi.get(id))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir el pedido.'))
    } finally {
      setWorking(false)
    }
  }

  async function updateStatus(estado) {
    if (!selectedOrder || working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const updated = await ordersApi.updateStatus(selectedOrder.idPedido, estado, observation)
      setSelectedOrder(updated)
      setObservation('')
      setNotice(estado === 'EN_ATENCION' ? 'El pedido pasó a EN_ATENCION.' : 'El pedido pasó a ATENDIDO.')
      await reload()
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo actualizar el pedido.'))
    } finally {
      setWorking(false)
    }
  }

  return (
    <main>

      <section className="orders-content" aria-labelledby="orders-title">
        <div className="eyebrow"><span /> CU10 / CU11 · PEDIDOS CORPORATIVOS</div>
        <h1 id="orders-title">Pedidos</h1>
        <p className="workspace-intro">Genera pedidos desde cotizaciones aceptadas y actualiza su atención.</p>
        {notice && <div className="alert alert-success quote-alert" role="status">{notice}</div>}
        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {createdCode && (
          <div className="alert alert-success quote-alert" role="status">
            Código del pedido generado: <strong>{createdCode}</strong>
          </div>
        )}
        {loading && <p className="quote-loading" role="status">Cargando pedidos…</p>}

        <div className="orders-grid">
          <section className="quote-column" aria-labelledby="accepted-title">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">CU10</p><h2 id="accepted-title">Cotizaciones aceptadas</h2></div>
              <span className="count-badge">{accepted.length}</span>
            </div>
            <div className="quote-list">
              {accepted.map((quote) => (
                <button className="quote-list-item" key={quote.idCotizacion} type="button"
                  onClick={() => reviewQuote(quote.idCotizacion)} disabled={working}>
                  <span className="quote-item-top"><strong>{quote.codigo} · v{quote.version}</strong>
                    <span className="request-state state-aceptada">ACEPTADA</span></span>
                  <span className="quote-company">{quote.razonSocial}</span>
                  <span className="quote-date">S/ {money(quote.total)} · {quote.fechaVigencia}</span>
                </button>
              ))}
              {accepted.length === 0 && <p className="quote-empty">No hay cotizaciones aceptadas pendientes de pedido.</p>}
            </div>
          </section>

          <section className="quote-editor" aria-label="Revisión y generación" aria-live="polite">
            <p className="panel-kicker">REVISIÓN</p>
            <h2>{selectedQuote ? selectedQuote.codigo : 'Selecciona una cotización'}</h2>
            {selectedQuote && (
              <>
                <div className="client-quote-facts">
                  <div><span>Empresa</span><strong>{selectedQuote.razonSocial}</strong></div>
                  <div><span>RUC</span><strong>{selectedQuote.ruc}</strong></div>
                  <div><span>Total</span><strong>S/ {money(selectedQuote.total)}</strong></div>
                  <div><span>Versión</span><strong>{selectedQuote.version}</strong></div>
                </div>
                <p className="quote-conditions"><strong>Condiciones:</strong> {selectedQuote.condiciones || 'Sin condiciones.'}</p>
                <div className="quote-detail-lines">
                  {selectedQuote.lineas.map((line, index) => (
                    <div className="quote-line-static" key={`${line.idProducto}-${index}`}>
                      <div><strong>{line.titulo}</strong><small>{line.codigo}</small></div>
                      <span>{line.cantidad} × S/ {money(line.precioUnitario)}</span>
                      <strong>S/ {money(line.subtotal)}</strong>
                    </div>
                  ))}
                </div>
                <div className="quote-totals">
                  <div><span>Subtotal</span><strong>S/ {money(selectedQuote.subtotal)}</strong></div>
                  <div><span>IGV (18%)</span><strong>S/ {money(selectedQuote.igv)}</strong></div>
                  <div className="quote-total-final"><span>Total</span><strong>S/ {money(selectedQuote.total)}</strong></div>
                </div>
                <div className="form-actions">
                  <button className="btn admin-primary-button" type="button" onClick={createOrder} disabled={working}>
                    Confirmar y generar pedido
                  </button>
                </div>
              </>
            )}
          </section>

          <section className="quote-column" aria-labelledby="order-list-title">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">CU11</p><h2 id="order-list-title">Pedidos emitidos</h2></div>
              <span className="count-badge">{orders.length}</span>
            </div>
            <div className="quote-list">
              {orders.map((order) => (
                <button className="quote-list-item" key={order.idPedido} type="button"
                  onClick={() => openOrder(order.idPedido)} disabled={working}>
                  <span className="quote-item-top"><strong>{order.codigo}</strong>
                    <span className={`request-state state-${order.estado.toLowerCase()}`}>{order.estado}</span></span>
                  <span className="quote-company">{order.razonSocial} · {order.codigoCotizacion}</span>
                  <span className="quote-date">S/ {money(order.monto)}</span>
                </button>
              ))}
              {orders.length === 0 && <p className="quote-empty">Todavía no se han generado pedidos.</p>}
            </div>

            {selectedOrder && (
              <div className="order-detail-card" aria-live="polite">
                <strong>{selectedOrder.codigo} · {selectedOrder.estado}</strong>
                <p>Responsable: {selectedOrder.nombreResponsable}</p>
                <p>Generado: {new Date(selectedOrder.fechaGeneracion).toLocaleString('es-PE')}</p>
                <p>Cotización: {selectedOrder.cotizacion.codigo} · S/ {money(selectedOrder.cotizacion.total)}</p>
                {selectedOrder.observaciones && <p><strong>Observaciones:</strong> {selectedOrder.observaciones}</p>}
                {selectedOrder.estado !== 'ATENDIDO' && (
                  <div className="order-status-actions">
                    <label>Observación (opcional)
                      <textarea className="form-control" rows="2" maxLength={500} value={observation}
                        onChange={(event) => setObservation(event.target.value)} disabled={working} />
                    </label>
                    <button className="btn catalog-outline-button" type="button" disabled={working}
                      onClick={() => updateStatus(selectedOrder.estado === 'GENERADO' ? 'EN_ATENCION' : 'ATENDIDO')}>
                      {selectedOrder.estado === 'GENERADO' ? 'Poner en atención' : 'Marcar atendido'}
                    </button>
                  </div>
                )}
              </div>
            )}
          </section>
        </div>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Un pedido por cotización aceptada.</span>
      </footer>
    </main>
  )
}
