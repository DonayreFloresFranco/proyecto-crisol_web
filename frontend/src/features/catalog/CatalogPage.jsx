import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { catalogApi } from '../../api/catalog.js'
import { ApiError } from '../../api/auth.js'
import { useAuth } from '../auth/AuthProvider.jsx'

const EMPTY_PRODUCT = { codigo: '', titulo: '', categoria: '', descripcion: '', precioReferencial: '', disponible: '' }
const currency = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' })

function safeErrorMessage(error, fallback) {
  return error instanceof ApiError ? error.message : fallback
}

function Availability({ available }) {
  return (
    <span className={`product-availability ${available ? 'available' : 'unavailable'}`}>
      <span aria-hidden="true" />{available ? 'Disponible' : 'No disponible'}
    </span>
  )
}

export default function CatalogPage() {
  const { user } = useAuth()
  const [products, setProducts] = useState([])
  const [query, setQuery] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [formError, setFormError] = useState('')
  const [editingId, setEditingId] = useState(null)
  const [productForm, setProductForm] = useState(EMPTY_PRODUCT)

  const loadProducts = useCallback(async (search = query) => {
    setLoading(true)
    setError('')
    try {
      setProducts(await catalogApi.list(search))
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo cargar el catálogo.'))
    } finally {
      setLoading(false)
    }
  }, [query])

  useEffect(() => {
    loadProducts('')
  }, []) // Load once; later searches are submitted explicitly.

  function editProduct(product) {
    setEditingId(product.idProducto)
    setProductForm({
      codigo: product.codigo,
      titulo: product.titulo,
      categoria: product.categoria,
      descripcion: product.descripcion || '',
      precioReferencial: product.precioReferencial,
      disponible: String(product.disponible),
    })
    setFormError('')
    setNotice('')
  }

  function resetForm() {
    setEditingId(null)
    setProductForm(EMPTY_PRODUCT)
    setFormError('')
  }

  async function saveProduct(event) {
    event.preventDefault()
    if (saving) return
    setSaving(true)
    setFormError('')
    setNotice('')
    const payload = {
      ...productForm,
      precioReferencial: Number(productForm.precioReferencial),
      disponible: productForm.disponible === 'true',
    }
    try {
      if (editingId === null) {
        await catalogApi.create(payload)
        setNotice('El producto quedó registrado en el catálogo.')
      } else {
        await catalogApi.update(editingId, payload)
        setNotice('Los datos del producto quedaron actualizados.')
      }
      resetForm()
      await loadProducts()
    } catch (requestError) {
      setFormError(safeErrorMessage(requestError, 'No se pudo guardar el producto.'))
    } finally {
      setSaving(false)
    }
  }

  async function changeAvailability(product) {
    if (product.disponible && !window.confirm(`¿Marcar “${product.titulo}” como no disponible?`)) return
    setError('')
    setNotice('')
    try {
      await catalogApi.setAvailability(product.idProducto, !product.disponible)
      setNotice(product.disponible ? 'El producto quedó no disponible.' : 'El producto volvió a estar disponible.')
      await loadProducts()
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo actualizar la disponibilidad.'))
    }
  }


  async function submitSearch(event) {
    event.preventDefault()
    setNotice('')
    await loadProducts(query)
  }

  return (
    <main>

      <section className="catalog-content" aria-labelledby="catalog-title">
        <div className="catalog-heading">
          <div>
            <div className="eyebrow"><span /> CU03 · CATÁLOGO</div>
            <h1 id="catalog-title">Productos</h1>
            <p className="workspace-intro">Mantén la información de los libros y artículos culturales del catálogo corporativo.</p>
          </div>
          <span className="catalog-count">{products.length} productos</span>
        </div>

        {notice && <div className="alert alert-success catalog-alert" role="status">{notice}</div>}
        {error && <div className="alert alert-danger catalog-alert" role="alert">{error}</div>}

        <section className="catalog-panel" aria-labelledby="product-list-title">
          <div className="catalog-toolbar">
            <div>
              <p className="panel-kicker">01 / CATÁLOGO CRISOL</p>
              <h2 id="product-list-title">Listado de productos</h2>
            </div>
            <form className="catalog-search" onSubmit={submitSearch} role="search">
              <label className="visually-hidden" htmlFor="catalog-search">Buscar por código o título</label>
              <input id="catalog-search" className="form-control" value={query} maxLength={200}
                placeholder="Buscar por código o título" onChange={(event) => setQuery(event.target.value)} />
              <button className="btn catalog-outline-button" type="submit" disabled={loading}>Buscar</button>
            </form>
          </div>

          {loading ? <p className="catalog-loading" role="status">Cargando productos…</p> : (
            <div className="table-responsive">
              <table className="table catalog-table align-middle">
                <thead><tr><th>Producto</th><th>Código</th><th>Categoría</th><th>Precio referencial</th><th>Disponibilidad</th><th>Acciones</th></tr></thead>
                <tbody>
                  {products.map((product) => (
                    <tr key={product.idProducto}>
                      <td><strong>{product.titulo}</strong>{product.descripcion && <small>{product.descripcion}</small>}</td>
                      <td>{product.codigo}</td>
                      <td>{product.categoria}</td>
                      <td>{currency.format(Number(product.precioReferencial))}</td>
                      <td><Availability available={product.disponible} /></td>
                      <td className="catalog-actions">
                        <button className="btn catalog-action" type="button" onClick={() => editProduct(product)}>Editar</button>
                        <button className="btn catalog-action" type="button" onClick={() => changeAvailability(product)}>
                          {product.disponible ? 'Marcar no disponible' : 'Marcar disponible'}
                        </button>
                      </td>
                    </tr>
                  ))}
                  {products.length === 0 && (
                    <tr>
                      <td colSpan="6" className="empty-row">
                        <span>{query ? 'No se encontraron productos para esa búsqueda.' : 'El catálogo aún no tiene productos.'}</span>
                        {query && (
                          <button
                            className="btn admin-secondary-button"
                            type="button"
                            onClick={() => { setQuery(''); loadProducts('') }}
                          >
                            Limpiar búsqueda
                          </button>
                        )}
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="catalog-panel catalog-form-panel" aria-labelledby="product-form-title">
          <p className="panel-kicker">02 / MANTENIMIENTO</p>
          <h2 id="product-form-title">{editingId === null ? 'Registrar producto' : 'Editar producto'}</h2>
          <form onSubmit={saveProduct}>
            <div className="catalog-form-grid">
              <label>Código
                <input className="form-control" required maxLength={20} value={productForm.codigo}
                  onChange={(event) => setProductForm({ ...productForm, codigo: event.target.value })} />
              </label>
              <label>Título
                <input className="form-control" required maxLength={200} value={productForm.titulo}
                  onChange={(event) => setProductForm({ ...productForm, titulo: event.target.value })} />
              </label>
              <label>Categoría
                <input className="form-control" required maxLength={60} value={productForm.categoria}
                  onChange={(event) => setProductForm({ ...productForm, categoria: event.target.value })} />
              </label>
              <label>Precio referencial (S/)
                <input className="form-control" type="number" min="0.01" step="0.01" required
                  value={productForm.precioReferencial}
                  onChange={(event) => setProductForm({ ...productForm, precioReferencial: event.target.value })} />
              </label>
              <label>Disponibilidad
                <select className="form-select" required value={productForm.disponible}
                  onChange={(event) => setProductForm({ ...productForm, disponible: event.target.value })}>
                  <option value="">Selecciona disponibilidad</option>
                  <option value="true">Disponible</option>
                  <option value="false">No disponible</option>
                </select>
              </label>
              <label className="catalog-description">Descripción <span className="field-optional">(opcional)</span>
                <textarea className="form-control" rows="3" maxLength={500} value={productForm.descripcion}
                  onChange={(event) => setProductForm({ ...productForm, descripcion: event.target.value })} />
              </label>
            </div>
            {formError && <p className="form-error" role="alert">{formError}</p>}
            <div className="form-actions">
              <button className="btn admin-primary-button" type="submit"
                disabled={saving || productForm.disponible === ''}>
                {saving ? 'Guardando…' : editingId === null ? 'Registrar producto' : 'Guardar cambios'}
              </button>
              {editingId !== null && <button className="btn admin-secondary-button" type="button" onClick={resetForm}>
                Cancelar edición
              </button>}
            </div>
          </form>
        </section>
      </section>

      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Catálogo administrado por Asesores.</span>
      </footer>
    </main>
  )
}
