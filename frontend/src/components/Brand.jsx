// El logotipo oficial se muestra siempre en sus colores originales, sin filtros
// ni recomposiciones. width/height reservan espacio y evitan desplazamientos.
export default function Brand({ compact = false }) {
  return (
    <span className={`crisol-brand ${compact ? 'crisol-brand--compact' : ''}`}>
      <img
        src="/logo_crisol_blue.png"
        alt="Librerías Crisol"
        width="399"
        height="76"
        className="crisol-brand__logo"
      />
      {!compact && <span className="crisol-brand__divider" aria-hidden="true" />}
      {!compact && <span className="crisol-brand__product">empresas</span>}
    </span>
  )
}
