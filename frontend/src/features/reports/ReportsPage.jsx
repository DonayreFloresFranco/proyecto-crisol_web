import { useEffect, useMemo, useState } from 'react'
import { ApiError } from '../../api/auth.js'
import { reportsApi } from '../../api/reports.js'

const reportOptions = {
  requests: { label: 'Solicitudes', states: ['REGISTRADA', 'EN_EVALUACION', 'EVALUADA', 'INVIABLE', 'COTIZADA', 'CERRADA'] },
  quotes: { label: 'Cotizaciones', states: ['ENVIADA', 'ACEPTADA', 'RECHAZADA', 'CAMBIOS_SOLICITADOS', 'VENCIDA'] },
  orders: { label: 'Pedidos', states: ['GENERADO', 'EN_ATENCION', 'ATENDIDO'] },
}

const today = new Date()
const localDate = (date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
const monthStart = localDate(new Date(today.getFullYear(), today.getMonth(), 1))
const initialFilters = { desde: monthStart, hasta: localDate(today), estado: '' }
const formatMoney = (value) => `S/ ${Number(value || 0).toLocaleString('es-PE', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
const safeError = (error) => error instanceof ApiError ? error.message : 'No se pudo cargar el reporte.'

export default function ReportsPage() {
  const [type, setType] = useState('requests')
  const [filters, setFilters] = useState(initialFilters)
  const [appliedFilters, setAppliedFilters] = useState(initialFilters)
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let active = true
    setLoading(true)
    setError('')
    reportsApi[type](appliedFilters)
      .then((result) => { if (active) setData(result) })
      .catch((requestError) => { if (active) setError(safeError(requestError)) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [type, appliedFilters])

  const maxCount = useMemo(() => Math.max(1, ...(data?.porPeriodo || []).map((point) => point.cantidad)), [data])
  const selectedReport = reportOptions[type]

  function updateFilter(name, value) {
    setFilters((current) => ({ ...current, [name]: value }))
  }

  function applyFilters(event) {
    event.preventDefault()
    if (!filters.desde || !filters.hasta || filters.desde > filters.hasta) {
      setError('Indica un rango de fechas válido.')
      return
    }
    setAppliedFilters({ ...filters })
  }

  return (
    <main>
      <section className="quotes-content" aria-labelledby="reports-title">
        <div className="eyebrow"><span /> CU13 · REPORTES</div>
        <h1 id="reports-title">Reportes</h1>
        <p className="workspace-intro">Consulta la actividad corporativa por período y estado.</p>

        <form className="reports-filters" onSubmit={applyFilters}>
          <label>Tipo de reporte
            <select className="form-select" value={type} onChange={(event) => {
              const nextType = event.target.value
              setType(nextType)
              if (filters.estado && !reportOptions[nextType].states.includes(filters.estado)) {
                setFilters((current) => ({ ...current, estado: '' }))
                setAppliedFilters((current) => ({ ...current, estado: '' }))
              }
            }}>
              {Object.entries(reportOptions).map(([value, option]) => <option key={value} value={value}>{option.label}</option>)}
            </select>
          </label>
          <label>Desde
            <input className="form-control" type="date" required value={filters.desde}
              onChange={(event) => updateFilter('desde', event.target.value)} />
          </label>
          <label>Hasta
            <input className="form-control" type="date" required value={filters.hasta}
              onChange={(event) => updateFilter('hasta', event.target.value)} />
          </label>
          <label>Estado
            <select className="form-select" value={filters.estado} onChange={(event) => updateFilter('estado', event.target.value)}>
              <option value="">Todos los estados</option>
              {selectedReport.states.map((state) => <option key={state} value={state}>{state.replaceAll('_', ' ')}</option>)}
            </select>
          </label>
          <button className="btn admin-primary-button" type="submit" disabled={loading}>Aplicar filtros</button>
        </form>

        {error && <div className="alert alert-danger quote-alert" role="alert">{error}</div>}
        {loading && <p className="quote-loading" role="status">Cargando reporte…</p>}
        {!loading && !error && data && (
          <>
            <div className="reports-kpis" aria-label="Indicadores principales">
              <div><span>Total de {selectedReport.label.toLowerCase()}</span><strong>{data.total}</strong></div>
              {type === 'quotes' && <>
                <div><span>Subtotal ofertado</span><strong>{formatMoney(data.subtotalOfertado)}</strong></div>
                <div><span>IGV ofertado</span><strong>{formatMoney(data.igvOfertado)}</strong></div>
                <div><span>Total ofertado</span><strong>{formatMoney(data.totalOfertado)}</strong></div>
              </>}
              {type === 'orders' && <div><span>Monto total</span><strong>{formatMoney(data.montoTotal)}</strong></div>}
            </div>

            {data.total === 0 && <p className="quote-empty" role="status">No hay resultados para el período y los filtros seleccionados.</p>}
            <div className="reports-tables">
              <section aria-labelledby="reports-state-title">
                <h2 id="reports-state-title">Cantidad por estado</h2>
                <div className="table-responsive">
                  <table className="table reports-table">
                    <thead><tr><th>Estado</th><th>Cantidad</th></tr></thead>
                    <tbody>{data.porEstado.map((row) => <tr key={row.estado}>
                      <th scope="row">{row.estado.replaceAll('_', ' ')}</th><td>{row.cantidad}</td>
                    </tr>)}</tbody>
                  </table>
                </div>
              </section>
              <section aria-labelledby="reports-period-title">
                <h2 id="reports-period-title">Evolución diaria</h2>
                {data.porPeriodo.length === 0
                  ? <p className="quote-empty">No hay registros por período.</p>
                  : <>
                    <div className="reports-bars" role="img" aria-label={`Cantidad diaria de ${selectedReport.label.toLowerCase()}`}>
                      {data.porPeriodo.map((point) => (
                        <div className="reports-bar-item" key={point.fecha} title={`${point.fecha}: ${point.cantidad}`}>
                          <span className="reports-bar-value">{point.cantidad}</span>
                          <span className="reports-bar" style={{ height: `${Math.max(4, point.cantidad / maxCount * 100)}%` }} />
                          <time dateTime={point.fecha}>{point.fecha.slice(5)}</time>
                        </div>
                      ))}
                    </div>
                    <div className="table-responsive">
                      <table className="table reports-table">
                        <thead><tr><th>Fecha</th><th>Cantidad</th>{type !== 'requests' && <th>Monto total</th>}</tr></thead>
                        <tbody>{data.porPeriodo.map((row) => <tr key={row.fecha}>
                          <th scope="row">{row.fecha}</th><td>{row.cantidad}</td>
                          {type !== 'requests' && <td>{formatMoney(row.montoTotal)}</td>}
                        </tr>)}</tbody>
                      </table>
                    </div>
                  </>}
              </section>
            </div>
          </>
        )}
      </section>
      <footer className="page-footer workspace-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Datos agregados en el servidor según las fechas registradas.</span>
      </footer>
    </main>
  )
}
