package pe.edu.utp.crisol.cotizacion.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.acceso.domain.UserAccount;

import java.time.LocalDateTime;

@Entity
@Table(name = "respuesta_cotizacion")
public class RespuestaCotizacion {

    @Id
    @Column(name = "id_cotizacion")
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "id_cotizacion")
    private Cotizacion quote;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private ResponseType type;

    @Column(name = "fecha_respuesta", nullable = false)
    private LocalDateTime responseDate;

    @Size(max = 500)
    @Column(name = "comentario", length = 500)
    private String comment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private UserAccount user;

    protected RespuestaCotizacion() {
    }

    public RespuestaCotizacion(Cotizacion quote, ResponseType type, LocalDateTime responseDate,
                               String comment, UserAccount user) {
        this.quote = quote;
        this.type = type;
        this.responseDate = responseDate;
        this.comment = comment == null || comment.isBlank() ? null : comment.trim();
        this.user = user;
    }

    public Integer getId() {
        return id;
    }

    public Cotizacion getQuote() {
        return quote;
    }

    public ResponseType getType() {
        return type;
    }

    public LocalDateTime getResponseDate() {
        return responseDate;
    }

    public String getComment() {
        return comment;
    }

    public UserAccount getUser() {
        return user;
    }
}
