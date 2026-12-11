package pe.edu.utp.crisol.acceso.domain;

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
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Locale;

@Entity
@Table(name = "usuario", uniqueConstraints = @UniqueConstraint(name = "uk_usuario_correo", columnNames = "correo"))
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer id;

    @NotBlank
    @Size(max = 120)
    @Column(name = "nombre_completo", nullable = false, length = 120)
    private String fullName;

    @NotBlank
    @Email
    @Size(max = 120)
    @Column(name = "correo", nullable = false, length = 120)
    private String email;

    @NotBlank
    @Column(name = "contrasena_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 15)
    private AccountStatus status = AccountStatus.ACTIVO;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_rol", nullable = false)
    private Role role;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_cliente")
    private CorporateClient client;

    protected UserAccount() {
    }

    public UserAccount(String fullName, String email, String passwordHash, Role role, CorporateClient client) {
        this.fullName = fullName == null ? null : fullName.trim();
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.role = role;
        this.client = client;
        this.status = AccountStatus.ACTIVO;
        validateClientAssignment();
    }

    @PrePersist
    @PreUpdate
    private void normalizeAndValidate() {
        fullName = fullName == null ? null : fullName.trim();
        email = normalizeEmail(email);
        validateClientAssignment();
    }

    private void validateClientAssignment() {
        if (role != null && ((role.getName() == RoleName.CLIENTE) != (client != null))) {
            throw new IllegalArgumentException("Solo el rol CLIENTE puede asociarse a una empresa y debe tenerla.");
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    public void deactivate() {
        status = AccountStatus.INACTIVO;
    }

    public void updateDetails(String fullName, String email, Role role, CorporateClient client) {
        this.fullName = fullName == null ? null : fullName.trim();
        this.email = normalizeEmail(email);
        this.role = role;
        this.client = client;
        validateClientAssignment();
    }

    public Integer getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Role getRole() {
        return role;
    }

    public CorporateClient getClient() {
        return client;
    }
}
