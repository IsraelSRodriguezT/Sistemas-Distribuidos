package ec.unl.votacion.votacion_service.bft.dto;

import java.time.Instant;

public record VotoBftView(
        int origen,
        int destino,
        String valor,
        boolean bizantino,
        boolean ausente
) {
}
