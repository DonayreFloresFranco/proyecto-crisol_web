import { useMemo, useState } from 'react'
import { NavLink, useLocation, useNavigate } from 'react-router-dom'
import { ApiError } from '../../api/auth.js'
import { useAuth } from '../auth/AuthProvider.jsx'
import BrandBar from '../../components/BrandBar.jsx'

const NAV_BY_ROLE = {
  ADMINISTRADOR: [
    { to: '/', label: 'Resumen', hint: 'Inicio' },
    { to: '/admin/clients', label: 'Clientes y usuarios', hint: 'CU02' },
  ],
  ASESOR: [
    { to: '/', label: 'Resumen', hint: 'Inicio' },
    { to: '/catalog', label: 'Catálogo de productos', hint: 'CU03' },
    { to: '/requests', label: 'Solicitudes recibidas', hint: 'CU06' },
    { to: '/quotes', label: 'Cotizaciones', hint: 'CU07' },
    { to: '/reports', label: 'Reportes', hint: 'CU13' },
  ],
  RESPONSABLE_PEDIDOS: [
    { to: '/', label: 'Resumen', hint: 'Inicio' },
    { to: '/orders', label: 'Pedidos corporativos', hint: 'CU10' },
    { to: '/reports', label: 'Reportes', hint: 'CU13' },
  ],
  CLIENTE: [
    { to: '/', label: 'Resumen', hint: 'Inicio' },
    { to: '/requests/new', label: 'Nueva solicitud', hint: 'CU04' },
    { to: '/requests/mine', label: 'Mis solicitudes', hint: 'CU05' },
    { to: '/quotes/mine', label: 'Mis cotizaciones', hint: 'CU08' },
    { to: '/orders/mine', label: 'Mis pedidos', hint: 'Fase 5' },
  ],
}

const SECTION_TITLES = {
  '/': 'Resumen',
  '/admin/clients': 'Clientes y usuarios',
  '/catalog': 'Catálogo de productos',
  '/requests': 'Solicitudes recibidas',
  '/requests/new': 'Nueva solicitud',
  '/requests/mine': 'Mis solicitudes',
  '/quotes': 'Cotizaciones',
  '/quotes/mine': 'Mis cotizaciones',
  '/orders': 'Pedidos corporativos',
  '/orders/mine': 'Mis pedidos',
  '/reports': 'Reportes',
  '/health': 'Estado del sistema',
}

function navItemsFor(role) {
  const items = NAV_BY_ROLE[role] || [{ to: '/', label: 'Resumen', hint: 'Inicio' }]
  return [...items, { to: '/health', label: 'Estado del sistema', hint: 'API' }]
}

function roleLabel(role) {
  return (role || '').replace(/_/g, ' ')
}

const NAV_ICONS = {
  '/': 'dashboard',
  '/admin/clients': 'corporate_fare',
  '/catalog': 'inventory_2',
  '/requests': 'description',
  '/requests/new': 'request_quote',
  '/requests/mine': 'description',
  '/quotes': 'payments',
  '/quotes/mine': 'payments',
  '/orders': 'shopping_cart',
  '/orders/mine': 'shopping_cart',
  '/reports': 'analytics',
  '/health': 'dns',
}

export default function AppShell({ children }) {
  const { user, logout } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const [menuOpen, setMenuOpen] = useState(false)
  const [signingOut, setSigningOut] = useState(false)
  const [error, setError] = useState('')

  const items = useMemo(() => navItemsFor(user?.rol), [user?.rol])
  const sectionTitle = SECTION_TITLES[location.pathname] || 'Crisol Empresas'

  async function handleLogout() {
    if (signingOut) return
    setSigningOut(true)
    setError('')
    try {
      await logout()
      navigate('/login', { replace: true })
    } catch (requestError) {
      setError(requestError instanceof ApiError
        ? requestError.message
        : 'No se pudo cerrar la sesión. Inténtalo nuevamente.')
    } finally {
      setSigningOut(false)
    }
  }

  const account = (
    <div className="account-cluster">
      <span className="account-cluster__role">{roleLabel(user?.rol)}</span>
      <span className="account-cluster__identity">
        <strong>{user?.nombreCompleto}</strong>
        <small>{user?.correo}</small>
      </span>
      <button className="account-cluster__logout" type="button" onClick={handleLogout} disabled={signingOut}>
        {signingOut ? 'Saliendo…' : 'Cerrar sesión'}
      </button>
    </div>
  )

  return (
    <div className={`crisol-app stitch-scope ${menuOpen ? 'crisol-app--menu-open' : ''}`}>
      <a className="skip-link" href="#contenido-principal">Saltar al contenido principal</a>

      <BrandBar
        right={account}
        showMenu
        menuOpen={menuOpen}
        onMenuClick={() => setMenuOpen((open) => !open)}
      />

      <button
        className="nav-scrim"
        type="button"
        aria-label="Cerrar menú"
        onClick={() => setMenuOpen(false)}
      />

      <nav className={`main-nav ${menuOpen ? 'main-nav--open' : ''}`} aria-label="Navegación principal">
        <div className="main-nav__inner">
          <span className="main-nav__caption">PLATAFORMA B2B</span>
          <div className="main-nav__links">
            {items.map((item) => (
              <NavLink
                key={item.to}
                to={item.to}
                end
                className={({ isActive }) => `app-nav-link ${isActive ? 'app-nav-link--active' : ''}`}
                onClick={() => setMenuOpen(false)}
              >
                <span className="material-symbols-outlined" aria-hidden="true">{NAV_ICONS[item.to] || 'chevron_right'}</span>
                <span className="app-nav-link__label">{item.label}</span>
              </NavLink>
            ))}
          </div>
          <span className="main-nav__section">{sectionTitle}</span>
        </div>
      </nav>

      {error && <div className="app-topbar-error" role="alert">{error}</div>}
      <div className="app-page" id="contenido-principal" tabIndex={-1}>{children}</div>
    </div>
  )
}
