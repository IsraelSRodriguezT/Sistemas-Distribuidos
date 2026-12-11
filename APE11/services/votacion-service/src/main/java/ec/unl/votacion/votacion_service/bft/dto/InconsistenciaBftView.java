package ec.unl.votacion.votacion_service.bft.dto;

import java.time.Instant;

public record InconsistenciaBftView(
        int nodoOrigen,
        String detalle,
        Instant detectadaEn
) {
}
