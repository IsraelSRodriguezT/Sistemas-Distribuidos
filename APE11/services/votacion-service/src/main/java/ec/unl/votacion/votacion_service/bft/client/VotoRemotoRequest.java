package ec.unl.votacion.votacion_service.bft.client;

import java.util.UUID;

/**
 * Petición HTTP directa que el coordinador envía a cada réplica para obtener su
 * voto dirigido a un destino concreto de la matriz origen -> destino.
 */
public record VotoRemotoRequest(
        UUID rondaId,
        int destinoId,
        int coordinadorId,
        String valorCanonico
) {
}
