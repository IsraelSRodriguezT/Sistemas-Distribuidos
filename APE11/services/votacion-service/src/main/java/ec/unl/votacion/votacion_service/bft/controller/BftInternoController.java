package ec.unl.votacion.votacion_service.bft.controller;

import ec.unl.votacion.votacion_service.bft.client.EleccionRemotaResponse;
import ec.unl.votacion.votacion_service.bft.client.EstadoNodoRemoto;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoRequest;
import ec.unl.votacion.votacion_service.bft.client.VotoRemotoResponse;
import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.exception.BftException;
import ec.unl.votacion.votacion_service.bft.service.BftControlService;
import ec.unl.votacion.votacion_service.bft.service.RegistroNodosService;
import ec.unl.votacion.votacion_service.bft.service.RondaBftService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API interna usada exclusivamente por las réplicas para comunicarse por HTTP
 * directo (heartbeats, votos de la matriz y elección Bully).
 */
@RestController
@RequestMapping("/bft/interno")
public class BftInternoController {

    private final BftControlService local;
    private final RegistroNodosService registro;
    private final RondaBftService rondaService;

    public BftInternoController(
            BftControlService local,
            RegistroNodosService registro,
            RondaBftService rondaService
    ) {
        this.local = local;
        this.registro = registro;
        this.rondaService = rondaService;
    }

    @GetMapping("/estado")
    public EstadoNodoRemoto estado() {
        return estadoActual();
    }

    @PostMapping("/voto")
    public VotoRemotoResponse votar(@RequestBody VotoRemotoRequest request) {
        if (local.isCaido()) {
            throw new BftException("El nodo " + local.getNodoId() + " está caído (simulado)",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        ValorVotoBft valor = parsear(request.valorCanonico());
        if (local.isBizantino() && request.destinoId() != request.coordinadorId()) {
            valor = valor.opuesto();
        }
        return new VotoRemotoResponse(
                local.getNodoId(),
                request.destinoId(),
                valor.name(),
                local.isBizantino(),
                false
        );
    }

    @PostMapping("/eleccion")
    public EleccionRemotaResponse eleccion() {
        return new EleccionRemotaResponse(registro.recalcularCoordinador());
    }

    @PostMapping("/config")
    public EstadoNodoRemoto configurar(@RequestBody ConfigNodoRequest request) {
        if (request.bizantino() != null) {
            local.setBizantino(request.bizantino());
        }
        if (request.caido() != null) {
            local.setCaido(request.caido());
        }
        return estadoActual();
    }

    @PostMapping("/ronda")
    public RondaBftResponse ejecutarRonda(@RequestBody RondaBftRequest request) {
        return rondaService.ejecutarLocal(request);
    }

    private EstadoNodoRemoto estadoActual() {
        return new EstadoNodoRemoto(
                local.getNodoId(),
                local.operativo(),
                local.isBizantino(),
                local.isCaido(),
                local.getCoordinadorId()
        );
    }

    private ValorVotoBft parsear(String valor) {
        try {
            return ValorVotoBft.valueOf(valor);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new BftException("Valor de voto inválido: " + valor, HttpStatus.BAD_REQUEST);
        }
    }
}
