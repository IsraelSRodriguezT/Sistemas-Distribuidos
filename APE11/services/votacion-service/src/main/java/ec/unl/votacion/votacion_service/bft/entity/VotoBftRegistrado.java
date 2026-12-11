package ec.unl.votacion.votacion_service.bft.entity;

import ec.unl.votacion.votacion_service.bft.domain.ValorVotoBft;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

/**
 * Celda de la matriz de votos origen -> destino de una ronda BFT.
 */
@Entity
@Table(name = "bft_votos")
public class VotoBftRegistrado {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ronda_id", nullable = false)
    private RondaBft ronda;

    @Column(name = "nodo_origen", nullable = false)
    private int origen;

    @Column(name = "nodo_destino", nullable = false)
    private int destino;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ValorVotoBft valor;

    @Column(nullable = false)
    private boolean bizantino;

    @Column(nullable = false)
    private boolean ausente;

    protected VotoBftRegistrado() {
    }

    public VotoBftRegistrado(
            int origen,
            int destino,
            ValorVotoBft valor,
            boolean bizantino,
            boolean ausente
    ) {
        this.origen = origen;
        this.destino = destino;
        this.valor = valor;
        this.bizantino = bizantino;
        this.ausente = ausente;
    }

    void asignarRonda(RondaBft ronda) {
        this.ronda = ronda;
    }

    public UUID getId() {
        return id;
    }

    public int getOrigen() {
        return origen;
    }

    public int getDestino() {
        return destino;
    }

    public ValorVotoBft getValor() {
        return valor;
    }

    public boolean isBizantino() {
        return bizantino;
    }

    public boolean isAusente() {
        return ausente;
    }
}
