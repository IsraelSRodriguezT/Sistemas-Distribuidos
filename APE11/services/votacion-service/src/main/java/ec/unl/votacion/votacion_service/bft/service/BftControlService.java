package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.config.BftProperties;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.TreeSet;

/**
 * Estado local y mutable de esta réplica: condición bizantina, caída simulada y
 * coordinador actual según Bully.
 */
@Service
public class BftControlService {

    private final BftProperties properties;

    private volatile boolean bizantino;
    private volatile boolean caido;
    private volatile Integer coordinadorId;

    public BftControlService(BftProperties properties) {
        this.properties = properties;
        this.coordinadorId = properties.getNodeId();
    }

    public int getNodoId() {
        return properties.getNodeId();
    }

    public boolean isBizantino() {
        return bizantino;
    }

    public void setBizantino(boolean bizantino) {
        this.bizantino = bizantino;
    }

    public boolean isCaido() {
        return caido;
    }

    public void setCaido(boolean caido) {
        this.caido = caido;
    }

    public boolean operativo() {
        return !caido;
    }

    public Integer getCoordinadorId() {
        return coordinadorId;
    }

    public void setCoordinadorId(Integer coordinadorId) {
        this.coordinadorId = coordinadorId;
    }

    public List<Integer> idsNodos() {
        TreeSet<Integer> ids = new TreeSet<>(properties.getPeers().keySet());
        ids.add(properties.getNodeId());
        return List.copyOf(ids);
    }

    public String urlNodo(int nodoId) {
        return properties.getPeers().get(nodoId);
    }

    public BftProperties getProperties() {
        return properties;
    }
}
