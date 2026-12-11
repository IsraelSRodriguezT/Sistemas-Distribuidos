package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.entity.Candidato;
import ec.unl.votacion.votacion_service.entity.Eleccion;
import ec.unl.votacion.votacion_service.repository.CandidatoRepository;
import ec.unl.votacion.votacion_service.repository.EleccionRepository;
import ec.unl.votacion.votacion_service.repository.VotoRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Validación honesta de la transacción propuesta. Reutiliza las reglas del
 * registro real de votos, pero no persiste nada: la ronda BFT es una
 * simulación de consenso sobre "Aprobar Transacción".
 */
@Service
public class ValidadorTransaccionService {

    private final EleccionRepository eleccionRepository;
    private final CandidatoRepository candidatoRepository;
    private final VotoRepository votoRepository;

    public ValidadorTransaccionService(
            EleccionRepository eleccionRepository,
            CandidatoRepository candidatoRepository,
            VotoRepository votoRepository
    ) {
        this.eleccionRepository = eleccionRepository;
        this.candidatoRepository = candidatoRepository;
        this.votoRepository = votoRepository;
    }

    public ResultadoValidacion validar(RondaBftRequest request) {
        if (request.eleccionId() == null || request.candidatoId() == null) {
            return new ResultadoValidacion(
                    ValorVotoBft.APROBAR,
                    "Transacción simulada sin elección/candidato: se aprueba por defecto"
            );
        }

        Optional<Eleccion> eleccion = eleccionRepository.findById(request.eleccionId());
        if (eleccion.isEmpty()) {
            return rechazar("La elección no existe");
        }
        if (!eleccion.get().estaActiva()) {
            return rechazar("La elección está cerrada");
        }

        Optional<Candidato> candidato = candidatoRepository.findByIdAndEleccionId(
                request.candidatoId(), request.eleccionId());
        if (candidato.isEmpty()) {
            return rechazar("El candidato no pertenece a la elección");
        }
        if (!candidato.get().estaActivo()) {
            return rechazar("El candidato está inactivo");
        }

        if (request.idUsuario() != null && votoRepository.existsByEleccionIdAndIdUsuario(
                request.eleccionId(), request.idUsuario())) {
            return rechazar("El usuario ya registró un voto en esta elección");
        }

        return new ResultadoValidacion(
                ValorVotoBft.APROBAR,
                "Transacción válida: elección activa, candidato activo y sin voto duplicado"
        );
    }

    private ResultadoValidacion rechazar(String motivo) {
        return new ResultadoValidacion(ValorVotoBft.RECHAZAR, motivo);
    }

    public record ResultadoValidacion(ValorVotoBft valor, String motivo) {
    }
}
