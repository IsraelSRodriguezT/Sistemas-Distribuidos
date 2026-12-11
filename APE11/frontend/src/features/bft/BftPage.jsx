import { useCallback, useEffect, useState } from 'react'
import {
  configurarNodoBft,
  ejecutarRondaBft,
  forzarEleccionBft,
  listarRondasBft,
  obtenerEstadoBft,
  obtenerMetricasBft,
} from './bftApi'
import './BftPage.css'

const ESTADOS = {
  APROBADA: { texto: 'Aprobada', clase: 'ok' },
  RECHAZADA: { texto: 'Rechazada', clase: 'warning' },
  SIN_CONSENSO: { texto: 'Sin consenso', clase: 'danger' },
}

function formatoFecha(valor) {
  if (!valor) return '—'
  const fecha = new Date(valor)
  if (Number.isNaN(fecha.getTime())) return '—'
  return fecha.toLocaleString()
}

function resumenVotos(ronda) {
  const porOrigen = new Map()
  for (const voto of ronda.votos || []) {
    if (!porOrigen.has(voto.origen)) porOrigen.set(voto.origen, [])
    porOrigen.get(voto.origen).push(voto)
  }

  return [...porOrigen.entries()]
    .map(([origen, votos]) => {
      const conteo = votos.reduce((acumulado, voto) => {
        acumulado[voto.valor] = (acumulado[voto.valor] || 0) + 1
        return acumulado
      }, {})
      const detalle = Object.entries(conteo)
        .map(([valor, cantidad]) => `${cantidad}×${valor}`)
        .join(', ')
      return `N${origen}: ${detalle}`
    })
    .join(' · ')
}

function detalleInconsistencias(ronda) {
  const detalles = (ronda.inconsistenciasDetalle || []).map(
    (inconsistencia) => `N${inconsistencia.nodoOrigen}: ${inconsistencia.detalle}`,
  )
  return detalles.length ? detalles.join('\n') : 'Sin inconsistencias detectadas'
}

function EstadoBadge({ estado }) {
  const configuracion = ESTADOS[estado] || { texto: estado || '—', clase: 'neutral' }
  return <span className={`bft-badge ${configuracion.clase}`}>{configuracion.texto}</span>
}

export default function BftPage() {
  const [estado, setEstado] = useState(null)
  const [rondas, setRondas] = useState([])
  const [metricas, setMetricas] = useState(null)
  const [ultima, setUltima] = useState(null)
  const [cargando, setCargando] = useState(true)
  const [accion, setAccion] = useState(null)
  const [error, setError] = useState(null)
  const [form, setForm] = useState({
    descripcion: '',
    eleccionId: '',
    candidatoId: '',
  })

  const cargar = useCallback(async (silencioso = false) => {
    if (!silencioso) setCargando(true)
    try {
      const [estadoActual, rondasActuales, metricasActuales] = await Promise.all([
        obtenerEstadoBft(),
        listarRondasBft(),
        obtenerMetricasBft(),
      ])
      setEstado(estadoActual)
      setRondas(rondasActuales)
      setMetricas(metricasActuales)
      setError(null)
    } catch (err) {
      setError(err.message)
    } finally {
      if (!silencioso) setCargando(false)
    }
  }, [])

  useEffect(() => {
    let montado = true
    const iniciar = async () => {
      await Promise.resolve()
      if (montado) {
        await cargar()
      }
    }
    iniciar()
    return () => {
      montado = false
    }
  }, [cargar])

  useEffect(() => {
    const intervalo = setInterval(() => cargar(true), 5000)
    return () => clearInterval(intervalo)
  }, [cargar])

  const ejecutarAccion = async (clave, accionFn) => {
    setAccion(clave)
    setError(null)
    try {
      await accionFn()
      await cargar(true)
    } catch (err) {
      setError(err.message)
    } finally {
      setAccion(null)
    }
  }

  const alternarNodo = (nodo, campo) =>
    ejecutarAccion(`${campo}-${nodo.id}`, () =>
      configurarNodoBft(nodo.id, { [campo]: !nodo[campo] }),
    )

  const forzarEleccion = () =>
    ejecutarAccion('eleccion', async () => {
      const nuevoEstado = await forzarEleccionBft()
      setEstado(nuevoEstado)
    })

  const correrRonda = async (evento) => {
    evento.preventDefault()
    await ejecutarAccion('ronda', async () => {
      const payload = {}
      if (form.descripcion.trim()) payload.descripcion = form.descripcion.trim()
      if (form.eleccionId.trim()) payload.eleccionId = form.eleccionId.trim()
      if (form.candidatoId.trim()) payload.candidatoId = form.candidatoId.trim()

      const ronda = await ejecutarRondaBft(payload)
      setUltima(ronda)
    })
  }

  const cambiarCampo = (evento) => {
    const { name, value } = evento.target
    setForm((anterior) => ({ ...anterior, [name]: value }))
  }

  const rondaDestacada = ultima || rondas[0] || null
  const estadoRonda = rondaDestacada ? ESTADOS[rondaDestacada.estado] : null
  const maxVotosNodo = Math.max(
    1,
    ...(metricas?.porNodo || []).map((nodo) => nodo.votos),
  )

  return (
    <div className="bft-page">
      <header className="bft-hero">
        <div>
          <span className="bft-eyebrow">Tolerancia a fallas bizantinas</span>
          <h1>Consenso BFT</h1>
          <p>
            4 réplicas de <code>votacion-service</code> · elección Bully · rondas
            &quot;Aprobar Transacción&quot; con matriz de votos origen → destino.
          </p>
        </div>
        <div className="bft-hero-actions">
          <button
            className="btn btn-outline"
            type="button"
            onClick={() => cargar()}
            disabled={cargando}
          >
            {cargando ? 'Actualizando…' : 'Actualizar'}
          </button>
          <button
            className="btn btn-primary"
            type="button"
            onClick={forzarEleccion}
            disabled={accion === 'eleccion'}
          >
            {accion === 'eleccion' ? 'Eligiendo…' : 'Forzar elección Bully'}
          </button>
        </div>
      </header>

      {error && (
        <div className="bft-alert" role="alert">
          {error}
        </div>
      )}

      <section className="bft-summary">
        <article className="bft-summary-card accent">
          <span>Coordinador activo</span>
          <strong>{estado?.coordinadorId ? `Nodo ${estado.coordinadorId}` : '—'}</strong>
          <small>Bully: mayor identificador vivo</small>
        </article>
        <article className="bft-summary-card">
          <span>Nodos vivos</span>
          <strong>
            {estado ? `${estado.nodosVivos}/${estado.totalNodos}` : '—'}
          </strong>
          <small>{estado?.bizantinosDeclarados ?? 0} bizantino(s) declarado(s)</small>
        </article>
        <article className="bft-summary-card">
          <span>Parámetro f</span>
          <strong>{estado?.f ?? '—'}</strong>
          <small>máx(declarados, inconsistencias, ausentes)</small>
        </article>
        <article
          className={`bft-summary-card ${estado?.seguridadValida ? 'ok' : 'danger'}`}
        >
          <span>Condición de seguridad</span>
          <strong>
            {estado ? `${estado.totalNodos} ≥ 3·${estado.f} + 1` : '—'}
          </strong>
          <small>Quórum requerido: {estado?.quorumRequerido ?? '—'}</small>
        </article>
      </section>

      <section className="bft-card">
        <div className="bft-card-head">
          <div>
            <h2>Réplicas</h2>
            <p>Marca un nodo como bizantino o simula su caída para observar el consenso.</p>
          </div>
          <span className="bft-count">{estado?.nodos?.length ?? 0} nodos</span>
        </div>

        <div className="bft-nodes">
          {(estado?.nodos || []).map((nodo) => {
            const rol = nodo.coordinador
              ? 'Coordinador'
              : nodo.caido
                ? 'Caído'
                : nodo.vivo
                  ? 'Réplica'
                  : 'Ausente'
            const rolClase = nodo.coordinador
              ? 'coordinator'
              : nodo.caido || !nodo.vivo
                ? 'down'
                : 'replica'

            return (
              <article
                key={nodo.id}
                className={`bft-node ${nodo.coordinador ? 'is-coordinator' : ''} ${
                  nodo.caido ? 'is-down' : ''
                }`}
              >
                <header className="bft-node-head">
                  <div>
                    <h3>Nodo {nodo.id}</h3>
                    <span className="bft-node-url">{nodo.url || 'sin URL'}</span>
                  </div>
                  <span className={`bft-role ${rolClase}`}>{rol}</span>
                </header>

                <div className="bft-node-flags">
                  <span className={`bft-flag ${nodo.bizantino ? 'bizantino' : 'honesto'}`}>
                    {nodo.bizantino ? 'Bizantino' : 'Honesto'}
                  </span>
                  <span className={`bft-flag ${nodo.vivo ? 'vivo' : 'muerto'}`}>
                    {nodo.vivo ? 'Participa' : 'No participa'}
                  </span>
                </div>

                <div className="bft-node-actions">
                  <label className="bft-switch">
                    <input
                      type="checkbox"
                      checked={Boolean(nodo.bizantino)}
                      onChange={() => alternarNodo(nodo, 'bizantino')}
                      disabled={accion === `bizantino-${nodo.id}`}
                    />
                    <span className="bft-switch-track" aria-hidden="true" />
                    <span>Bizantino</span>
                  </label>

                  <button
                    className={`btn btn-sm ${nodo.caido ? 'btn-primary' : 'btn-outline'}`}
                    type="button"
                    onClick={() => alternarNodo(nodo, 'caido')}
                    disabled={accion === `caido-${nodo.id}`}
                  >
                    {accion === `caido-${nodo.id}`
                      ? 'Aplicando…'
                      : nodo.caido
                        ? 'Levantar nodo'
                        : 'Apagar nodo'}
                  </button>
                </div>
              </article>
            )
          })}
        </div>
      </section>

      <section className="bft-card">
        <div className="bft-card-head">
          <div>
            <h2>Aprobar Transacción</h2>
            <p>
              La propuesta se valida con las reglas honestas de votación y luego se
              somete a la ronda BFT.
            </p>
          </div>
        </div>

        <form className="bft-form" onSubmit={correrRonda}>
          <label>
            Descripción
            <input
              name="descripcion"
              type="text"
              placeholder="Ej. Aprobar voto de la elección de prueba"
              value={form.descripcion}
              onChange={cambiarCampo}
              maxLength="300"
            />
          </label>
          <label>
            ID de elección <span>(opcional)</span>
            <input
              name="eleccionId"
              type="text"
              placeholder="UUID de elecciones"
              value={form.eleccionId}
              onChange={cambiarCampo}
            />
          </label>
          <label>
            ID de candidato <span>(opcional)</span>
            <input
              name="candidatoId"
              type="text"
              placeholder="UUID de candidatos"
              value={form.candidatoId}
              onChange={cambiarCampo}
            />
          </label>
          <button
            className="btn btn-primary bft-form-submit"
            type="submit"
            disabled={accion === 'ronda'}
          >
            {accion === 'ronda' ? 'Ejecutando ronda…' : 'Ejecutar ronda BFT'}
          </button>
        </form>

        <p className="bft-hint">
          Sin elección ni candidato se simula una transacción válida. Si los
          indicas, se valida que la elección esté activa, el candidato esté activo
          y el usuario no haya votado todavía.
        </p>
      </section>

      {rondaDestacada && (
        <section className={`bft-result ${estadoRonda?.clase || 'neutral'}`}>
          <div className="bft-result-main">
            <span>Ronda #{rondaDestacada.numero}</span>
            <strong>{estadoRonda?.texto || rondaDestacada.estado}</strong>
            <p>{rondaDestacada.motivoValidacion}</p>
            <small>{formatoFecha(rondaDestacada.finalizadaEn)}</small>
          </div>
          <div className="bft-result-grid">
            <div>
              <span>N</span>
              <strong>{rondaDestacada.totalNodos}</strong>
            </div>
            <div>
              <span>f</span>
              <strong>{rondaDestacada.f}</strong>
            </div>
            <div>
              <span>Quórum</span>
              <strong>{rondaDestacada.quorumRequerido}</strong>
            </div>
            <div>
              <span>Aprobaciones</span>
              <strong>{rondaDestacada.aprobaciones}</strong>
            </div>
            <div>
              <span>Rechazos</span>
              <strong>{rondaDestacada.rechazos}</strong>
            </div>
            <div>
              <span>Inconsistencias</span>
              <strong>{rondaDestacada.inconsistencias}</strong>
            </div>
          </div>
        </section>
      )}

      <section className="bft-card">
        <div className="bft-card-head">
          <div>
            <h2>Métricas de rondas</h2>
            <p>Resumen disponible también en <code>GET /bft/metricas</code>.</p>
          </div>
        </div>

        <div className="bft-metrics">
          <article>
            <span>Total</span>
            <strong>{metricas?.totalRondas ?? 0}</strong>
          </article>
          <article className="ok">
            <span>Aprobadas</span>
            <strong>{metricas?.aprobadas ?? 0}</strong>
          </article>
          <article className="warning">
            <span>Rechazadas</span>
            <strong>{metricas?.rechazadas ?? 0}</strong>
          </article>
          <article className="danger">
            <span>Sin consenso</span>
            <strong>{metricas?.sinConsenso ?? 0}</strong>
          </article>
          <article>
            <span>Prom. inconsistencias</span>
            <strong>{(metricas?.promedioInconsistencias ?? 0).toFixed(2)}</strong>
          </article>
          <article>
            <span>Prom. duración</span>
            <strong>{metricas?.promedioDuracionMs ?? 0} ms</strong>
          </article>
        </div>

        <div className="bft-bars">
          {(metricas?.porNodo || []).map((nodo) => (
            <div className="bft-bar-row" key={nodo.nodo}>
              <span>Nodo {nodo.nodo}</span>
              <div className="bft-bar-track">
                <div
                  className="bft-bar-fill"
                  style={{ width: `${Math.max(4, (nodo.votos / maxVotosNodo) * 100)}%` }}
                />
              </div>
              <small>
                {nodo.votos} votos · {nodo.inconsistencias} inconsistencias
              </small>
            </div>
          ))}
        </div>
      </section>

      <section className="bft-card">
        <div className="bft-card-head">
          <div>
            <h2>Historial de rondas</h2>
            <p>Votos enviados por cada nodo, inconsistencias y resultado final.</p>
          </div>
        </div>

        <div className="bft-table-wrap">
          <table className="bft-table">
            <thead>
              <tr>
                <th>#</th>
                <th>Fecha</th>
                <th>Coord.</th>
                <th>N</th>
                <th>f</th>
                <th>Quórum</th>
                <th>Seguridad</th>
                <th>Votos por nodo (origen → destinos)</th>
                <th>Incons.</th>
                <th>Resultado</th>
              </tr>
            </thead>
            <tbody>
              {rondas.length === 0 ? (
                <tr>
                  <td colSpan="10" className="bft-empty">
                    Todavía no se han ejecutado rondas.
                  </td>
                </tr>
              ) : (
                rondas.map((ronda) => (
                  <tr key={ronda.id}>
                    <td>#{ronda.numero}</td>
                    <td>{formatoFecha(ronda.finalizadaEn)}</td>
                    <td>N{ronda.coordinadorId}</td>
                    <td>{ronda.totalNodos}</td>
                    <td>{ronda.f}</td>
                    <td>{ronda.quorumRequerido}</td>
                    <td>
                      <span className={`bft-mini ${ronda.seguridadValida ? 'ok' : 'danger'}`}>
                        {ronda.seguridadValida
                          ? `${ronda.totalNodos} ≥ 3·${ronda.f}+1`
                          : `${ronda.totalNodos} < 3·${ronda.f}+1`}
                      </span>
                    </td>
                    <td className="bft-votos-cell" title={detalleInconsistencias(ronda)}>
                      {resumenVotos(ronda)}
                    </td>
                    <td title={detalleInconsistencias(ronda)}>{ronda.inconsistencias}</td>
                    <td>
                      <EstadoBadge estado={ronda.estado} />
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  )
}
