package ec.unl.votacion.votacion_service.bft.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Inconsistencia detectada cuando un nodo envía votos distintos a destinos distintos.
 */
@Entity
@Table(name = "bft_inconsistencias")
public class InconsistenciaBft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ronda_id", nullable = false)
    private RondaBft ronda;

    @Column(name = "nodo_origen", nullable = false)
    private int nodoOrigen;

    @Column(nullable = false, length = 300)
    private String detalle;

    @Column(name = "detectada_en", nullable = false)
    private Instant detectadaEn;

    protected InconsistenciaBft() {
    }

    public InconsistenciaBft(int nodoOrigen, String detalle, Instant detectadaEn) {
        this.nodoOrigen = nodoOrigen;
        this.detalle = detalle;
        this.detectadaEn = detectadaEn;
    }

    void asignarRonda(RondaBft ronda) {
        this.ronda = ronda;
    }

    public UUID getId() {
        return id;
    }

    public int getNodoOrigen() {
        return nodoOrigen;
    }

    public String getDetalle() {
        return detalle;
    }

    public Instant getDetectadaEn() {
        return detectadaEn;
    }
}
