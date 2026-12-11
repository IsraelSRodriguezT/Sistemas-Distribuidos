package ec.unl.votacion.votacion_service.bft.domain;

/**
 * Valor que una réplica emite para "Aprobar Transacción" durante una ronda BFT.
 */
public enum ValorVotoBft {

    APROBAR,
    RECHAZAR,
    ABSTENCION;

    public ValorVotoBft opuesto() {
        return switch (this) {
            case APROBAR -> RECHAZAR;
            case RECHAZAR -> APROBAR;
            case ABSTENCION -> ABSTENCION;
        };
    }
}
