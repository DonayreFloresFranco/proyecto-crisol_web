package pe.edu.utp.crisol.cotizacion.domain;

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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cotizacion", uniqueConstraints = {
        @UniqueConstraint(name = "uk_cotizacion_solicitud_version", columnNames = {"id_solicitud", "version"}),
        @UniqueConstraint(name = "uk_cotizacion_codigo", columnNames = "codigo")
})
public class Cotizacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cotizacion")
    private Integer id;

    @Column(name = "codigo", nullable = false, length = 20)
    private String code;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime issueDate;

    @Column(name = "fecha_vigencia", nullable = false)
    private LocalDate validityDate;

    @Size(max = 500)
    @Column(name = "condiciones", length = 500)
    private String conditions;

    @Column(name = "plazo_entrega_dias", nullable = false)
    private int deliveryTermDays;

    @Column(name = "subtotal", nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "igv", nullable = false, precision = 12, scale = 2)
    private BigDecimal igv = BigDecimal.ZERO;

    @Column(name = "total", nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 30)
    private QuoteStatus status = QuoteStatus.BORRADOR;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudCotizacion request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario_asesor", nullable = false)
    private UserAccount advisor;

    @OneToMany(mappedBy = "quote", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DetalleCotizacion> details = new ArrayList<>();

    @OneToOne(mappedBy = "quote", cascade = CascadeType.ALL, orphanRemoval = true)
    private RespuestaCotizacion response;

    protected Cotizacion() {
    }

    public Cotizacion(String code, int version, LocalDateTime issueDate, LocalDate validityDate,
                      String conditions, int deliveryTermDays, SolicitudCotizacion request, UserAccount advisor) {
        this.code = code;
        this.version = version;
        this.issueDate = issueDate;
        this.validityDate = validityDate;
        this.conditions = blankToNull(conditions);
        this.deliveryTermDays = deliveryTermDays;
        this.request = request;
        this.advisor = advisor;
        this.status = QuoteStatus.BORRADOR;
    }

    @PrePersist
    @PreUpdate
    private void normalize() {
        code = code == null ? null : code.trim();
        conditions = blankToNull(conditions);
    }

    public void addDetail(Product product, int quantity, BigDecimal unitPrice) {
        details.add(new DetalleCotizacion(this, product, quantity, unitPrice));
    }

    public void calculateTotals(BigDecimal taxRate) {
        subtotal = details.stream()
                .map(DetalleCotizacion::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        igv = subtotal.multiply(taxRate).setScale(2, RoundingMode.HALF_UP);
        total = subtotal.add(igv).setScale(2, RoundingMode.HALF_UP);
    }

    public void send() {
        transition(QuoteStatus.BORRADOR, QuoteStatus.ENVIADA);
    }

    public void replace() {
        transition(QuoteStatus.CAMBIOS_SOLICITADOS, QuoteStatus.REEMPLAZADA);
    }

    public void markAccepted() {
        transition(QuoteStatus.ENVIADA, QuoteStatus.ACEPTADA);
    }

    public void markRejected() {
        transition(QuoteStatus.ENVIADA, QuoteStatus.RECHAZADA);
    }

    public void markChangesRequested() {
        transition(QuoteStatus.ENVIADA, QuoteStatus.CAMBIOS_SOLICITADOS);
    }

    public void expire() {
        transition(QuoteStatus.ENVIADA, QuoteStatus.VENCIDA);
    }

    public void setResponse(RespuestaCotizacion answer) {
        if (response != null) {
            throw new InvalidQuoteTransitionException("Esta versión ya tiene una respuesta registrada.");
        }
        response = answer;
    }

    public void updateDraft(LocalDate validityDate, String conditions, int deliveryTermDays) {
        if (status != QuoteStatus.BORRADOR) {
            throw new InvalidQuoteTransitionException(status, QuoteStatus.BORRADOR);
        }
        this.validityDate = validityDate;
        this.conditions = blankToNull(conditions);
        this.deliveryTermDays = deliveryTermDays;
    }

    private void transition(QuoteStatus expected, QuoteStatus next) {
        if (status != expected) {
            throw new InvalidQuoteTransitionException(status, next);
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

    public int getVersion() {
        return version;
    }

    public LocalDateTime getIssueDate() {
        return issueDate;
    }

    public LocalDate getValidityDate() {
        return validityDate;
    }

    public String getConditions() {
        return conditions;
    }

    public int getDeliveryTermDays() {
        return deliveryTermDays;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getIgv() {
        return igv;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public QuoteStatus getStatus() {
        return status;
    }

    public SolicitudCotizacion getRequest() {
        return request;
    }

    public UserAccount getAdvisor() {
        return advisor;
    }

    public List<DetalleCotizacion> getDetails() {
        return List.copyOf(details);
    }

    public RespuestaCotizacion getResponse() {
        return response;
    }
}
