package ec.unl.votacion.votacion_service.bft.dto;

public record NodoBftView(
        int id,
        String url,
        boolean vivo,
        boolean bizantino,
        boolean caido,
        boolean coordinador
) {
}
