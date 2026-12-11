import { useCallback, useEffect, useState } from 'react'
import { adminApi } from '../../api/admin.js'

const EMPTY_CLIENT = {
  ruc: '',
  razonSocial: '',
  sector: '',
  correoContacto: '',
  telefono: '',
  direccion: '',
}

const OFFICIAL_ROLES = ['ADMINISTRADOR', 'ASESOR', 'RESPONSABLE_PEDIDOS', 'CLIENTE']

function Status({ status }) {
  return (
    <span className={`sa-state ${status === 'ACTIVO' ? 'sa-state--active' : 'sa-state--inactive'}`}>
      {status === 'ACTIVO' ? 'Activa' : 'Inactiva'}
    </span>
  )
}

export default function ClientManagementPage() {
  const [clients, setClients] = useState([])
  const [users, setUsers] = useState([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [companyError, setCompanyError] = useState('')
  const [userError, setUserError] = useState('')
  const [notice, setNotice] = useState('')
  const [clientForm, setClientForm] = useState(EMPTY_CLIENT)
  const [editingClientId, setEditingClientId] = useState(null)
  const [savingClient, setSavingClient] = useState(false)
  const [userForm, setUserForm] = useState({ nombreCompleto: '', correo: '', rol: 'CLIENTE', idCliente: '' })
  const [savingUser, setSavingUser] = useState(false)
  const [editingUserId, setEditingUserId] = useState(null)
  const [issuedPassword, setIssuedPassword] = useState('')
  const [clientQuery, setClientQuery] = useState('')
  const [userQuery, setUserQuery] = useState('')
  const [activeTab, setActiveTab] = useState('empresas')

  const reload = useCallback(async () => {
    setLoading(true)
    setLoadError('')
    try {
      const [clientList, userList] = await Promise.all([adminApi.listClients(), adminApi.listUsers()])
      setClients(clientList)
      setUsers(userList)
    } catch (error) {
      setLoadError(error.message || 'No se pudieron cargar los datos de administración.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    reload()
  }, [reload])

  function editClient(client) {
    setEditingClientId(client.idCliente)
    setClientForm({
      ruc: client.ruc,
      razonSocial: client.razonSocial,
      sector: client.sector,
      correoContacto: client.correoContacto,
      telefono: client.telefono || '',
      direccion: client.direccion || '',
    })
    setCompanyError('')
    setNotice('')
  }

  async function saveClient(event) {
    event.preventDefault()
    if (savingClient) return
    setSavingClient(true)
    setCompanyError('')
    setNotice('')
    try {
      if (editingClientId === null) {
        await adminApi.createClient(clientForm)
        setNotice('La empresa quedó registrada.')
      } else {
        await adminApi.updateClient(editingClientId, clientForm)
        setNotice('Los datos de la empresa quedaron actualizados.')
      }
      setEditingClientId(null)
      setClientForm(EMPTY_CLIENT)
      await reload()
    } catch (error) {
      setCompanyError(error.message || 'No se pudo guardar la empresa.')
    } finally {
      setSavingClient(false)
    }
  }

  async function deactivateClient(client) {
    if (!window.confirm(`¿Desactivar a ${client.razonSocial}?`)) return
    setCompanyError('')
    setNotice('')
    try {
      await adminApi.deactivateClient(client.idCliente)
      setNotice('La empresa quedó desactivada. Sus datos se conservaron.')
      await reload()
    } catch (error) {
      setCompanyError(error.message || 'No se pudo desactivar la empresa.')
    }
  }

  async function createUser(event) {
    event.preventDefault()
    if (savingUser) return
    setSavingUser(true)
    setUserError('')
    setIssuedPassword('')
    setNotice('')
    try {
      const payload = {
        nombreCompleto: userForm.nombreCompleto,
        correo: userForm.correo,
        rol: userForm.rol,
        idCliente: userForm.rol === 'CLIENTE' ? Number(userForm.idCliente) : null,
      }
      const result = await adminApi.createUser(payload)
      setIssuedPassword(result.contrasenaTemporal)
      setUserForm({ nombreCompleto: '', correo: '', rol: 'CLIENTE', idCliente: '' })
      setNotice(`Se creó la cuenta de ${result.usuario.nombreCompleto}. La contraseña temporal se muestra una sola vez.`)
      await reload()
    } catch (error) {
      setUserError(error.message || 'No se pudo crear el usuario.')
    } finally {
      setSavingUser(false)
    }
  }

  function editUser(account) {
    setEditingUserId(account.idUsuario)
    setUserForm({
      nombreCompleto: account.nombreCompleto,
      correo: account.correo,
      rol: account.rol,
      idCliente: account.idCliente ? String(account.idCliente) : '',
    })
    setIssuedPassword('')
    setUserError('')
    setNotice('')
  }

  async function saveUser(event) {
    event.preventDefault()
    if (savingUser) return
    setSavingUser(true)
    setUserError('')
    setNotice('')
    try {
      const payload = {
        nombreCompleto: userForm.nombreCompleto,
        correo: userForm.correo,
        rol: userForm.rol,
        idCliente: userForm.rol === 'CLIENTE' ? Number(userForm.idCliente) : null,
      }
      const updated = await adminApi.updateUser(editingUserId, payload)
      setNotice(`Se actualizaron los datos de ${updated.nombreCompleto}.`)
      setEditingUserId(null)
      setUserForm({ nombreCompleto: '', correo: '', rol: 'CLIENTE', idCliente: '' })
      await reload()
    } catch (error) {
      setUserError(error.message || 'No se pudo actualizar el usuario.')
    } finally {
      setSavingUser(false)
    }
  }

  async function deactivateUser(account) {
    if (!window.confirm(`¿Desactivar la cuenta de ${account.nombreCompleto}?`)) return
    setUserError('')
    setNotice('')
    try {
      await adminApi.deactivateUser(account.idUsuario)
      setNotice('La cuenta quedó desactivada. No se eliminó información histórica.')
      await reload()
    } catch (error) {
      setUserError(error.message || 'No se pudo desactivar la cuenta.')
    }
  }

  const clientFilter = clientQuery.trim().toLowerCase()
  const visibleClients = clients.filter((client) =>
    `${client.ruc} ${client.razonSocial} ${client.sector}`.toLowerCase().includes(clientFilter))
  const userFilter = userQuery.trim().toLowerCase()
  const visibleUsers = users.filter((account) =>
    `${account.nombreCompleto} ${account.correo} ${account.rol}`.toLowerCase().includes(userFilter))

  return (
    <main className="sa-page">
      <div className="sa-content">
        <header className="sa-page-head">
          <div>
            <span className="sa-page-head__kicker">ADMINISTRACIÓN DE ACCESO · CU02</span>
            <h1 id="admin-title">Clientes y usuarios</h1>
            <p>Registra empresas corporativas y administra las cuentas habilitadas para ingresar a Crisol Empresas.</p>
          </div>
          <div className="sa-tabs" role="tablist" aria-label="Secciones de administración">
            <button className="sa-tab" type="button" role="tab" aria-selected={activeTab === 'empresas'}
              onClick={() => setActiveTab('empresas')}>Empresas ({clients.length})</button>
            <button className="sa-tab" type="button" role="tab" aria-selected={activeTab === 'usuarios'}
              onClick={() => setActiveTab('usuarios')}>Usuarios ({users.length})</button>
          </div>
        </header>

        {notice && <div className="sa-feedback sa-notice" role="status">{notice}</div>}
        {loadError && <div className="sa-feedback sa-error" role="alert">{loadError}</div>}
        {loading && <p className="form-hint" role="status">Cargando clientes y usuarios…</p>}

        {activeTab === 'empresas' && (
          <>
            <section className="sa-panel" aria-labelledby="companies-title">
              <div className="sa-panel__head">
                <div>
                  <h2 id="companies-title">Registrar empresa</h2>
                  <p>Completa los datos tributarios y de contacto para habilitar una nueva organización.</p>
                </div>
              </div>
              <form className="sa-form" onSubmit={saveClient}>
                <div className="sa-form-grid">
                  <label className="sa-field">RUC
                    <input className="sa-input" name="ruc" inputMode="numeric" pattern="[0-9]{11}" maxLength={11} required
                      placeholder="Ej. 20100047218"
                      value={clientForm.ruc} onChange={(event) => setClientForm({ ...clientForm, ruc: event.target.value })} />
                  </label>
                  <label className="sa-field">Razón social
                    <input className="sa-input" name="razonSocial" maxLength={150} required
                      placeholder="Ej. Banco de Crédito del Perú"
                      value={clientForm.razonSocial} onChange={(event) => setClientForm({ ...clientForm, razonSocial: event.target.value })} />
                  </label>
                  <label className="sa-field">Sector
                    <input className="sa-input" name="sector" maxLength={80} required placeholder="Ej. Banca y Finanzas"
                      value={clientForm.sector} onChange={(event) => setClientForm({ ...clientForm, sector: event.target.value })} />
                  </label>
                  <label className="sa-field">Correo de contacto
                    <input className="sa-input" name="correoContacto" type="email" maxLength={120} required
                      placeholder="compras@empresa.com.pe"
                      value={clientForm.correoContacto} onChange={(event) => setClientForm({ ...clientForm, correoContacto: event.target.value })} />
                  </label>
                  <label className="sa-field">Teléfono <small>Opcional</small>
                    <input className="sa-input" name="telefono" maxLength={20} placeholder="Ej. (01) 311-9898"
                      value={clientForm.telefono} onChange={(event) => setClientForm({ ...clientForm, telefono: event.target.value })} />
                  </label>
                  <label className="sa-field">Dirección <small>Opcional</small>
                    <input className="sa-input" name="direccion" maxLength={200} placeholder="Av. Rivera Navarrete 451, San Isidro"
                      value={clientForm.direccion} onChange={(event) => setClientForm({ ...clientForm, direccion: event.target.value })} />
                  </label>
                </div>
                {companyError && <p className="form-error" role="alert">{companyError}</p>}
                <div className="sa-form-footer">
                  {editingClientId !== null && (
                    <button className="sa-secondary" type="button"
                      onClick={() => { setEditingClientId(null); setClientForm(EMPTY_CLIENT) }}>Cancelar edición</button>
                  )}
                  <button className="sa-primary" type="submit" disabled={savingClient}>
                    <span className="material-symbols-outlined" aria-hidden="true">add_business</span>
                    <span>{savingClient ? 'Guardando…' : editingClientId === null ? 'Registrar empresa' : 'Guardar cambios'}</span>
                  </button>
                </div>
              </form>
            </section>

            <section className="sa-panel" aria-labelledby="client-table-title">
              <div className="sa-panel__head">
                <div>
                  <h2 id="client-table-title">Clientes corporativos</h2>
                  <p>{clients.length} empresas registradas</p>
                </div>
                <div className="sa-search-wrap">
                  <span className="material-symbols-outlined" aria-hidden="true">search</span>
                  <input className="sa-search" type="search" value={clientQuery}
                    placeholder="Buscar por RUC o razón social" aria-label="Buscar empresas"
                    onChange={(event) => setClientQuery(event.target.value)} />
                </div>
              </div>
              <div className="sa-table-wrap">
                <table className="sa-table">
                  <thead><tr>
                    <th>RUC</th><th>Razón social</th><th>Sector</th><th>Contacto</th><th>Estado</th><th className="sa-actions">Acciones</th>
                  </tr></thead>
                  <tbody>
                    {visibleClients.map((client) => (
                      <tr key={client.idCliente}>
                        <td className="mono">{client.ruc}</td>
                        <td><strong>{client.razonSocial}</strong></td>
                        <td>{client.sector}</td>
                        <td>{client.correoContacto}<small>{client.telefono || 'Sin teléfono'}</small></td>
                        <td><Status status={client.estado} /></td>
                        <td className="sa-actions">
                          <button className="sa-link" type="button" onClick={() => editClient(client)}>Editar</button>
                          {client.estado === 'ACTIVO' && (
                            <button className="sa-link sa-link--danger" type="button" onClick={() => deactivateClient(client)}>Desactivar</button>
                          )}
                        </td>
                      </tr>
                    ))}
                    {!loading && visibleClients.length === 0 && (
                      <tr><td colSpan="6" className="sa-empty">No hay empresas para mostrar.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        )}

        {activeTab === 'usuarios' && (
          <>
            <section className="sa-panel" aria-labelledby="users-title">
              <div className="sa-panel__head">
                <div>
              <h2 id="users-title">{editingUserId === null ? 'Crear usuario' : 'Editar usuario'}</h2>
                  <p>{editingUserId === null
                    ? 'El sistema generará una contraseña temporal que se mostrará una sola vez.'
                    : 'Actualiza los datos y el rol de la cuenta. La contraseña actual se conserva.'}</p>
                </div>
              </div>
              <form className="sa-form" onSubmit={editingUserId === null ? createUser : saveUser}>
                <div className="sa-form-grid">
                  <label className="sa-field">Nombre completo
                    <input className="sa-input" name="nombreCompleto" maxLength={120} required
                      value={userForm.nombreCompleto} onChange={(event) => setUserForm({ ...userForm, nombreCompleto: event.target.value })} />
                  </label>
                  <label className="sa-field">Correo
                    <input className="sa-input" name="correo" type="email" maxLength={120} required
                      value={userForm.correo} onChange={(event) => setUserForm({ ...userForm, correo: event.target.value })} />
                  </label>
                  <label className="sa-field">Rol
                    <select className="sa-select" name="rol" value={userForm.rol}
                      onChange={(event) => setUserForm({ ...userForm, rol: event.target.value, idCliente: '' })}>
                      {OFFICIAL_ROLES.map((role) => <option key={role} value={role}>{role}</option>)}
                    </select>
                  </label>
                  {userForm.rol === 'CLIENTE' && (
                    <label className="sa-field">Empresa
                      <select className="sa-select" name="idCliente" required value={userForm.idCliente}
                        onChange={(event) => setUserForm({ ...userForm, idCliente: event.target.value })}>
                        <option value="">Selecciona una empresa</option>
                        {clients.map((client) => <option key={client.idCliente} value={client.idCliente}>{client.razonSocial} · {client.ruc}</option>)}
                      </select>
                    </label>
                  )}
                </div>
                {userError && <p className="form-error" role="alert">{userError}</p>}
                <div className="sa-form-footer">
                  {editingUserId !== null && (
                    <button className="sa-secondary" type="button" onClick={() => {
                      setEditingUserId(null)
                      setUserForm({ nombreCompleto: '', correo: '', rol: 'CLIENTE', idCliente: '' })
                      setUserError('')
                    }}>Cancelar edición</button>
                  )}
                  <p className="sa-hint">{editingUserId === null
                    ? 'La contraseña temporal se muestra una sola vez para comunicarla manualmente.'
                    : 'La contraseña no se modifica al actualizar la cuenta.'}</p>
                  <button className="sa-primary" type="submit" disabled={savingUser || (userForm.rol === 'CLIENTE' && !userForm.idCliente)}>
                    <span>{savingUser ? 'Guardando…' : editingUserId === null ? 'Crear usuario' : 'Guardar cambios'}</span>
                  </button>
                </div>
                {editingUserId === null && issuedPassword && (
                  <div className="temporary-password" role="status">
                    <strong>Contraseña temporal (visible solo ahora)</strong>
                    <code>{issuedPassword}</code>
                    <span>Comunícala al usuario fuera del sistema. No volverá a mostrarse.</span>
                  </div>
                )}
              </form>
            </section>

            <section className="sa-panel" aria-labelledby="user-table-title">
              <div className="sa-panel__head">
                <div>
                  <h2 id="user-table-title">Usuarios del sistema</h2>
                  <p>{users.length} cuentas registradas</p>
                </div>
                <div className="sa-search-wrap">
                  <span className="material-symbols-outlined" aria-hidden="true">search</span>
                  <input className="sa-search" type="search" value={userQuery}
                    placeholder="Buscar por nombre o correo" aria-label="Buscar usuarios"
                    onChange={(event) => setUserQuery(event.target.value)} />
                </div>
              </div>
              <div className="sa-table-wrap">
                <table className="sa-table">
                  <thead><tr>
                    <th>Usuario</th><th>Correo</th><th>Rol</th><th>Empresa</th><th>Estado</th><th className="sa-actions">Acciones</th>
                  </tr></thead>
                  <tbody>
                    {visibleUsers.map((account) => (
                      <tr key={account.idUsuario}>
                        <td><strong>{account.nombreCompleto}</strong></td>
                        <td>{account.correo}</td>
                        <td>{account.rol}</td>
                        <td>{account.razonSocialCliente || '—'}</td>
                        <td><Status status={account.estado} /></td>
                        <td className="sa-actions">
                          <button className="sa-link" type="button" onClick={() => editUser(account)}>Editar</button>
                          {account.estado === 'ACTIVO' && (
                            <button className="sa-link sa-link--danger" type="button" onClick={() => deactivateUser(account)}>Desactivar</button>
                          )}
                        </td>
                      </tr>
                    ))}
                    {!loading && visibleUsers.length === 0 && (
                      <tr><td colSpan="6" className="sa-empty">No hay usuarios para mostrar.</td></tr>
                    )}
                  </tbody>
                </table>
              </div>
            </section>
          </>
        )}
      </div>

      <footer className="page-footer workspace-footer sa-footer">
        <span>CRISOL EMPRESAS</span>
        <span>Los cambios de acceso se aplican desde el servidor.</span>
      </footer>
    </main>
  )
}
