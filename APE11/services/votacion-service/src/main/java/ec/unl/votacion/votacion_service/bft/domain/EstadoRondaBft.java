package ec.unl.votacion.votacion_service.bft.domain;

/**
 * Resultado de una ronda de consenso BFT.
 */
public enum EstadoRondaBft {

    /** El quórum aprobó la transacción y se cumplió N >= 3f + 1. */
    APROBADA,

    /** El quórum rechazó la transacción. */
    RECHAZADA,

    /** No hubo quórum suficiente o se violó la condición de seguridad. */
    SIN_CONSENSO
}
