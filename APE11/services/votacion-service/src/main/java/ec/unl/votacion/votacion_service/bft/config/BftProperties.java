package ec.unl.votacion.votacion_service.bft.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuración de la simulación BFT.
 *
 * <p>Cada réplica conoce su identificador y la URL HTTP directa del resto de
 * réplicas para heartbeats (Bully) e intercambio de votos.</p>
 */
@ConfigurationProperties(prefix = "bft")
public class BftProperties {

    /** Identificador de esta réplica dentro del clúster (1..N). */
    private int nodeId = 1;

    /** Mapa id de nodo -> URL base HTTP (por ejemplo http://votacion-nodo-2:8082). */
    private Map<Integer, String> peers = new LinkedHashMap<>();

    /** Intervalo entre heartbeats, en milisegundos. */
    private long heartbeatIntervalMs = 3000;

    /** Timeout de conexión para llamadas entre réplicas. */
    private int connectTimeoutMs = 1500;

    /** Timeout de lectura para llamadas entre réplicas. */
    private int readTimeoutMs = 15000;

    /** Máximo de rondas devueltas en el historial. */
    private int historyLimit = 50;

    public int getNodeId() {
        return nodeId;
    }

    public void setNodeId(int nodeId) {
        this.nodeId = nodeId;
    }

    public Map<Integer, String> getPeers() {
        return peers;
    }

    public void setPeers(Map<Integer, String> peers) {
        this.peers = peers;
    }

    public long getHeartbeatIntervalMs() {
        return heartbeatIntervalMs;
    }

    public void setHeartbeatIntervalMs(long heartbeatIntervalMs) {
        this.heartbeatIntervalMs = heartbeatIntervalMs;
    }

    public int getConnectTimeoutMs() {
        return connectTimeoutMs;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public int getReadTimeoutMs() {
        return readTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    public int getHistoryLimit() {
        return historyLimit;
    }

    public void setHistoryLimit(int historyLimit) {
        this.historyLimit = historyLimit;
    }
}
