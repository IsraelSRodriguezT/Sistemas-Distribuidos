package ec.unl.votacion.votacion_service.bft.entity;

import ec.unl.votacion.votacion_service.bft.domain.EstadoRondaBft;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bft_rondas")
public class RondaBft {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private Long numero;

    @Column(name = "transaccion_id", length = 120)
    private String transaccionId;

    @Column(length = 300)
    private String descripcion;

    @Column(name = "eleccion_id")
    private UUID eleccionId;

    @Column(name = "candidato_id")
    private UUID candidatoId;

    @Column(name = "id_usuario")
    private UUID idUsuario;

    @Column(name = "coordinador_id", nullable = false)
    private int coordinadorId;

    @Column(name = "total_nodos", nullable = false)
    private int totalNodos;

    @Column(name = "bizantinos_declarados", nullable = false)
    private int bizantinosDeclarados;

    @Column(nullable = false)
    private int inconsistencias;

    @Column(nullable = false)
    private int ausentes;

    @Column(nullable = false)
    private int f;

    @Column(name = "quorum_requerido", nullable = false)
    private int quorumRequerido;

    @Column(name = "seguridad_valida", nullable = false)
    private boolean seguridadValida;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EstadoRondaBft estado;

    @Column(nullable = false)
    private int aprobaciones;

    @Column(nullable = false)
    private int rechazos;

    @Column(name = "valor_canonico", length = 20)
    private String valorCanonico;

    @Column(name = "motivo_validacion", length = 400)
    private String motivoValidacion;

    @Column(name = "iniciada_en", nullable = false)
    private Instant iniciadaEn;

    @Column(name = "finalizada_en", nullable = false)
    private Instant finalizadaEn;

    @Column(name = "duracion_ms", nullable = false)
    private long duracionMs;

    @OneToMany(mappedBy = "ronda", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VotoBftRegistrado> votos = new ArrayList<>();

    @OneToMany(mappedBy = "ronda", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InconsistenciaBft> inconsistenciasDetalle = new ArrayList<>();

    protected RondaBft() {
    }

    public RondaBft(
            Long numero,
            String transaccionId,
            String descripcion,
            UUID eleccionId,
            UUID candidatoId,
            UUID idUsuario,
            int coordinadorId,
            int totalNodos,
            int bizantinosDeclarados,
            int inconsistencias,
            int ausentes,
            int f,
            int quorumRequerido,
            boolean seguridadValida,
            EstadoRondaBft estado,
            int aprobaciones,
            int rechazos,
            String valorCanonico,
            String motivoValidacion,
            Instant iniciadaEn,
            Instant finalizadaEn,
            long duracionMs
    ) {
        this.numero = numero;
        this.transaccionId = transaccionId;
        this.descripcion = descripcion;
        this.eleccionId = eleccionId;
        this.candidatoId = candidatoId;
        this.idUsuario = idUsuario;
        this.coordinadorId = coordinadorId;
        this.totalNodos = totalNodos;
        this.bizantinosDeclarados = bizantinosDeclarados;
        this.inconsistencias = inconsistencias;
        this.ausentes = ausentes;
        this.f = f;
        this.quorumRequerido = quorumRequerido;
        this.seguridadValida = seguridadValida;
        this.estado = estado;
        this.aprobaciones = aprobaciones;
        this.rechazos = rechazos;
        this.valorCanonico = valorCanonico;
        this.motivoValidacion = motivoValidacion;
        this.iniciadaEn = iniciadaEn;
        this.finalizadaEn = finalizadaEn;
        this.duracionMs = duracionMs;
    }

    public void agregarVoto(VotoBftRegistrado voto) {
        voto.asignarRonda(this);
        votos.add(voto);
    }

    public void agregarInconsistencia(InconsistenciaBft inconsistencia) {
        inconsistencia.asignarRonda(this);
        inconsistenciasDetalle.add(inconsistencia);
    }

    public UUID getId() {
        return id;
    }

    public Long getNumero() {
        return numero;
    }

    public String getTransaccionId() {
        return transaccionId;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public UUID getEleccionId() {
        return eleccionId;
    }

    public UUID getCandidatoId() {
        return candidatoId;
    }

    public UUID getIdUsuario() {
        return idUsuario;
    }

    public int getCoordinadorId() {
        return coordinadorId;
    }

    public int getTotalNodos() {
        return totalNodos;
    }

    public int getBizantinosDeclarados() {
        return bizantinosDeclarados;
    }

    public int getInconsistencias() {
        return inconsistencias;
    }

    public int getAusentes() {
        return ausentes;
    }

    public int getF() {
        return f;
    }

    public int getQuorumRequerido() {
        return quorumRequerido;
    }

    public boolean isSeguridadValida() {
        return seguridadValida;
    }

    public EstadoRondaBft getEstado() {
        return estado;
    }

    public int getAprobaciones() {
        return aprobaciones;
    }

    public int getRechazos() {
        return rechazos;
    }

    public String getValorCanonico() {
        return valorCanonico;
    }

    public String getMotivoValidacion() {
        return motivoValidacion;
    }

    public Instant getIniciadaEn() {
        return iniciadaEn;
    }

    public Instant getFinalizadaEn() {
        return finalizadaEn;
    }

    public long getDuracionMs() {
        return duracionMs;
    }

    public List<VotoBftRegistrado> getVotos() {
        return votos;
    }

    public List<InconsistenciaBft> getInconsistenciasDetalle() {
        return inconsistenciasDetalle;
    }
}
