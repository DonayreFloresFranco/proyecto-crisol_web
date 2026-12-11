package pe.edu.utp.crisol.acceso.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

@Entity
@Table(name = "cliente_corporativo")
public class CorporateClient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_cliente")
    private Integer id;

    @NotBlank
    @Pattern(regexp = "\\d{11}")
    @Column(name = "ruc", nullable = false, unique = true, length = 11)
    private String taxId;

    @NotBlank
    @Size(max = 150)
    @Column(name = "razon_social", nullable = false, length = 150)
    private String businessName;

    @NotBlank
    @Size(max = 80)
    @Column(name = "sector", nullable = false, length = 80)
    private String sector;

    @NotBlank
    @Email
    @Size(max = 120)
    @Column(name = "correo_contacto", nullable = false, length = 120)
    private String contactEmail;

    @Size(max = 20)
    @Column(name = "telefono", length = 20)
    private String phone;

    @Size(max = 200)
    @Column(name = "direccion", length = 200)
    private String address;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 15)
    private AccountStatus status = AccountStatus.ACTIVO;

    protected CorporateClient() {
    }

    public CorporateClient(String taxId, String businessName, String sector, String contactEmail,
                           String phone, String address) {
        this.taxId = taxId == null ? null : taxId.trim();
        this.businessName = businessName == null ? null : businessName.trim();
        this.sector = sector == null ? null : sector.trim();
        this.contactEmail = normalizeEmail(contactEmail);
        this.phone = trimToNull(phone);
        this.address = trimToNull(address);
        this.status = AccountStatus.ACTIVO;
    }

    @PrePersist
    @PreUpdate
    private void normalizeValues() {
        taxId = taxId == null ? null : taxId.trim();
        businessName = businessName == null ? null : businessName.trim();
        sector = sector == null ? null : sector.trim();
        contactEmail = normalizeEmail(contactEmail);
        phone = trimToNull(phone);
        address = trimToNull(address);
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public void updateDetails(String taxId, String businessName, String sector, String contactEmail,
                              String phone, String address) {
        this.taxId = taxId == null ? null : taxId.trim();
        this.businessName = businessName == null ? null : businessName.trim();
        this.sector = sector == null ? null : sector.trim();
        this.contactEmail = normalizeEmail(contactEmail);
        this.phone = trimToNull(phone);
        this.address = trimToNull(address);
    }

    public void deactivate() {
        status = AccountStatus.INACTIVO;
    }

    public Integer getId() {
        return id;
    }

    public String getTaxId() {
        return taxId == null ? null : taxId.trim();
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getSector() {
        return sector;
    }

    public String getContactEmail() {
        return contactEmail;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public AccountStatus getStatus() {
        return status;
    }
}
