package pe.edu.utp.crisol.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Entity
@Table(name = "producto", uniqueConstraints = @UniqueConstraint(name = "uk_producto_codigo", columnNames = "codigo"))
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer id;

    @NotBlank
    @Size(max = 20)
    @Column(name = "codigo", nullable = false, length = 20)
    private String code;

    @NotBlank
    @Size(max = 200)
    @Column(name = "titulo", nullable = false, length = 200)
    private String title;

    @Size(max = 500)
    @Column(name = "descripcion", length = 500)
    private String description;

    @NotBlank
    @Size(max = 60)
    @Column(name = "categoria", nullable = false, length = 60)
    private String category;

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = 8, fraction = 2)
    @Column(name = "precio_referencial", nullable = false, precision = 10, scale = 2)
    private BigDecimal referencePrice;

    @Column(name = "disponible", nullable = false)
    private boolean available;

    protected Product() {
    }

    public Product(String code, String title, String description, String category,
                   BigDecimal referencePrice, boolean available) {
        updateDetails(code, title, description, category, referencePrice);
        this.available = available;
    }

    @PrePersist
    @PreUpdate
    private void normalizeText() {
        code = trim(code);
        title = trim(title);
        description = blankToNull(description);
        category = trim(category);
    }

    public void updateDetails(String code, String title, String description, String category,
                              BigDecimal referencePrice) {
        this.code = trim(code);
        this.title = trim(title);
        this.description = blankToNull(description);
        this.category = trim(category);
        this.referencePrice = referencePrice;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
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

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public BigDecimal getReferencePrice() {
        return referencePrice;
    }

    public boolean isAvailable() {
        return available;
    }
}
