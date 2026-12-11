const BASE = '/bft'

async function solicitar(ruta, opciones = {}) {
  const respuesta = await fetch(`${BASE}${ruta}`, {
    headers: { 'Content-Type': 'application/json' },
    ...opciones,
  })

  if (!respuesta.ok) {
    let mensaje = `Error HTTP ${respuesta.status}`
    try {
      const cuerpo = await respuesta.json()
      mensaje = cuerpo.message || cuerpo.mensaje || mensaje
    } catch {
      // La respuesta de error no era JSON.
    }
    throw new Error(mensaje)
  }

  if (respuesta.status === 204) {
    return null
  }
  return respuesta.json()
}

export function obtenerEstadoBft() {
  return solicitar('/estado')
}

export function listarRondasBft() {
  return solicitar('/rondas')
}

export function obtenerMetricasBft() {
  return solicitar('/metricas')
}

export function ejecutarRondaBft(payload = {}) {
  return solicitar('/rondas', {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export function forzarEleccionBft() {
  return solicitar('/eleccion', { method: 'POST' })
}

export function configurarNodoBft(nodoId, configuracion) {
  return solicitar(`/nodos/${nodoId}/config`, {
    method: 'POST',
    body: JSON.stringify(configuracion),
  })
}
