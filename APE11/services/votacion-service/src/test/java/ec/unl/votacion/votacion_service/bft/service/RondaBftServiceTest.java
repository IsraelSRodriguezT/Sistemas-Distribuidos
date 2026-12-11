package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.config.BftProperties;
import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RondaBftServiceTest {

    private BftControlService local;
    private FakePeerClient peerClient;
    private RondaBftService service;

    @BeforeEach
    void setUp() {
        BftProperties properties = new BftProperties();
        properties.setNodeId(1);
        properties.setPeers(Map.of(
                1, "http://nodo-1:8082",
                2, "http://nodo-2:8082",
                3, "http://nodo-3:8082",
                4, "http://nodo-4:8082"
        ));
        local = new BftControlService(properties);
        peerClient = new FakePeerClient();

        RegistroNodosService registro = mock(RegistroNodosService.class);
        ValidadorTransaccionService validador = mock(ValidadorTransaccionService.class);
        when(validador.validar(any())).thenReturn(
                new ValidadorTransaccionService.ResultadoValidacion(
                        ValorVotoBft.APROBAR, "Transacción de prueba válida"));

        RondaBftRepositoryStub repositorio = new RondaBftRepositoryStub();
        BftConsultaService consulta = new BftConsultaService(
                repositorio.repository(), registro, local, properties);
        service = new RondaBftService(
                local, registro, peerClient, validador, repositorio.repository(), consulta);
    }

    @Test
    void cuatroNodosHonestosApruebanLaTransaccion() {
        RondaBftResponse ronda = ejecutar();

        assertThat(ronda.estado()).isEqualTo("APROBADA");
        assertThat(ronda.totalNodos()).isEqualTo(4);
        assertThat(ronda.f()).isZero();
        assertThat(ronda.quorumRequerido()).isEqualTo(3);
        assertThat(ronda.inconsistencias()).isZero();
        assertThat(ronda.aprobaciones()).isEqualTo(4);
        assertThat(ronda.votos()).hasSize(16);
        assertThat(ronda.seguridadValida()).isTrue();
    }

    @Test
    void unNodoBizantinoGeneraInconsistenciaPeroSeApruebaConQuorum() {
        peerClient.bizantinos.add(2);

        RondaBftResponse ronda = ejecutar();

        assertThat(ronda.estado()).isEqualTo("APROBADA");
        assertThat(ronda.bizantinosDeclarados()).isEqualTo(1);
        assertThat(ronda.inconsistencias()).isEqualTo(1);
        assertThat(ronda.f()).isEqualTo(1);
        assertThat(ronda.quorumRequerido()).isEqualTo(3);
        assertThat(ronda.aprobaciones()).isEqualTo(3);
        assertThat(ronda.rechazos()).isEqualTo(1);
        assertThat(ronda.seguridadValida()).isTrue();
        assertThat(ronda.inconsistenciasDetalle()).hasSize(1);
        assertThat(ronda.inconsistenciasDetalle().get(0).nodoOrigen()).isEqualTo(2);
    }

    @Test
    void dosNodosBizantinosViolanLaCondicionNMayorIgual3fMas1() {
        peerClient.bizantinos.add(2);
        peerClient.bizantinos.add(3);

        RondaBftResponse ronda = ejecutar();

        assertThat(ronda.estado()).isEqualTo("SIN_CONSENSO");
        assertThat(ronda.bizantinosDeclarados()).isEqualTo(2);
        assertThat(ronda.f()).isEqualTo(2);
        assertThat(ronda.quorumRequerido()).isEqualTo(5);
        assertThat(ronda.totalNodos()).isEqualTo(4);
        assertThat(ronda.seguridadValida()).isFalse();
        assertThat(ronda.inconsistencias()).isEqualTo(2);
    }

    @Test
    void unNodoAusenteCuentaParaFYSeMantieneElConsenso() {
        peerClient.ausentes.add(3);

        RondaBftResponse ronda = ejecutar();

        assertThat(ronda.estado()).isEqualTo("APROBADA");
        assertThat(ronda.ausentes()).isEqualTo(1);
        assertThat(ronda.f()).isEqualTo(1);
        assertThat(ronda.aprobaciones()).isEqualTo(3);
        assertThat(ronda.quorumRequerido()).isEqualTo(3);
        assertThat(ronda.seguridadValida()).isTrue();
    }

    private RondaBftResponse ejecutar() {
        return service.ejecutarLocal(new RondaBftRequest(
                "TX-TEST", "Aprobar transacción de prueba", null, null, null));
    }

    private static final class RondaBftRepositoryStub {

        private final ec.unl.votacion.votacion_service.bft.repository.RondaBftRepository repository =
                mock(ec.unl.votacion.votacion_service.bft.repository.RondaBftRepository.class);

        private RondaBftRepositoryStub() {
            when(repository.maxNumero()).thenReturn(0L);
            when(repository.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        }

        private ec.unl.votacion.votacion_service.bft.repository.RondaBftRepository repository() {
            return repository;
        }
    }
}
