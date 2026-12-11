package ec.unl.votacion.votacion_service.bft.client;

import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;

/**
 * Comunicación HTTP directa entre réplicas de votacion-service.
 */
public interface BftPeerClient {

    boolean estaVivo(int nodoId);

    EstadoNodoRemoto obtenerEstado(int nodoId);

    VotoRemotoResponse solicitarVoto(int nodoId, VotoRemotoRequest request);

    Integer forzarEleccion(int nodoId);

    void configurarNodo(int nodoId, ConfigNodoRequest request);

    RondaBftResponse ejecutarRondaEnCoordinador(int nodoId, RondaBftRequest request);
}
