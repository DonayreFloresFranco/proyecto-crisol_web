package pe.edu.utp.crisol.pedido.domain;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;

import java.time.LocalDateTime;

@Entity
@Table(name = "pedido_corporativo", uniqueConstraints = {
        @UniqueConstraint(name = "uk_pedido_codigo", columnNames = "codigo"),
        @UniqueConstraint(name = "uk_pedido_cotizacion", columnNames = "id_cotizacion")
})
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 20)
    private String code;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime generationDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private PedidoStatus status = PedidoStatus.GENERADO;

    @Size(max = 500)
    @Column(name = "observaciones", length = 500)
    private String observations;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cotizacion", nullable = false)
    private Cotizacion quote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_responsable", nullable = false)
    private UserAccount responsible;

    protected Pedido() {
    }

    public Pedido(String code, LocalDateTime generationDate, Cotizacion quote, UserAccount responsible) {
        this.code = code;
        this.generationDate = generationDate;
        this.quote = quote;
        this.responsible = responsible;
        this.status = PedidoStatus.GENERADO;
    }

    @PrePersist
    @PreUpdate
    private void normalize() {
        code = code == null ? null : code.trim();
        observations = blankToNull(observations);
    }

    public void startAttention(String observation) {
        transition(PedidoStatus.GENERADO, PedidoStatus.EN_ATENCION, observation);
    }

    public void finishAttention(String observation) {
        transition(PedidoStatus.EN_ATENCION, PedidoStatus.ATENDIDO, observation);
    }

    private void transition(PedidoStatus expected, PedidoStatus next, String observation) {
        if (status != expected) {
            throw new InvalidOrderTransitionException(status, next);
        }
        status = next;
        if (!isNullOrBlank(observation)) {
            String note = observation.trim();
            observations = isNullOrBlank(observations) ? note : observations + "\n" + note;
            if (observations.length() > 500) {
                throw new pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException(
                        "La observación no puede superar los 500 caracteres.");
            }
        }
    }

    private static boolean isNullOrBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String blankToNull(String value) {
        return isNullOrBlank(value) ? null : value.trim();
    }

    public Integer getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public LocalDateTime getGenerationDate() {
        return generationDate;
    }

    public PedidoStatus getStatus() {
        return status;
    }

    public String getObservations() {
        return observations;
    }

    public Cotizacion getQuote() {
        return quote;
    }

    public UserAccount getResponsible() {
        return responsible;
    }
}
