import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { ordersApi } from '../../api/orders.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'
import StateHistory from '../../components/StateHistory.jsx'

const money = (value) => Number(value || 0).toFixed(2)
const safeError = (error, fallback) => error instanceof ApiError ? error.message : fallback

export default function ClientOrdersPage() {
  const { user } = useAuth()
  const [orders, setOrders] = useState([])
  const [selected, setSelected] = useState(null)
  const [loading, setLoading] = useState(true)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')

  const reload = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      setOrders(await ordersApi.mine())
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudieron cargar tus pedidos.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { reload() }, [reload])

  async function openOrder(id) {
    setWorking(true)
    setError('')
    try {
      setSelected(await ordersApi.mineDetail(id))
    } catch (requestError) {
      setError(safeError(requestError, 'No se pudo abrir el pedido.'))
    } finally {
      setWorking(false)
    }
  }

  return (
    <main>

      <section className="orders-content" aria-labelledby="client-orders-title">
        <div className="eyebrow"><span /> PEDIDOS DE MI EMPRESA</div>
        <h1 id="client-orders-title">Mis pedidos</h1>
        <p className="workspace-intro">Consulta el estado y las actualizaciones comunicadas por el responsable de pedidos.</p>
        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {loading && <p className="quote-loading" role="status">Cargando pedidos…</p>}

        <div className="orders-grid client-orders-grid">
          <section className="quote-column" aria-label="Lista de pedidos">
            <div className="quote-column-heading">
              <div><p className="panel-kicker">EMPRESA</p><h2>Pedidos de {user?.razonSocialCliente}</h2></div>
              <span className="count-badge">{orders.length}</span>
            </div>
            <div className="quote-list">
              {orders.map((order) => (
                <button className="quote-list-item" key={order.idPedido} type="button"
                  onClick={() => openOrder(order.idPedido)} disabled={working}>
                  <span className="quote-item-top"><strong>{order.codigo}</strong>
                    <span className={`request-state state-${order.estado.toLowerCase()}`}>{order.estado}</span></span>
                  <span className="quote-company">Cotización {order.codigoCotizacion}</span>
                  <span className="quote-date">{new Date(order.fechaGeneracion).toLocaleDateString('es-PE')} · S/ {money(order.monto)}</span>
                </button>
              ))}
              {orders.length === 0 && <p className="quote-empty">Todavía no hay pedidos para tu empresa.</p>}
            </div>
          </section>

          <section className="quote-editor" aria-label="Detalle del pedido" aria-live="polite">
            <p className="panel-kicker">DETALLE DEL PEDIDO</p>
            <h2>{selected ? selected.codigo : 'Selecciona un pedido'}</h2>
            {selected && (
              <>
                <div className="client-quote-facts">
                  <div><span>Estado</span><strong>{selected.estado}</strong></div>
                  <div><span>Fecha de generación</span><strong>{new Date(selected.fechaGeneracion).toLocaleString('es-PE')}</strong></div>
                  <div><span>Cotización</span><strong>{selected.cotizacion.codigo} · v{selected.cotizacion.version}</strong></div>
                  <div><span>Total</span><strong>S/ {money(selected.cotizacion.total)}</strong></div>
                </div>
                <div className="quote-detail-lines">
                  {selected.cotizacion.lineas.map((line, index) => (
                    <div className="quote-line-static" key={`${line.idProducto}-${index}`}>
                      <div><strong>{line.titulo}</strong><small>{line.codigo}</small></div>
                      <span>{line.cantidad} × S/ {money(line.precioUnitario)}</span>
                      <strong>S/ {money(line.subtotal)}</strong>
                    </div>
                  ))}
                </div>
                <div className="quote-totals">
                  <div><span>Subtotal</span><strong>S/ {money(selected.cotizacion.subtotal)}</strong></div>
                  <div><span>IGV (18%)</span><strong>S/ {money(selected.cotizacion.igv)}</strong></div>
                  <div className="quote-total-final"><span>Total</span><strong>S/ {money(selected.cotizacion.total)}</strong></div>
                </div>
                {selected.observaciones && (
                  <p className="quote-answer"><strong>Actualizaciones del responsable:</strong> {selected.observaciones}</p>
                )}
                <StateHistory tipoEntidad="PEDIDO" idEntidad={selected.idPedido} />
              </>
            )}
          </section>
        </div>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Solo se muestran pedidos de tu empresa.</span>
      </footer>
    </main>
  )
}
