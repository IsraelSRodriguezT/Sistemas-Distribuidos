package ec.unl.votacion.votacion_service.bft.client;

/**
 * Estado que una réplica reporta a sus pares.
 */
public record EstadoNodoRemoto(
        int id,
        boolean vivo,
        boolean bizantino,
        boolean caido,
        Integer coordinadorId
) {
}
