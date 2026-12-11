export class HealthRequestError extends Error {
  constructor(status, health = null) {
    super('No fue posible confirmar la conexión de todos los servicios.')
    this.name = 'HealthRequestError'
    this.status = status
    this.health = health
  }
}

export async function fetchHealth() {
  let response
  try {
    response = await fetch('/api/v1/health', {
      headers: { Accept: 'application/json' },
    })
  } catch {
    throw new HealthRequestError(null)
  }

  let health = null
  try {
    health = await response.json()
  } catch {
    // Keep an empty, generic result if the server response is not JSON.
  }

  if (!response.ok) {
    throw new HealthRequestError(response.status, health)
  }

  return health
}
