package ec.unl.votacion.votacion_service.bft.client;

import ec.unl.votacion.votacion_service.bft.config.BftProperties;
import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.exception.BftException;
import ec.unl.votacion.votacion_service.bft.service.BftControlService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Cliente HTTP directo entre las réplicas de votacion-service (8091-8094 en el
 * host, 8082 dentro de la red Docker).
 */
@Component
public class HttpBftPeerClient implements BftPeerClient {

    private static final JsonMapper JSON = JsonMapper.builder().findAndAddModules().build();

    private final BftProperties properties;
    private final BftControlService local;
    private final HttpClient httpClient;

    public HttpBftPeerClient(BftProperties properties, BftControlService local) {
        this.properties = properties;
        this.local = local;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()))
                .build();
    }

    @Override
    public boolean estaVivo(int nodoId) {
        if (nodoId == local.getNodoId()) {
            return local.operativo();
        }
        EstadoNodoRemoto estado = obtenerEstado(nodoId);
        return estado != null && estado.vivo() && !estado.caido();
    }

    @Override
    public EstadoNodoRemoto obtenerEstado(int nodoId) {
        if (nodoId == local.getNodoId()) {
            return new EstadoNodoRemoto(
                    local.getNodoId(), local.operativo(), local.isBizantino(),
                    local.isCaido(), local.getCoordinadorId());
        }
        return get(base(nodoId) + "/bft/interno/estado", EstadoNodoRemoto.class);
    }

    @Override
    public VotoRemotoResponse solicitarVoto(int nodoId, VotoRemotoRequest request) {
        VotoRemotoResponse respuesta = post(
                base(nodoId) + "/bft/interno/voto", request, VotoRemotoResponse.class);
        if (respuesta == null) {
            throw new BftException("No fue posible obtener el voto del nodo " + nodoId,
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        return respuesta;
    }

    @Override
    public Integer forzarEleccion(int nodoId) {
        if (nodoId == local.getNodoId()) {
            return local.getCoordinadorId();
        }
        EleccionRemotaResponse respuesta = post(
                base(nodoId) + "/bft/interno/eleccion", null, EleccionRemotaResponse.class);
        return respuesta == null ? null : respuesta.coordinadorId();
    }

    @Override
    public void configurarNodo(int nodoId, ConfigNodoRequest request) {
        if (nodoId == local.getNodoId()) {
            aplicarLocal(request);
            return;
        }
        EstadoNodoRemoto respuesta = post(
                base(nodoId) + "/bft/interno/config", request, EstadoNodoRemoto.class);
        if (respuesta == null) {
            throw new BftException("No fue posible configurar el nodo " + nodoId,
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @Override
    public RondaBftResponse ejecutarRondaEnCoordinador(int nodoId, RondaBftRequest request) {
        return post(base(nodoId) + "/bft/interno/ronda", request, RondaBftResponse.class);
    }

    private void aplicarLocal(ConfigNodoRequest request) {
        if (request.bizantino() != null) {
            local.setBizantino(request.bizantino());
        }
        if (request.caido() != null) {
            local.setCaido(request.caido());
        }
    }

    private String base(int nodoId) {
        String url = properties.getPeers().get(nodoId);
        if (url == null || url.isBlank()) {
            throw new BftException("El nodo " + nodoId + " no tiene URL configurada",
                    HttpStatus.NOT_FOUND);
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private <T> T get(String url, Class<T> type) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(properties.getReadTimeoutMs()))
                .header("Accept", "application/json")
                .GET()
                .build();
        return enviar(request, type);
    }

    private <T> T post(String url, Object body, Class<T> type) {
        String json = body == null ? "" : JSON.writeValueAsString(body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMillis(properties.getReadTimeoutMs()))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        return enviar(request, type);
    }

    private <T> T enviar(HttpRequest request, Class<T> type) {
        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return null;
            }
            if (response.body() == null || response.body().isBlank()) {
                return null;
            }
            return JSON.readValue(response.body(), type);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception exception) {
            return null;
        }
    }
}
