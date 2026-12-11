// Recurso gráfico propio: lomos editoriales con los procesos B2B.
// No reproduce portadas reales ni modifica el logotipo oficial.
const SPINES = [
  { label: 'CATÁLOGO', tone: 'navy', w: 52, h: 226 },
  { label: 'SOLICITUDES', tone: 'yellow', w: 66, h: 258 },
  { label: 'COTIZACIONES', tone: 'blue', w: 58, h: 240 },
  { label: 'PEDIDOS', tone: 'cream', w: 48, h: 214 },
]

export default function BookSpines({ compact = false }) {
  return (
    <div className={`book-spines ${compact ? 'book-spines--compact' : ''}`} aria-hidden="true">
      {SPINES.map((spine) => (
        <span
          key={spine.label}
          className={`book-spine book-spine--${spine.tone}`}
          style={{ '--spine-w': `${spine.w}px`, '--spine-h': `${spine.h}px` }}
        >
          <span className="book-spine__label">{spine.label}</span>
          <span className="book-spine__foot" />
        </span>
      ))}
    </div>
  )
}
