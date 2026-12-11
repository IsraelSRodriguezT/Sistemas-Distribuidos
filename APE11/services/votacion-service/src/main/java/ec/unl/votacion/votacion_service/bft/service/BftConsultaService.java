package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.config.BftProperties;
import ec.unl.votacion.votacion_service.bft.domain.EstadoRondaBft;
import ec.unl.votacion.votacion_service.bft.dto.EstadoClusterBftResponse;
import ec.unl.votacion.votacion_service.bft.dto.InconsistenciaBftView;
import ec.unl.votacion.votacion_service.bft.dto.MetricasBftResponse;
import ec.unl.votacion.votacion_service.bft.dto.NodoBftView;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.dto.VotoBftView;
import ec.unl.votacion.votacion_service.bft.entity.InconsistenciaBft;
import ec.unl.votacion.votacion_service.bft.entity.RondaBft;
import ec.unl.votacion.votacion_service.bft.entity.VotoBftRegistrado;
import ec.unl.votacion.votacion_service.bft.repository.RondaBftRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consultas del clúster BFT y transformación de entidades a DTOs.
 */
@Service
public class BftConsultaService {

    private final RondaBftRepository rondaRepository;
    private final RegistroNodosService registro;
    private final BftControlService local;
    private final BftProperties properties;

    public BftConsultaService(
            RondaBftRepository rondaRepository,
            RegistroNodosService registro,
            BftControlService local,
            BftProperties properties
    ) {
        this.rondaRepository = rondaRepository;
        this.registro = registro;
        this.local = local;
        this.properties = properties;
    }

    public RondaBftResponse mapear(RondaBft ronda) {
        List<VotoBftView> votos = ronda.getVotos().stream()
                .map(voto -> new VotoBftView(
                        voto.getOrigen(),
                        voto.getDestino(),
                        voto.getValor().name(),
                        voto.isBizantino(),
                        voto.isAusente()))
                .toList();

        List<InconsistenciaBftView> inconsistencias = ronda.getInconsistenciasDetalle().stream()
                .map(inconsistencia -> new InconsistenciaBftView(
                        inconsistencia.getNodoOrigen(),
                        inconsistencia.getDetalle(),
                        inconsistencia.getDetectadaEn()))
                .toList();

        return new RondaBftResponse(
                ronda.getId(),
                ronda.getNumero(),
                ronda.getTransaccionId(),
                ronda.getDescripcion(),
                ronda.getEleccionId(),
                ronda.getCandidatoId(),
                ronda.getIdUsuario(),
                ronda.getCoordinadorId(),
                ronda.getTotalNodos(),
                ronda.getBizantinosDeclarados(),
                ronda.getInconsistencias(),
                ronda.getAusentes(),
                ronda.getF(),
                ronda.getQuorumRequerido(),
                ronda.isSeguridadValida(),
                ronda.getEstado().name(),
                ronda.getAprobaciones(),
                ronda.getRechazos(),
                ronda.getValorCanonico(),
                ronda.getMotivoValidacion(),
                ronda.getIniciadaEn(),
                ronda.getFinalizadaEn(),
                ronda.getDuracionMs(),
                votos,
                inconsistencias
        );
    }

    @Transactional(readOnly = true)
    public List<RondaBftResponse> listarRondas() {
        return rondaRepository.findAllByOrderByNumeroDesc(
                        PageRequest.of(0, properties.getHistoryLimit()))
                .stream()
                .map(this::mapear)
                .toList();
    }

    @Transactional(readOnly = true)
    public MetricasBftResponse metricas() {
        List<RondaBft> todas = rondaRepository.findAll(
                Sort.by(Sort.Direction.ASC, "numero"));
        long total = todas.size();
        long aprobadas = todas.stream()
                .filter(ronda -> ronda.getEstado() == EstadoRondaBft.APROBADA)
                .count();
        long rechazadas = todas.stream()
                .filter(ronda -> ronda.getEstado() == EstadoRondaBft.RECHAZADA)
                .count();
        long sinConsenso = todas.stream()
                .filter(ronda -> ronda.getEstado() == EstadoRondaBft.SIN_CONSENSO)
                .count();

        double promedioInconsistencias = todas.stream()
                .mapToInt(RondaBft::getInconsistencias)
                .average()
                .orElse(0);
        double promedioF = todas.stream()
                .mapToInt(RondaBft::getF)
                .average()
                .orElse(0);
        long promedioDuracion = (long) todas.stream()
                .mapToLong(RondaBft::getDuracionMs)
                .average()
                .orElse(0);

        int n = local.idsNodos().size();
        int vivos = registro.contarVivos();
        int fActual = Math.max(registro.contarBizantinos(), n - vivos);
        boolean seguridadActual = n >= 3 * fActual + 1;

        Map<Integer, long[]> acumuladoPorNodo = new LinkedHashMap<>();
        for (int id : local.idsNodos()) {
            acumuladoPorNodo.put(id, new long[]{0, 0});
        }
        for (RondaBft ronda : todas) {
            for (VotoBftRegistrado voto : ronda.getVotos()) {
                if (!voto.isAusente()) {
                    acumuladoPorNodo.computeIfAbsent(voto.getOrigen(), k -> new long[]{0, 0})[0]++;
                }
            }
            for (InconsistenciaBft inconsistencia : ronda.getInconsistenciasDetalle()) {
                acumuladoPorNodo.computeIfAbsent(
                        inconsistencia.getNodoOrigen(), k -> new long[]{0, 0})[1]++;
            }
        }
        List<MetricasBftResponse.NodoMetricas> porNodo = acumuladoPorNodo.entrySet().stream()
                .map(entry -> new MetricasBftResponse.NodoMetricas(
                        entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .toList();

        List<MetricasBftResponse.RondaMetrica> historial = todas.stream()
                .skip(Math.max(0, todas.size() - properties.getHistoryLimit()))
                .map(ronda -> new MetricasBftResponse.RondaMetrica(
                        ronda.getNumero(),
                        ronda.getEstado().name(),
                        ronda.getBizantinosDeclarados(),
                        ronda.getF(),
                        ronda.getInconsistencias(),
                        ronda.getAprobaciones(),
                        ronda.getRechazos(),
                        ronda.getFinalizadaEn()))
                .toList();

        return new MetricasBftResponse(
                total,
                aprobadas,
                rechazadas,
                sinConsenso,
                promedioInconsistencias,
                promedioF,
                promedioDuracion,
                fActual,
                seguridadActual,
                porNodo,
                historial
        );
    }

    public EstadoClusterBftResponse estadoCluster() {
        List<Integer> ids = local.idsNodos();
        int n = ids.size();
        int vivos = registro.contarVivos();
        int bizantinos = registro.contarBizantinos();
        int ausentes = n - vivos;
        int f = Math.max(bizantinos, ausentes);
        boolean seguridadValida = n >= 3 * f + 1;
        int quorum = Math.max(2 * f + 1, n / 2 + 1);
        Integer coordinador = local.getCoordinadorId();

        List<NodoBftView> nodos = ids.stream()
                .map(id -> new NodoBftView(
                        id,
                        local.urlNodo(id),
                        registro.estaVivo(id),
                        registro.esBizantino(id),
                        registro.esCaido(id),
                        coordinador != null && coordinador == id))
                .toList();

        return new EstadoClusterBftResponse(
                local.getNodoId(),
                coordinador,
                n,
                vivos,
                bizantinos,
                f,
                quorum,
                seguridadValida,
                nodos
        );
    }
}
