import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { requestsApi } from '../../api/requests.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import { ApiError } from '../../api/auth.js'

function safeErrorMessage(error, fallback) {
  return error instanceof ApiError ? error.message : fallback
}

export default function AdvisorRequestsPage() {
  const { user } = useAuth()
  const [requests, setRequests] = useState([])
  const [selected, setSelected] = useState(null)
  const [loadingList, setLoadingList] = useState(true)
  const [loadingDetail, setLoadingDetail] = useState(false)
  const [working, setWorking] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [motivo, setMotivo] = useState('')
  const [observacion, setObservacion] = useState('')

  const loadRequests = useCallback(async () => {
    setLoadingList(true)
    setError('')
    try {
      setRequests(await requestsApi.listPending())
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudieron cargar las solicitudes.'))
    } finally {
      setLoadingList(false)
    }
  }, [])

  useEffect(() => {
    loadRequests()
  }, [loadRequests])

  async function openRequest(id) {
    setLoadingDetail(true)
    setSelected(null)
    setError('')
    setNotice('')
    try {
      setSelected(await requestsApi.get(id))
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo abrir la solicitud.'))
    } finally {
      setLoadingDetail(false)
    }
  }

  async function startEvaluation() {
    if (!selected || working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      setSelected(await requestsApi.startEvaluation(selected.idSolicitud))
      setNotice('La solicitud pasó a EN_EVALUACION.')
      await loadRequests()
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo iniciar la evaluación.'))
    } finally {
      setWorking(false)
    }
  }

  async function evaluate(viable) {
    if (!selected || working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      const body = { viable, motivo: viable ? null : motivo.trim() }
      const updated = await requestsApi.evaluate(selected.idSolicitud, body)
      setSelected(updated)
      setMotivo('')
      setNotice(viable ? 'La solicitud quedó EVALUADA.' : 'La solicitud quedó INVIABLE.')
      await loadRequests()
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo registrar la evaluación.'))
    } finally {
      setWorking(false)
    }
  }

  async function addObservation(event) {
    event.preventDefault()
    if (!selected || working) return
    setWorking(true)
    setError('')
    setNotice('')
    try {
      setSelected(await requestsApi.addObservation(selected.idSolicitud, observacion.trim()))
      setObservacion('')
      setNotice('La observación quedó registrada; el estado continúa EN_EVALUACION.')
    } catch (requestError) {
      setError(safeErrorMessage(requestError, 'No se pudo registrar la observación.'))
    } finally {
      setWorking(false)
    }
  }


  return (
    <main>

      <section className="requests-content" aria-labelledby="requests-title">
        <div className="eyebrow"><span /> CU06 · EVALUACIÓN</div>
        <h1 id="requests-title">Solicitudes recibidas</h1>
        <p className="workspace-intro">Revisa las solicitudes registradas y actualiza su evaluación según CU06.</p>
        {notice && <div className="alert alert-success request-alert" role="status">{notice}</div>}
        {error && <div className="alert alert-danger request-alert" role="alert">{error}</div>}

        <div className="requests-layout">
          <section className="request-queue" aria-label="Solicitudes pendientes">
            <div className="request-queue-heading">
              <div><p className="panel-kicker">PENDIENTES</p><h2>Cola de solicitudes</h2></div>
              <button className="btn catalog-outline-button" type="button" onClick={loadRequests} disabled={loadingList}>
                Actualizar
              </button>
            </div>
            {loadingList ? <p className="request-loading" role="status">Cargando solicitudes…</p> : (
              <div className="request-queue-list">
                {requests.map((request) => (
                  <button className={`request-queue-item ${selected?.idSolicitud === request.idSolicitud ? 'selected' : ''}`}
                    key={request.idSolicitud} type="button" onClick={() => openRequest(request.idSolicitud)}>
                    <span className="queue-item-top"><strong>{request.codigo}</strong><span className={`request-state state-${request.estado.toLowerCase()}`}>{request.estado}</span></span>
                    <span className="queue-company">{request.razonSocial}</span>
                    <span className="queue-date">{new Date(request.fechaRegistro).toLocaleDateString('es-PE')}</span>
                  </button>
                ))}
                {requests.length === 0 && <p className="request-empty">No hay solicitudes pendientes de evaluación.</p>}
              </div>
            )}
          </section>

          <section className="request-detail-panel" aria-label="Detalle de solicitud" aria-live="polite">
            {loadingDetail && <p className="request-loading" role="status">Abriendo solicitud…</p>}
            {!loadingDetail && !selected && <div className="request-detail-empty">Selecciona una solicitud para revisar su detalle.</div>}
            {selected && !loadingDetail && (
              <>
                <div className="request-detail-heading">
                  <div><p className="panel-kicker">DETALLE DE SOLICITUD</p><h2>{selected.codigo}</h2></div>
                  <span className={`request-state state-${selected.estado.toLowerCase()}`}>{selected.estado}</span>
                </div>
                <div className="request-facts">
                  <div><span>Empresa</span><strong>{selected.razonSocial}</strong></div>
                  <div><span>RUC</span><strong>{selected.ruc}</strong></div>
                  <div><span>Registrada</span><strong>{new Date(selected.fechaRegistro).toLocaleString('es-PE')}</strong></div>
                  <div><span>Plazo requerido</span><strong>{selected.plazoRequerido}</strong></div>
                  <div><span>Registrada por</span><strong>{selected.nombreRegistrador}</strong></div>
                </div>

                <h3 className="request-subtitle">Productos</h3>
                <div className="request-product-list">
                  {selected.productos.map((item, index) => (
                    <div className="request-product-item" key={`${item.idProducto}-${index}`}>
                      <div><strong>{item.titulo}</strong><small>{item.codigo} · {item.categoria}</small></div>
                      <span>Cantidad: {item.cantidad}</span>
                      <span className={item.disponible ? 'text-success-emphasis' : 'text-secondary'}>
                        {item.disponible ? 'Disponible' : 'No disponible actualmente'}
                      </span>
                    </div>
                  ))}
                </div>
                <div className="request-observations"><strong>Observaciones</strong><p>{selected.observaciones || 'Sin observaciones.'}</p></div>

                {selected.estado === 'REGISTRADA' && (
                  <button className="btn admin-primary-button" type="button" onClick={startEvaluation} disabled={working}>
                    {working ? 'Iniciando…' : 'Iniciar evaluación'}
                  </button>
                )}

                {selected.estado === 'EN_EVALUACION' && (
                  <div className="evaluation-actions">
                    <h3 className="request-subtitle">Resultado de evaluación</h3>
                    <button className="btn admin-primary-button" type="button" onClick={() => evaluate(true)} disabled={working}>
                      Marcar viable
                    </button>
                    <form className="non-viable-form" onSubmit={(event) => { event.preventDefault(); evaluate(false) }}>
                      <label>Motivo de no viabilidad
                        <textarea className="form-control" rows="2" maxLength={500} required value={motivo}
                          onChange={(event) => setMotivo(event.target.value)} disabled={working} />
                      </label>
                      <button className="btn btn-outline-danger" type="submit" disabled={working || !motivo.trim()}>
                        Marcar no viable
                      </button>
                    </form>

                    <form className="advisor-observation-form" onSubmit={addObservation}>
                      <label>Observación si falta información
                        <textarea className="form-control" rows="2" maxLength={500} required value={observacion}
                          onChange={(event) => setObservacion(event.target.value)} disabled={working} />
                      </label>
                      <button className="btn admin-secondary-button" type="submit" disabled={working || !observacion.trim()}>
                        Registrar observación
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
        <span>Los cambios de estado se registran con responsable y fecha.</span>
      </footer>
    </main>
  )
}
