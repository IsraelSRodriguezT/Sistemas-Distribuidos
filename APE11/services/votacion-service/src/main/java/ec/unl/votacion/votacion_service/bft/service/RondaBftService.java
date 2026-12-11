package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.client.BftPeerClient;
import ec.unl.votacion.votacion_service.bft.client.EstadoNodoRemoto;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoRequest;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoResponse;
import ec.unl.votacion.votacion_service.bft.domain.EstadoRondaBft;
import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.entity.InconsistenciaBft;
import ec.unl.votacion.votacion_service.bft.entity.RondaBft;
import ec.unl.votacion.votacion_service.bft.entity.VotoBftRegistrado;
import ec.unl.votacion.votacion_service.bft.repository.RondaBftRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ejecuta rondas de consenso bizantino sobre la propuesta "Aprobar Transacción".
 *
 * <p>El nodo que atiende la petición la reenvía por HTTP directo al coordinador
 * Bully. El coordinador consulta el estado de cada réplica, solicita su voto
 * para cada destino (matriz origen -&gt; destino), detecta inconsistencias y
 * persiste el resultado de la ronda.</p>
 */
@Service
public class RondaBftService {

    private final BftControlService local;
    private final RegistroNodosService registro;
    private final BftPeerClient peerClient;
    private final ValidadorTransaccionService validador;
    private final RondaBftRepository rondaRepository;
    private final BftConsultaService consulta;

    public RondaBftService(
            BftControlService local,
            RegistroNodosService registro,
            BftPeerClient peerClient,
            ValidadorTransaccionService validador,
            RondaBftRepository rondaRepository,
            BftConsultaService consulta
    ) {
        this.local = local;
        this.registro = registro;
        this.peerClient = peerClient;
        this.validador = validador;
        this.rondaRepository = rondaRepository;
        this.consulta = consulta;
    }

    /**
     * Punto de entrada usado por el panel. Si esta réplica no es el coordinador,
     * delega la ronda al coordinador activo.
     */
    public RondaBftResponse ejecutar(RondaBftRequest request) {
        int self = local.getNodoId();
        int coordinador = coordinadorActual();
        if (coordinador != self) {
            RondaBftResponse remoto = peerClient.ejecutarRondaEnCoordinador(coordinador, request);
            if (remoto != null) {
                return remoto;
            }
            coordinador = registro.recalcularCoordinador();
            if (coordinador != self) {
                RondaBftResponse reintento = peerClient.ejecutarRondaEnCoordinador(coordinador, request);
                if (reintento != null) {
                    return reintento;
                }
            }
        }
        return ejecutarLocal(request);
    }

    /**
     * Ejecuta la ronda en esta réplica, que actúa como coordinador de la ronda.
     */
    public synchronized RondaBftResponse ejecutarLocal(RondaBftRequest request) {
        Instant inicio = Instant.now();
        int coordinador = local.getNodoId();
        List<Integer> ids = local.idsNodos();
        int n = ids.size();

        Map<Integer, EstadoNodoRemoto> estados = new LinkedHashMap<>();
        int declarados = 0;
        for (int id : ids) {
            EstadoNodoRemoto estado = id == coordinador
                    ? new EstadoNodoRemoto(id, local.operativo(), local.isBizantino(),
                            local.isCaido(), coordinador)
                    : peerClient.obtenerEstado(id);
            if (estado == null) {
                estado = new EstadoNodoRemoto(id, false, false, false, null);
            }
            estados.put(id, estado);
            if (estado.bizantino()) {
                declarados++;
            }
        }

        ValidadorTransaccionService.ResultadoValidacion validacion = validador.validar(request);
        ValorVotoBft canonico = validacion.valor();
        UUID rondaRef = UUID.randomUUID();

        List<VotoBftRegistrado> votos = new ArrayList<>();
        Set<Integer> ausentes = new TreeSet<>();
        for (int origen : ids) {
            EstadoNodoRemoto estadoOrigen = estados.get(origen);
            boolean disponible = estadoOrigen.vivo() && !estadoOrigen.caido();
            if (!disponible) {
                ausentes.add(origen);
                for (int destino : ids) {
                    votos.add(new VotoBftRegistrado(
                            origen, destino, ValorVotoBft.ABSTENCION,
                            estadoOrigen.bizantino(), true));
                }
                continue;
            }
            for (int destino : ids) {
                VotoRemotoResponse voto = origen == coordinador
                        ? calcularVotoLocal(origen, destino, coordinador, canonico)
                        : solicitarVoto(origen, destino, coordinador, canonico, rondaRef);
                if (voto == null) {
                    ausentes.add(origen);
                    votos.add(new VotoBftRegistrado(
                            origen, destino, ValorVotoBft.ABSTENCION,
                            estadoOrigen.bizantino(), true));
                } else {
                    votos.add(new VotoBftRegistrado(
                            origen, destino, parsear(voto.valor()),
                            voto.bizantino(), false));
                }
            }
        }

        Map<Integer, Map<ValorVotoBft, Long>> conteoPorOrigen = new TreeMap<>();
        for (VotoBftRegistrado voto : votos) {
            if (!voto.isAusente()) {
                conteoPorOrigen
                        .computeIfAbsent(voto.getOrigen(), clave -> new EnumMap<>(ValorVotoBft.class))
                        .merge(voto.getValor(), 1L, Long::sum);
            }
        }

        List<InconsistenciaBft> inconsistencias = new ArrayList<>();
        for (Map.Entry<Integer, Map<ValorVotoBft, Long>> entry : conteoPorOrigen.entrySet()) {
            if (entry.getValue().size() > 1) {
                String detalle = "Votos divergentes: " + entry.getValue().keySet().stream()
                        .map(Enum::name)
                        .sorted()
                        .collect(Collectors.joining("/"));
                inconsistencias.add(new InconsistenciaBft(entry.getKey(), detalle, inicio));
            }
        }

        int aprobaciones = 0;
        int rechazos = 0;
        for (Map<ValorVotoBft, Long> conteo : conteoPorOrigen.values()) {
            long aprueba = conteo.getOrDefault(ValorVotoBft.APROBAR, 0L);
            long rechaza = conteo.getOrDefault(ValorVotoBft.RECHAZAR, 0L);
            if (aprueba > rechaza) {
                aprobaciones++;
            } else if (rechaza > aprueba) {
                rechazos++;
            }
        }

        int f = Math.max(declarados, Math.max(inconsistencias.size(), ausentes.size()));
        boolean seguridadValida = n >= 3 * f + 1;
        int quorum = Math.max(2 * f + 1, n / 2 + 1);

        EstadoRondaBft estado;
        if (!seguridadValida) {
            estado = EstadoRondaBft.SIN_CONSENSO;
        } else if (canonico == ValorVotoBft.RECHAZAR) {
            estado = rechazos >= quorum ? EstadoRondaBft.RECHAZADA : EstadoRondaBft.SIN_CONSENSO;
        } else {
            estado = aprobaciones >= quorum ? EstadoRondaBft.APROBADA : EstadoRondaBft.SIN_CONSENSO;
        }

        Instant fin = Instant.now();
        long duracion = Duration.between(inicio, fin).toMillis();

        String transaccionId = request.transaccionId() == null || request.transaccionId().isBlank()
                ? "TX-" + UUID.randomUUID()
                : request.transaccionId();
        long numero = rondaRepository.maxNumero() + 1;

        RondaBft ronda = new RondaBft(
                numero,
                transaccionId,
                request.descripcion(),
                request.eleccionId(),
                request.candidatoId(),
                request.idUsuario(),
                coordinador,
                n,
                declarados,
                inconsistencias.size(),
                ausentes.size(),
                f,
                quorum,
                seguridadValida,
                estado,
                aprobaciones,
                rechazos,
                canonico.name(),
                validacion.motivo(),
                inicio,
                fin,
                duracion
        );
        votos.forEach(ronda::agregarVoto);
        inconsistencias.forEach(ronda::agregarInconsistencia);

        RondaBft guardada = rondaRepository.save(ronda);
        return consulta.mapear(guardada);
    }

    private VotoRemotoResponse calcularVotoLocal(
            int origen,
            int destino,
            int coordinador,
            ValorVotoBft canonico
    ) {
        ValorVotoBft valor = canonico;
        if (local.isBizantino() && destino != coordinador) {
            valor = valor.opuesto();
        }
        return new VotoRemotoResponse(origen, destino, valor.name(), local.isBizantino(), false);
    }

    private VotoRemotoResponse solicitarVoto(
            int origen,
            int destino,
            int coordinador,
            ValorVotoBft canonico,
            UUID rondaRef
    ) {
        try {
            return peerClient.solicitarVoto(origen, new VotoRemotoRequest(
                    rondaRef, destino, coordinador, canonico.name()));
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private ValorVotoBft parsear(String valor) {
        try {
            return ValorVotoBft.valueOf(valor);
        } catch (IllegalArgumentException | NullPointerException exception) {
            return ValorVotoBft.ABSTENCION;
        }
    }

    private int coordinadorActual() {
        Integer coordinador = local.getCoordinadorId();
        if (coordinador == null || !registro.estaVivo(coordinador)) {
            return registro.recalcularCoordinador();
        }
        return coordinador;
    }
}
