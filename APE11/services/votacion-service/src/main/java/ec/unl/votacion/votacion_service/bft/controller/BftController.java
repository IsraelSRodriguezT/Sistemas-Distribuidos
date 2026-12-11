package ec.unl.votacion.votacion_service.bft.controller;

import ec.unl.votacion.votacion_service.bft.dto.ConfigNodoRequest;
import ec.unl.votacion.votacion_service.bft.dto.EstadoClusterBftResponse;
import ec.unl.votacion.votacion_service.bft.dto.MetricasBftResponse;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftRequest;
import ec.unl.votacion.votacion_service.bft.dto.RondaBftResponse;
import ec.unl.votacion.votacion_service.bft.service.BftAdminService;
import ec.unl.votacion.votacion_service.bft.service.BftConsultaService;
import ec.unl.votacion.votacion_service.bft.service.RondaBftService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/bft")
public class BftController {

    private final RondaBftService rondaService;
    private final BftConsultaService consultaService;
    private final BftAdminService adminService;

    public BftController(
            RondaBftService rondaService,
            BftConsultaService consultaService,
            BftAdminService adminService
    ) {
        this.rondaService = rondaService;
        this.consultaService = consultaService;
        this.adminService = adminService;
    }

    @GetMapping("/estado")
    public EstadoClusterBftResponse estado() {
        return adminService.estado();
    }

    @GetMapping("/rondas")
    public List<RondaBftResponse> rondas() {
        return consultaService.listarRondas();
    }

    @PostMapping("/rondas")
    public RondaBftResponse ejecutarRonda(
            @Valid @RequestBody(required = false) RondaBftRequest request
    ) {
        RondaBftRequest peticion = request == null
                ? new RondaBftRequest(null, null, null, null, null)
                : request;
        return rondaService.ejecutar(peticion);
    }

    @GetMapping("/metricas")
    public MetricasBftResponse metricas() {
        return consultaService.metricas();
    }

    @PostMapping("/eleccion")
    public EstadoClusterBftResponse forzarEleccion() {
        return adminService.forzarEleccion();
    }

    @PostMapping("/nodos/{nodoId}/config")
    public EstadoClusterBftResponse configurarNodo(
            @PathVariable int nodoId,
            @RequestBody ConfigNodoRequest request
    ) {
        return adminService.configurarNodo(nodoId, request);
    }
}
