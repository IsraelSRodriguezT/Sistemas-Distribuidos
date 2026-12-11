package ec.unl.votacion.votacion_service.bft.dto;

public record ConfigNodoRequest(
        Boolean bizantino,
        Boolean caido
) {
}
