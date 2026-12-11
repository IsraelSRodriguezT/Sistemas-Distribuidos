package ec.unl.votacion.votacion_service.bft.client;

public record VotoRemotoResponse(
        int origen,
        int destino,
        String valor,
        boolean bizantino,
        boolean ausente
) {
}
