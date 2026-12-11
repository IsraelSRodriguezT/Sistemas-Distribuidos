package ec.unl.votacion.votacion_service.bft.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Petición para ejecutar una ronda de consenso "Aprobar Transacción".
 *
 * <p>Los identificadores son opcionales: si se envían, la transacción se valida
 * contra el dominio real de votación (elección activa, candidato activo y voto
 * no duplicado). Si no se envían, se trata de una transacción simulada que se
 * aprueba por defecto.</p>
 */
public record RondaBftRequest(
        @Size(max = 120) String transaccionId,
        @Size(max = 300) String descripcion,
        UUID eleccionId,
        UUID candidatoId,
        UUID idUsuario
) {
}
