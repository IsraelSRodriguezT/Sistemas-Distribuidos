#!/usr/bin/env node
/**
 * Demostración de los escenarios BFT del proyecto.
 *
 * Uso:
 *   node scripts/bft/demo.mjs
 *   BFT_BASE_URL=http://localhost:8080 node scripts/bft/demo.mjs
 *
 * Requiere que el sistema esté levantado con `docker compose up -d` y que el
 * gateway esté en el puerto 8080.
 */

const BASE = process.env.BFT_BASE_URL || 'http://localhost:8080'

async function solicitar(ruta, opciones = {}) {
  const respuesta = await fetch(`${BASE}${ruta}`, {
    headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
    ...opciones,
  })
  if (!respuesta.ok) {
    const cuerpo = await respuesta.text()
    throw new Error(`${ruta} -> HTTP ${respuesta.status}: ${cuerpo}`)
  }
  return respuesta.json()
}

const estado = () => solicitar('/bft/estado')
const configurar = (nodo, configuracion) =>
  solicitar(`/bft/nodos/${nodo}/config`, {
    method: 'POST',
    body: JSON.stringify(configuracion),
  })

async function ejecutarRonda(descripcion) {
  return solicitar('/bft/rondas', {
    method: 'POST',
    body: JSON.stringify({ descripcion }),
  })
}

function imprimirRonda(etiqueta, ronda) {
  console.log(`\n=== ${etiqueta} ===`)
  console.log(`Ronda #${ronda.numero} | coordinador N${ronda.coordinadorId}`)
  console.log(
    `N=${ronda.totalNodos} f=${ronda.f} quorum=${ronda.quorumRequerido} ` +
      `seguridad=${ronda.seguridadValida ? 'OK' : 'VIOLADA'}`,
  )
  console.log(
    `declarados=${ronda.bizantinosDeclarados} inconsistencias=${ronda.inconsistencias} ` +
      `ausentes=${ronda.ausentes}`,
  )
  console.log(
    `aprobaciones=${ronda.aprobaciones} rechazos=${ronda.rechazos} -> ${ronda.estado}`,
  )
}

async function limpiar() {
  const actual = await estado()
  for (const nodo of actual.nodos) {
    await configurar(nodo.id, { bizantino: false, caido: false })
  }
}

async function escenario(titulo, preparar, etiqueta) {
  await limpiar()
  await preparar()
  const antes = await estado()
  console.log(
    `\nEscenario: ${titulo} | nodos vivos=${antes.nodosVivos}/${antes.totalNodos} ` +
      `f=${antes.f} seguridad=${antes.seguridadValida ? 'OK' : 'VIOLADA'}`,
  )
  const ronda = await ejecutarRonda(titulo)
  imprimirRonda(etiqueta, ronda)
  return ronda
}

async function main() {
  console.log(`Gateway BFT: ${BASE}`)
  const inicial = await estado()
  console.log(
    `Coordinador inicial: N${inicial.coordinadorId} | nodos=${inicial.totalNodos}`,
  )

  const escenarios = [
    ['0 nodos bizantinos', async () => {}, 'APROBADA esperada'],
    [
      '1 nodo bizantino (N2)',
      async () => {
        await configurar(2, { bizantino: true })
      },
      'APROBADA con 1 inconsistencia',
    ],
    [
      '2 nodos bizantinos (N2 y N3)',
      async () => {
        await configurar(2, { bizantino: true })
        await configurar(3, { bizantino: true })
      },
      'SIN_CONSENSO: 4 < 3·2+1',
    ],
  ]

  for (const [titulo, preparar, etiqueta] of escenarios) {
    await escenario(titulo, preparar, etiqueta)
  }

  await limpiar()
  console.log('\nClúster restaurado: todos los nodos honestos y activos.')
}

main().catch((error) => {
  console.error(error.message)
  process.exitCode = 1
})
