package ec.unl.votacion.votacion_service.bft.service;

import ec.unl.votacion.votacion_service.bft.client.BftPeerClient;
import ec.unl.votacion.votacion_service.bft.client.EstadoNodoRemoto;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro de réplicas vivas y elección de coordinador mediante el algoritmo
 * Bully: gana el nodo vivo con mayor identificador.
 */
@Service
public class RegistroNodosService {

    private final BftControlService local;
    private final BftPeerClient peerClient;

    private final Map<Integer, Boolean> vivos = new ConcurrentHashMap<>();
    private final Map<Integer, Boolean> bizantinos = new ConcurrentHashMap<>();
    private final Map<Integer, Boolean> caidos = new ConcurrentHashMap<>();

    public RegistroNodosService(BftControlService local, BftPeerClient peerClient) {
        this.local = local;
        this.peerClient = peerClient;
        for (int id : local.idsNodos()) {
            vivos.put(id, id == local.getNodoId());
            bizantinos.put(id, false);
            caidos.put(id, false);
        }
    }

    @Scheduled(
            fixedDelayString = "${bft.heartbeat-interval-ms:3000}",
            initialDelayString = "${bft.heartbeat-interval-ms:3000}"
    )
    public synchronized void latir() {
        for (int id : local.idsNodos()) {
            if (id == local.getNodoId()) {
                vivos.put(id, local.operativo());
                bizantinos.put(id, local.isBizantino());
                caidos.put(id, local.isCaido());
                continue;
            }
            EstadoNodoRemoto estado = peerClient.obtenerEstado(id);
            if (estado == null) {
                vivos.put(id, false);
                bizantinos.put(id, false);
                caidos.put(id, false);
            } else {
                vivos.put(id, estado.vivo() && !estado.caido());
                bizantinos.put(id, estado.bizantino());
                caidos.put(id, estado.caido());
            }
        }
        recalcularCoordinador();
    }

    public synchronized int recalcularCoordinador() {
        int coordinador = local.idsNodos().stream()
                .filter(this::estaVivo)
                .max(Integer::compareTo)
                .orElse(local.getNodoId());
        local.setCoordinadorId(coordinador);
        return coordinador;
    }

    public boolean estaVivo(int id) {
        if (id == local.getNodoId()) {
            return local.operativo();
        }
        return Boolean.TRUE.equals(vivos.get(id));
    }

    public boolean esBizantino(int id) {
        if (id == local.getNodoId()) {
            return local.isBizantino();
        }
        return Boolean.TRUE.equals(bizantinos.get(id));
    }

    public boolean esCaido(int id) {
        if (id == local.getNodoId()) {
            return local.isCaido();
        }
        return Boolean.TRUE.equals(caidos.get(id));
    }

    public int contarVivos() {
        return (int) local.idsNodos().stream().filter(this::estaVivo).count();
    }

    public int contarBizantinos() {
        return (int) local.idsNodos().stream().filter(this::esBizantino).count();
    }

    public int contarCaidos() {
        return (int) local.idsNodos().stream().filter(this::esCaido).count();
    }

    public int forzarEleccion() {
        for (int id : local.idsNodos()) {
            if (id != local.getNodoId()) {
                peerClient.forzarEleccion(id);
            }
        }
        latir();
        return local.getCoordinadorId();
    }
}
