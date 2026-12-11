package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.entity.Candidato;
import ec.unl.votacion.votacion_service.entity.Eleccion;
import ec.unl.votacion.votacion_service.repository.CandidatoRepository;
import ec.unl.votacion.votacion_service.repository.EleccionRepository;
import ec.unl.votacion.votacion_service.repository.VotoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidadorTransaccionServiceTest {

    private static final UUID ELECCION_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID CANDIDATO_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID USUARIO_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Mock
    private EleccionRepository eleccionRepository;

    @Mock
    private CandidatoRepository candidatoRepository;

    @Mock
    private VotoRepository votoRepository;

    @Mock
    private Eleccion eleccion;

    @Mock
    private Candidato candidato;

    @InjectMocks
    private ValidadorTransaccionService validador;

    @Test
    void apruebaUnaTransaccionSimuladaSinIdentificadores() {
        ValidadorTransaccionService.ResultadoValidacion resultado = validador.validar(
                new RondaBftRequest("TX-SIM", "simulada", null, null, null));

        assertThat(resultado.valor()).isEqualTo(ValorVotoBft.APROBAR);
    }

    @Test
    void rechazaUnaEleccionCerrada() {
        when(eleccionRepository.findById(ELECCION_ID)).thenReturn(Optional.of(eleccion));
        when(eleccion.estaActiva()).thenReturn(false);

        ValidadorTransaccionService.ResultadoValidacion resultado = validador.validar(
                new RondaBftRequest("TX-1", null, ELECCION_ID, CANDIDATO_ID, USUARIO_ID));

        assertThat(resultado.valor()).isEqualTo(ValorVotoBft.RECHAZAR);
        assertThat(resultado.motivo()).contains("cerrada");
    }

    @Test
    void apruebaUnaTransaccionValida() {
        when(eleccionRepository.findById(ELECCION_ID)).thenReturn(Optional.of(eleccion));
        when(eleccion.estaActiva()).thenReturn(true);
        when(candidatoRepository.findByIdAndEleccionId(CANDIDATO_ID, ELECCION_ID))
                .thenReturn(Optional.of(candidato));
        when(candidato.estaActivo()).thenReturn(true);
        when(votoRepository.existsByEleccionIdAndIdUsuario(ELECCION_ID, USUARIO_ID))
                .thenReturn(false);

        ValidadorTransaccionService.ResultadoValidacion resultado = validador.validar(
                new RondaBftRequest("TX-2", null, ELECCION_ID, CANDIDATO_ID, USUARIO_ID));

        assertThat(resultado.valor()).isEqualTo(ValorVotoBft.APROBAR);
    }

    @Test
    void rechazaUnVotoDuplicado() {
        when(eleccionRepository.findById(ELECCION_ID)).thenReturn(Optional.of(eleccion));
        when(eleccion.estaActiva()).thenReturn(true);
        when(candidatoRepository.findByIdAndEleccionId(CANDIDATO_ID, ELECCION_ID))
                .thenReturn(Optional.of(candidato));
        when(candidato.estaActivo()).thenReturn(true);
        when(votoRepository.existsByEleccionIdAndIdUsuario(ELECCION_ID, USUARIO_ID))
                .thenReturn(true);

        ValidadorTransaccionService.ResultadoValidacion resultado = validador.validar(
                new RondaBftRequest("TX-3", null, ELECCION_ID, CANDIDATO_ID, USUARIO_ID));

        assertThat(resultado.valor()).isEqualTo(ValorVotoBft.RECHAZAR);
        assertThat(resultado.motivo()).contains("ya registró");
    }
}
