package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.client.BftPeerClient;
import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.EstadoClusterBftResponse;
import ec.unl.votacion.votacion_service.bft.exception.BftException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Operaciones administrativas sobre el clúster BFT: forzar elección Bully y
 * marcar nodos como bizantinos o caídos (caída simulada local).
 */
@Service
public class BftAdminService {

    private final BftControlService local;
    private final RegistroNodosService registro;
    private final BftPeerClient peerClient;
    private final BftConsultaService consulta;

    public BftAdminService(
            BftControlService local,
            RegistroNodosService registro,
            BftPeerClient peerClient,
            BftConsultaService consulta
    ) {
        this.local = local;
        this.registro = registro;
        this.peerClient = peerClient;
        this.consulta = consulta;
    }

    public EstadoClusterBftResponse estado() {
        return consulta.estadoCluster();
    }

    public EstadoClusterBftResponse forzarEleccion() {
        registro.forzarEleccion();
        return consulta.estadoCluster();
    }

    public EstadoClusterBftResponse configurarNodo(int nodoId, ConfigNodoRequest request) {
        if (!local.idsNodos().contains(nodoId)) {
            throw new BftException("El nodo BFT " + nodoId + " no existe", HttpStatus.NOT_FOUND);
        }
        if (nodoId == local.getNodoId()) {
            if (request.bizantino() != null) {
                local.setBizantino(request.bizantino());
            }
            if (request.caido() != null) {
                local.setCaido(request.caido());
            }
        } else {
            peerClient.configurarNodo(nodoId, request);
        }
        registro.latir();
        return consulta.estadoCluster();
    }
}
