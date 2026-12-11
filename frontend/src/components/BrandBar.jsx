import { NavLink } from 'react-router-dom'
import Brand from './Brand.jsx'
import Icon from './Icon.jsx'

// Cabecera amarilla de marca, compartida por acceso y área autenticada.
export default function BrandBar({ homeTo = '/', right, onMenuClick, menuOpen = false, showMenu = false, variant = 'default' }) {
  if (variant === 'stitch') {
    return (
      <header className="st-header">
        <div className="st-header__inner">
          <div className="st-header__left">
            <NavLink to={homeTo} className="st-logo" aria-label="Crisol Empresas, inicio">
              <Brand />
            </NavLink>
          </div>
          {right}
        </div>
      </header>
    )
  }

  return (
    <header className="brand-bar">
      <div className="brand-bar__inner">
        <NavLink to={homeTo} className="brand-bar__home" aria-label="Crisol Empresas, inicio">
          <Brand />
        </NavLink>
        <div className="brand-bar__actions">
          {right}
          {showMenu && (
            <button
              className="brand-bar__menu"
              type="button"
              aria-label={menuOpen ? 'Cerrar menú' : 'Abrir menú'}
              aria-expanded={menuOpen}
              onClick={onMenuClick}
            >
              <Icon name={menuOpen ? 'close' : 'menu'} size={22} />
            </button>
          )}
        </div>
      </div>
    </header>
  )
}
