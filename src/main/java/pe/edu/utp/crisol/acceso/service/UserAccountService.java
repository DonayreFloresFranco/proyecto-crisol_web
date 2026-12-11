package pe.edu.utp.crisol.acceso.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Validator;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.RoleRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.web.dto.CreateUserRequest;
import pe.edu.utp.crisol.acceso.web.dto.CreatedUserResponse;
import pe.edu.utp.crisol.acceso.web.dto.UserResponse;
import pe.edu.utp.crisol.acceso.web.dto.UpdateUserRequest;

import java.util.List;
import java.util.Locale;

@Service
public class UserAccountService {

    private final UserAccountRepository users;
    private final RoleRepository roles;
    private final CorporateClientRepository clients;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordGenerator passwordGenerator;
    private final Validator validator;

    public UserAccountService(UserAccountRepository users, RoleRepository roles,
                              CorporateClientRepository clients, PasswordEncoder passwordEncoder,
                              TemporaryPasswordGenerator passwordGenerator, Validator validator) {
        this.users = users;
        this.roles = roles;
        this.clients = clients;
        this.passwordEncoder = passwordEncoder;
        this.passwordGenerator = passwordGenerator;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public List<UserResponse> list() {
        return users.findAllByOrderByFullNameAsc().stream().map(UserResponse::from).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public CreatedUserResponse create(CreateUserRequest request) {
        String email = normalizeEmail(request.correo());
        if (users.existsByEmail(email)) {
            throw new DuplicateResourceException("Ya existe un usuario con ese correo.");
        }

        boolean clientRole = request.rol() == RoleName.CLIENTE;
        if (clientRole != (request.idCliente() != null)) {
            throw new InvalidBusinessRequestException(
                    "El rol CLIENTE requiere una empresa; los demás roles no deben asociarse a ella.");
        }

        Role role = roles.findByName(request.rol())
                .orElseThrow(() -> new IllegalStateException("Falta un rol oficial en la base de datos."));
        CorporateClient client = request.idCliente() == null ? null : clients.findById(request.idCliente())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la empresa solicitada."));

        String temporaryPassword = passwordGenerator.generate();
        UserAccount user = new UserAccount(request.nombreCompleto(), email,
                passwordEncoder.encode(temporaryPassword), role, client);
        try {
            UserAccount saved = users.saveAndFlush(user);
            return new CreatedUserResponse(UserResponse.from(saved), temporaryPassword);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Ya existe un usuario con ese correo.");
        }
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public UserResponse deactivate(Integer id) {
        UserAccount user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el usuario solicitado."));
        user.deactivate();
        return UserResponse.from(users.saveAndFlush(user));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public UserResponse update(Integer id, UpdateUserRequest request) {
        UserAccount user = users.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontr\u00f3 el usuario solicitado."));
        String email = normalizeEmail(request.correo());
        if (users.existsByEmailAndIdNot(email, id)) {
            throw new DuplicateResourceException("Ya existe un usuario con ese correo.");
        }

        boolean clientRole = request.rol() == RoleName.CLIENTE;
        if (clientRole != (request.idCliente() != null)) {
            throw new InvalidBusinessRequestException(
                    "El rol CLIENTE requiere una empresa; los dem\u00e1s roles no deben asociarse a ella.");
        }

        Role role = roles.findByName(request.rol())
                .orElseThrow(() -> new IllegalStateException("Falta un rol oficial en la base de datos."));
        CorporateClient client = request.idCliente() == null ? null : clients.findById(request.idCliente())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontr\u00f3 la empresa solicitada."));
        user.updateDetails(request.nombreCompleto(), email, role, client);
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Ya existe un usuario con ese correo.");
        }
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public boolean initializeFirstAdministrator(String email, String rawPassword) {
        Role adminRole = roles.findByNameForUpdate(RoleName.ADMINISTRADOR)
                .orElseThrow(() -> new IllegalStateException("No están inicializados los roles oficiales."));

        if (users.existsAnyWithRole(RoleName.ADMINISTRADOR)) {
            return false;
        }

        String normalizedEmail = normalizeEmail(email);
        if (!validator.validate(new InitialAdminEmail(normalizedEmail)).isEmpty()) {
            throw new IllegalStateException("INITIAL_ADMIN_EMAIL no tiene un formato válido.");
        }
        int passwordBytes = rawPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
        if (passwordBytes < 12 || passwordBytes > 72) {
            throw new IllegalStateException("INITIAL_ADMIN_PASSWORD debe tener entre 12 y 72 bytes UTF-8.");
        }
        if (users.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException("El correo de inicialización ya pertenece a otra cuenta.");
        }

        UserAccount administrator = new UserAccount("Administrador del sistema", normalizedEmail,
                passwordEncoder.encode(rawPassword), adminRole, null);
        users.saveAndFlush(administrator);
        return true;
    }

    @Transactional(readOnly = true)
    public boolean hasAdministrator() {
        return users.existsAnyWithRole(RoleName.ADMINISTRADOR);
    }

    private record InitialAdminEmail(@NotBlank @Email @Size(max = 120) String value) {
    }

}
