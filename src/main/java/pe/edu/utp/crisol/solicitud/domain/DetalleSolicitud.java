package pe.edu.utp.crisol.solicitud.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.catalog.domain.Product;

@Entity
@Table(name = "detalle_solicitud")
public class DetalleSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_detalle_solicitud")
    private Integer id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_solicitud", nullable = false)
    private SolicitudCotizacion request;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Product product;

    @Positive
    @Column(name = "cantidad", nullable = false)
    private int quantity;

    @Size(max = 200)
    @Column(name = "observacion", length = 200)
    private String observation;

    protected DetalleSolicitud() {
    }

    DetalleSolicitud(SolicitudCotizacion request, Product product, int quantity, String observation) {
        this.request = request;
        this.product = product;
        this.quantity = quantity;
        this.observation = observation;
    }

    public Integer getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getObservation() {
        return observation;
    }
}
