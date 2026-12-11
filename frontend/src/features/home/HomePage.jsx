import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider.jsx'
import { adminApi } from '../../api/admin.js'

const ROLE_LINKS = {
  ADMINISTRADOR: [
    { to: '/admin/clients', title: 'Clientes y usuarios', detail: 'Registra razones sociales por RUC y habilita cuentas de compra.', icon: 'corporate_fare' },
    { to: '/health', title: 'Estado del sistema', detail: 'Verifica los servicios activos y la integración con la API.', icon: 'dns' },
  ],
  ASESOR: [
    { to: '/catalog', title: 'Catálogo de productos', detail: 'Consultar y mantener los productos corporativos', icon: 'inventory_2' },
    { to: '/requests', title: 'Solicitudes recibidas', detail: 'Revisar y evaluar solicitudes de cotización', icon: 'description' },
    { to: '/quotes', title: 'Cotizaciones', detail: 'Elaborar, enviar y reevaluar propuestas', icon: 'payments' },
    { to: '/reports', title: 'Reportes', detail: 'Consultar solicitudes, cotizaciones y pedidos por período', icon: 'analytics' },
  ],
  RESPONSABLE_PEDIDOS: [
    { to: '/orders', title: 'Pedidos corporativos', detail: 'Generar pedidos y actualizar su atención', icon: 'shopping_cart' },
    { to: '/reports', title: 'Reportes', detail: 'Consultar solicitudes, cotizaciones y pedidos por período', icon: 'analytics' },
  ],
  CLIENTE: [
    { to: '/requests/new', title: 'Nueva solicitud', detail: 'Solicitar una cotización para tu empresa', icon: 'request_quote' },
    { to: '/quotes/mine', title: 'Mis cotizaciones', detail: 'Revisar propuestas y responderlas', icon: 'payments' },
    { to: '/orders/mine', title: 'Mis pedidos', detail: 'Consultar el estado de tus pedidos', icon: 'shopping_cart' },
  ],
}

export default function HomePage() {
  const { user } = useAuth()
  const isAdmin = user?.rol === 'ADMINISTRADOR'
  const [counts, setCounts] = useState(null)
  const links = ROLE_LINKS[user?.rol] || []

  useEffect(() => {
    if (!isAdmin) return undefined
    let active = true
    Promise.all([adminApi.listClients(), adminApi.listUsers()])
      .then(([clients, users]) => {
        if (active) setCounts({ clients: clients.length, users: users.length })
      })
      .catch(() => {})
    return () => { active = false }
  }, [isAdmin])

  return (
    <main className="home-page">
      <section className="home-intro" aria-labelledby="home-title">
        <div className="home-intro__copy">
          <p className="home-intro__kicker">ESPACIO DE TRABAJO · CRISOL EMPRESAS</p>
          <h1 id="home-title">Hola, {user?.nombreCompleto?.split(' ')[0]}.</h1>
          <p>
            {isAdmin
              ? 'Supervisa empresas registradas, cuentas habilitadas y operaciones corporativas de Librerías Crisol.'
              : 'Solicitudes, cotizaciones y pedidos en un solo lugar, con la mirada editorial de Librerías Crisol.'}
          </p>
        </div>
      </section>

      {isAdmin && (
        <section className="home-kpis" aria-label="Indicadores de administración">
          <div className="home-kpi">
            <span className="home-kpi__label">Empresas activas</span>
            <span className="home-kpi__value">{counts?.clients ?? '—'}</span>
          </div>
          <div className="home-kpi">
            <span className="home-kpi__label">Usuarios habilitados</span>
            <span className="home-kpi__value">{counts?.users ?? '—'}</span>
          </div>
        </section>
      )}

      <section className="home-tools" aria-label="Accesos según tu rol">
        <header className="home-tools__head">
          <h2>{isAdmin ? 'Procesos de administración' : '¿Qué deseas hacer hoy?'}</h2>
          {isAdmin && (
            <Link className="home-cta" to="/admin/clients">
              <span className="material-symbols-outlined" aria-hidden="true">add_business</span>
              <span>Registrar empresa</span>
            </Link>
          )}
        </header>
        <div className="home-process-list">
          {links.map((link) => (
            <Link className="home-process" key={link.to} to={link.to}>
              <span className="home-process__main">
                <span className="home-process__icon">
                  <span className="material-symbols-outlined" aria-hidden="true">{link.icon}</span>
                </span>
                <span>
                  <h3>{link.title}</h3>
                  <p>{link.detail}</p>
                </span>
              </span>
              <span className="material-symbols-outlined" aria-hidden="true">chevron_right</span>
            </Link>
          ))}
        </div>
      </section>
    </main>
  )
}
