// Iconos vectoriales de un solo conjunto: trazo 1.75, 24×24, heredan currentColor.
const SHAPES = {
  menu: <><path d="M3 6h18" /><path d="M3 12h18" /><path d="M3 18h18" /></>,
  close: <><path d="M5 5l14 14" /><path d="M19 5L5 19" /></>,
  arrow: <><path d="M4 12h15" /><path d="M13 6l6 6-6 6" /></>,
  lock: <><rect x="5" y="10" width="14" height="10" rx="1.5" /><path d="M8 10V7a4 4 0 0 1 8 0v3" /></>,
  check: <><path d="M5 12l4.5 4.5L19 7" /></>,
  external: <><path d="M8 16L16 8" /><path d="M9 8h7v7" /></>,
}

export default function Icon({ name, size = 18, className = '' }) {
  return (
    <svg
      className={`ui-icon ${className}`.trim()}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.75"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      {SHAPES[name]}
    </svg>
  )
}
