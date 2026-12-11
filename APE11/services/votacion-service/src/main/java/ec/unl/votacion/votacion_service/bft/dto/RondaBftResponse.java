package ec.unl.votacion.votacion_service.bft.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RondaBftResponse(
        UUID id,
        long numero,
        String transaccionId,
        String descripcion,
        UUID eleccionId,
        UUID candidatoId,
        UUID idUsuario,
        int coordinadorId,
        int totalNodos,
        int bizantinosDeclarados,
        int inconsistencias,
        int ausentes,
        int f,
        int quorumRequerido,
        boolean seguridadValida,
        String estado,
        int aprobaciones,
        int rechazos,
        String valorCanonico,
        String motivoValidacion,
        Instant iniciadaEn,
        Instant finalizadaEn,
        long duracionMs,
        List<VotoBftView> votos,
        List<InconsistenciaBftView> inconsistenciasDetalle
) {
}
