package ec.unl.votacion.votacion_service.bft.dto;

import java.time.Instant;
import java.util.List;

public record MetricasBftResponse(
        long totalRondas,
        long aprobadas,
        long rechazadas,
        long sinConsenso,
        double promedioInconsistencias,
        double promedioF,
        long promedioDuracionMs,
        int fActual,
        boolean seguridadActual,
        List<NodoMetricas> porNodo,
        List<RondaMetrica> historial
) {

    public record NodoMetricas(
            int nodo,
            long votos,
            long inconsistencias
    ) {
    }

    public record RondaMetrica(
            long numero,
            String estado,
            int bizantinosDeclarados,
            int f,
            int inconsistencias,
            int aprobaciones,
            int rechazos,
            Instant finalizadaEn
    ) {
    }
}
