import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { catalogApi } from '../../api/catalog.js'
import { requestsApi } from '../../api/requests.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'
import Icon from '../../components/Icon.jsx'

const emptyLine = () => ({ idProducto: '', cantidad: '1' })

function safeErrorMessage(error, fallback) {
  return error instanceof ApiError ? error.message : fallback
}

export default function ClientRequestPage() {
  const { user } = useAuth()
  const [products, setProducts] = useState([])
  const [lines, setLines] = useState([emptyLine()])
  const [plazoRequerido, setPlazoRequerido] = useState('')
  const [observaciones, setObservaciones] = useState('')
  const [loadingProducts, setLoadingProducts] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [successCode, setSuccessCode] = useState('')

  useEffect(() => {
    let active = true
    catalogApi.list()
      .then((availableProducts) => { if (active) setProducts(availableProducts) })
      .catch((requestError) => {
        if (active) setError(safeErrorMessage(requestError, 'No se pudo cargar el catálogo disponible.'))
      })
      .finally(() => { if (active) setLoadingProducts(false) })
    return () => { active = false }
  }, [])

  function updateLine(index, field, value) {
    setLines((current) => current.map((line, lineIndex) =>
      lineIndex === index ? { ...line, [field]: value } : line))
  }

  function resetForm() {
    setLines([emptyLine()])
    setPlazoRequerido('')
    setObservaciones('')
    setError('')
    setSuccessCode('')
  }

  async function submit(event) {
    event.preventDefault()
    if (submitting) return
    setSubmitting(true)
    setError('')
    setSuccessCode('')
    try {
      const created = await requestsApi.create({
        productos: lines.map((line) => ({
          idProducto: Number(line.idProducto),
          cantidad: Number(line.cantidad),
        })),
        plazoRequerido,
        observaciones: observaciones.trim() || null,
      })
      setSuccessCode(created.codigo)
      setLines([emptyLine()])
      setPlazoRequerido('')
      setObservaciones('')
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo registrar la solicitud.'))
    } finally {
      setSubmitting(false)
    }
  }


  return (
    <main>

      <section className="request-content" aria-labelledby="request-title">
        <div className="eyebrow"><span /> CU04 · SOLICITUD DE COTIZACIÓN</div>
        <h1 id="request-title">Nueva solicitud</h1>
        <p className="workspace-intro">Indica los productos y el plazo requerido. La solicitud quedará asociada a tu empresa.</p>

        {successCode && (
          <div className="request-success" role="status">
            <Icon name="check" size={18} className="success-check" />
            <div>
              <strong>Solicitud registrada</strong>
              <p>Tu código de solicitud es <code>{successCode}</code>.</p>
            </div>
            <button className="btn admin-secondary-button" type="button" onClick={resetForm}>Registrar otra</button>
          </div>
        )}

        <div className="request-company-panel" aria-label="Empresa asociada a la sesión">
          <div><p className="panel-kicker">EMPRESA SOLICITANTE</p><strong>{user?.razonSocialCliente}</strong></div>
          <div><p className="panel-kicker">CUENTA</p><span>{user?.correo}</span></div>
          <span className="read-only-label">Desde tu sesión</span>
        </div>

        <form className="request-form" onSubmit={submit}>
          <div className="request-form-heading">
            <div><p className="panel-kicker">DETALLE</p><h2>Productos solicitados</h2></div>
            <button className="btn admin-secondary-button" type="button" onClick={() => setLines((items) => [...items, emptyLine()])}
              disabled={loadingProducts || submitting}>
              + Agregar producto
            </button>
          </div>

          {loadingProducts && <p className="request-loading" role="status">Cargando productos disponibles…</p>}
          {!loadingProducts && products.length === 0 && (
            <p className="request-empty">No hay productos disponibles en el catálogo en este momento.</p>
          )}

          <div className="request-lines">
            {lines.map((line, index) => (
              <div className="request-line" key={index}>
                <label className="request-product-field">Producto
                  <select className="form-select" required value={line.idProducto}
                    onChange={(event) => updateLine(index, 'idProducto', event.target.value)} disabled={loadingProducts || submitting}>
                    <option value="">Selecciona un producto disponible</option>
                    {products.map((product) => (
                      <option key={product.idProducto} value={product.idProducto}>
                        {product.codigo} · {product.titulo} · {Number(product.precioReferencial).toFixed(2)}
                      </option>
                    ))}
                  </select>
                </label>
                <label className="request-quantity-field">Cantidad
                  <input className="form-control" type="number" min="1" step="1" required value={line.cantidad}
                    onChange={(event) => updateLine(index, 'cantidad', event.target.value)} disabled={submitting} />
                </label>
                <button className="btn remove-line-button" type="button" aria-label={`Quitar producto ${index + 1}`}
                  onClick={() => setLines((items) => items.filter((_, lineIndex) => lineIndex !== index))}
                  disabled={lines.length === 1 || submitting}>
                  Quitar
                </button>
              </div>
            ))}
          </div>

          <div className="request-extra-fields">
            <label>Plazo requerido
              <input className="form-control" type="date" required value={plazoRequerido}
                onChange={(event) => setPlazoRequerido(event.target.value)} disabled={submitting} />
            </label>
            <label>Observaciones <span className="field-optional">(opcional)</span>
              <textarea className="form-control" rows="4" maxLength={500} value={observaciones}
                onChange={(event) => setObservaciones(event.target.value)} disabled={submitting}
                placeholder="Puedes describir aquí un producto que no esté listado en el catálogo." />
            </label>
          </div>

          {error && <p className="form-error" role="alert">{error}</p>}
          <div className="request-submit-row">
            <button className="btn admin-primary-button" type="submit"
              disabled={submitting || loadingProducts || products.length === 0 || lines.length === 0}>
              {submitting ? 'Registrando…' : 'Confirmar solicitud'}
            </button>
            <span>El sistema asignará un código al registrar.</span>
          </div>
        </form>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>La empresa asociada se toma de tu sesión.</span>
      </footer>
    </main>
  )
}
