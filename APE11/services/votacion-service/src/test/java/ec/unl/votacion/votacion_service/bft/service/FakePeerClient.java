package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.client.BftPeerClient;
import ec.unl.votacion.votacion_service.bft.client.EstadoNodoRemoto;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoRequest;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoResponse;
import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.exception.BftException;
import org.springframework.http.HttpStatus;

import java.util.HashSet;
import java.util.Set;

/**
 * Réplicas en memoria para probar la matriz de votos sin levantar 4 servicios.
 */
class FakePeerClient implements BftPeerClient {

    final Set<Integer> bizantinos = new HashSet<>();
    final Set<Integer> ausentes = new HashSet<>();

    @Override
    public boolean estaVivo(int nodoId) {
        return !ausentes.contains(nodoId);
    }

    @Override
    public EstadoNodoRemoto obtenerEstado(int nodoId) {
        if (ausentes.contains(nodoId)) {
            return null;
        }
        return new EstadoNodoRemoto(
                nodoId, true, bizantinos.contains(nodoId), false, 1);
    }

    @Override
    public VotoRemotoResponse solicitarVoto(int nodoId, VotoRemotoRequest request) {
        if (ausentes.contains(nodoId)) {
            throw new BftException("Nodo ausente", HttpStatus.SERVICE_UNAVAILABLE);
        }
        ValorVotoBft valor = ValorVotoBft.valueOf(request.valorCanonico());
        boolean bizantino = bizantinos.contains(nodoId);
        if (bizantino && request.destinoId() != request.coordinadorId()) {
            valor = valor.opuesto();
        }
        return new VotoRemotoResponse(nodoId, request.destinoId(), valor.name(), bizantino, false);
    }

    @Override
    public Integer forzarEleccion(int nodoId) {
        return 1;
    }

    @Override
    public void configurarNodo(int nodoId, ConfigNodoRequest request) {
    }

    @Override
    public RondaBftResponse ejecutarRondaEnCoordinador(int nodoId, RondaBftRequest request) {
        return null;
    }
}
