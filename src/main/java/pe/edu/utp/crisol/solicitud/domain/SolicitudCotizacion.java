package pe.edu.utp.crisol.solicitud.domain;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.catalog.domain.Product;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "solicitud_cotizacion",
        uniqueConstraints = @UniqueConstraint(name = "uk_solicitud_codigo", columnNames = "codigo"))
public class SolicitudCotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solicitud")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 20)
    private String code;

    @Column(name = "fecha_registro", nullable = false)
    private LocalDateTime registrationDate;

    @NotNull
    @Column(name = "plazo_requerido", nullable = false)
    private LocalDate requiredBy;

    @Size(max = 500)
    @Column(name = "observaciones", length = 500)
    private String observations;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private RequestStatus status = RequestStatus.REGISTRADA;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private CorporateClient client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_registra", nullable = false)
    private UserAccount registeredBy;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleSolicitud> details = new ArrayList<>();

    protected SolicitudCotizacion() {
    }

    public SolicitudCotizacion(String code, LocalDateTime registrationDate, LocalDate requiredBy,
                               String observations, CorporateClient client, UserAccount registeredBy) {
        this.code = code;
        this.registrationDate = registrationDate;
        this.requiredBy = requiredBy;
        this.observations = blankToNull(observations);
        this.client = client;
        this.registeredBy = registeredBy;
        this.status = RequestStatus.REGISTRADA;
    }

    @PrePersist
    @PreUpdate
    private void normalize() {
        code = code == null ? null : code.trim();
        observations = blankToNull(observations);
    }

    public void addDetail(Product product, int quantity) {
        details.add(new DetalleSolicitud(this, product, quantity, null));
    }

    public void startEvaluation() {
        transition(RequestStatus.REGISTRADA, RequestStatus.EN_EVALUACION);
    }

    public void evaluate(boolean viable) {
        transition(RequestStatus.EN_EVALUACION, viable ? RequestStatus.EVALUADA : RequestStatus.INVIABLE);
    }

    public void markQuoted() {
        transition(RequestStatus.EVALUADA, RequestStatus.COTIZADA);
    }

    public void close() {
        transition(RequestStatus.COTIZADA, RequestStatus.CERRADA);
    }

    public void markInviableAfterReview() {
        if (status != RequestStatus.COTIZADA && status != RequestStatus.EN_EVALUACION) {
            throw new InvalidStateTransitionException(status, RequestStatus.INVIABLE);
        }
        status = RequestStatus.INVIABLE;
    }

    public void addAdvisorObservation(String observation) {
        observations = appendObservation("Observación del asesor: " + observation.trim(),
                "Las observaciones combinadas no pueden superar los 500 caracteres.");
    }

    public void addNonViableReason(String reason) {
        observations = appendObservation("Motivo de inviabilidad: " + reason.trim(),
                "El motivo no cabe en el campo de observaciones disponible.");
    }

    private String appendObservation(String note, String error) {
        String combined = observations == null || observations.isBlank() ? note : observations + "\n" + note;
        if (combined.length() > 500) {
            throw new pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException(error);
        }
        return combined;
    }

    private void transition(RequestStatus expected, RequestStatus next) {
        if (status != expected) {
            throw new InvalidStateTransitionException(status, next);
        }
        status = next;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Integer getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public LocalDateTime getRegistrationDate() {
        return registrationDate;
    }

    public LocalDate getRequiredBy() {
        return requiredBy;
    }

    public String getObservations() {
        return observations;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public CorporateClient getClient() {
        return client;
    }

    public UserAccount getRegisteredBy() {
        return registeredBy;
    }

    public List<DetalleSolicitud> getDetails() {
        return List.copyOf(details);
    }
}
