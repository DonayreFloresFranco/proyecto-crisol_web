package pe.edu.utp.crisol.acceso.service;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.RoleRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.web.dto.CreateUserRequest;
import pe.edu.utp.crisol.acceso.web.dto.UpdateUserRequest;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserAccountServiceTest {

    private static final String TEMPORARY_PASSWORD = "only-returned-once-4815";
    private static final ValidatorFactory VALIDATOR_FACTORY = Validation.buildDefaultValidatorFactory();

    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final CorporateClientRepository clients = mock(CorporateClientRepository.class);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final TemporaryPasswordGenerator generator = mock(TemporaryPasswordGenerator.class);
    private final UserAccountService service = new UserAccountService(
            users, roles, clients, passwordEncoder, generator,
            VALIDATOR_FACTORY.getValidator());

    @BeforeEach
    void setUp() {
        reset(users, roles, clients, generator);
        when(generator.generate()).thenReturn(TEMPORARY_PASSWORD);
        when(users.existsByEmail(any())).thenReturn(false);
    }

    @AfterAll
    static void closeValidationFactory() {
        VALIDATOR_FACTORY.close();
    }

    @Test
    void createsClientUserWithNormalizedEmailAndOnlyPersistsBcryptHash() {
        Role role = new Role(RoleName.CLIENTE);
        CorporateClient client = new CorporateClient("20123456789", "Empresa Prueba", "Educación",
                "CONTACTO@EMPRESA.PE", null, null);
        ReflectionTestUtils.setField(client, "id", 42);
        when(roles.findByName(RoleName.CLIENTE)).thenReturn(Optional.of(role));
        when(clients.findById(42)).thenReturn(Optional.of(client));
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.create(new CreateUserRequest(
                " Ana Cliente ", " ANA@EMPRESA.PE ", RoleName.CLIENTE, 42));

        assertThat(result.usuario().correo()).isEqualTo("ana@empresa.pe");
        assertThat(result.usuario().rol()).isEqualTo(RoleName.CLIENTE);
        assertThat(result.usuario().idCliente()).isEqualTo(42);
        assertThat(result.contrasenaTemporal()).isEqualTo(TEMPORARY_PASSWORD);
        org.mockito.ArgumentCaptor<UserAccount> captor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(captor.capture());
        UserAccount stored = captor.getValue();
        assertThat(stored.getPasswordHash()).isNotEqualTo(TEMPORARY_PASSWORD);
        assertThat(passwordEncoder.matches(TEMPORARY_PASSWORD, stored.getPasswordHash())).isTrue();
        assertThat(stored.getPasswordHash()).startsWith("$2");
    }

    @Test
    void rejectsCompanyForNonClientAndDoesNotPersistUser() {
        assertThatThrownBy(() -> service.create(new CreateUserRequest(
                "Asesor Prueba", "asesor@crisol.pe", RoleName.ASESOR, 42)))
                .isInstanceOf(InvalidBusinessRequestException.class);

        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void rejectsClientWithoutCompany() {
        assertThatThrownBy(() -> service.create(new CreateUserRequest(
                "Cliente Prueba", "cliente@empresa.pe", RoleName.CLIENTE, null)))
                .isInstanceOf(InvalidBusinessRequestException.class);

        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void rejectsDuplicateNormalizedEmail() {
        when(users.existsByEmail("ana@empresa.pe")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateUserRequest(
                "Ana", " ANA@EMPRESA.PE ", RoleName.ASESOR, null)))
                .isInstanceOf(DuplicateResourceException.class);

        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void updatesUserDetailsAndRoleWithoutChangingPasswordHash() {
        Role oldRole = new Role(RoleName.ASESOR);
        Role clientRole = new Role(RoleName.CLIENTE);
        CorporateClient client = new CorporateClient("20123456789", "Empresa", "Educaci\u00f3n",
                "contacto@empresa.pe", null, null);
        ReflectionTestUtils.setField(client, "id", 42);
        UserAccount account = new UserAccount("Asesor", "asesor@crisol.pe", "$2a$existing-hash",
                oldRole, null);
        ReflectionTestUtils.setField(account, "id", 17);
        when(users.findById(17)).thenReturn(Optional.of(account));
        when(users.existsByEmailAndIdNot("cliente@empresa.pe", 17)).thenReturn(false);
        when(roles.findByName(RoleName.CLIENTE)).thenReturn(Optional.of(clientRole));
        when(clients.findById(42)).thenReturn(Optional.of(client));
        when(users.saveAndFlush(account)).thenReturn(account);

        var result = service.update(17, new UpdateUserRequest(" Ana Cliente ", " ANA@EMPRESA.PE ",
                RoleName.CLIENTE, 42));

        assertThat(result.nombreCompleto()).isEqualTo("Ana Cliente");
        assertThat(result.correo()).isEqualTo("ana@empresa.pe");
        assertThat(result.rol()).isEqualTo(RoleName.CLIENTE);
        assertThat(result.idCliente()).isEqualTo(42);
        assertThat(account.getPasswordHash()).isEqualTo("$2a$existing-hash");
        assertThat(account.getRole()).isSameAs(clientRole);
        assertThat(account.getClient()).isSameAs(client);
    }

    @Test
    void rejectsInvalidUserUpdateAssignmentsAndDuplicateEmail() {
        UserAccount account = new UserAccount("Asesor", "asesor@crisol.pe", "hash",
                new Role(RoleName.ASESOR), null);
        ReflectionTestUtils.setField(account, "id", 17);
        when(users.findById(17)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.update(17,
                new UpdateUserRequest("Asesor", "asesor@crisol.pe", RoleName.CLIENTE, null)))
                .isInstanceOf(InvalidBusinessRequestException.class);
        verify(users, never()).saveAndFlush(any(UserAccount.class));

        when(users.existsByEmailAndIdNot("otro@empresa.pe", 17)).thenReturn(true);
        assertThatThrownBy(() -> service.update(17,
                new UpdateUserRequest("Cliente", "otro@empresa.pe", RoleName.ASESOR, null)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void rejectsUpdateForMissingUser() {
        assertThatThrownBy(() -> service.update(999,
                new UpdateUserRequest("Ana", "ana@empresa.pe", RoleName.ASESOR, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void initializesOnlyOneAdministratorAndStoresOnlyItsBcryptHash() {
        Role role = new Role(RoleName.ADMINISTRADOR);
        when(roles.findByNameForUpdate(RoleName.ADMINISTRADOR)).thenReturn(Optional.of(role));
        when(users.existsAnyWithRole(RoleName.ADMINISTRADOR)).thenReturn(false, true);
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.initializeFirstAdministrator(" FIRST.ADMIN@CRISOL.PE ", "A-strong-first-admin-Password-1"))
                .isTrue();
        org.mockito.ArgumentCaptor<UserAccount> captor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("first.admin@crisol.pe");
        assertThat(passwordEncoder.matches("A-strong-first-admin-Password-1",
                captor.getValue().getPasswordHash())).isTrue();

        assertThat(service.initializeFirstAdministrator("other@crisol.pe", "A-strong-first-admin-Password-2"))
                .isFalse();
        verify(users).saveAndFlush(any(UserAccount.class));
    }

    @Test
    void doesNotAllowAnUnsafeInitialPassword() {
        when(roles.findByNameForUpdate(RoleName.ADMINISTRADOR))
                .thenReturn(Optional.of(new Role(RoleName.ADMINISTRADOR)));
        when(users.existsAnyWithRole(RoleName.ADMINISTRADOR)).thenReturn(false);

        assertThatThrownBy(() -> service.initializeFirstAdministrator("admin@crisol.pe", "short"))
                .isInstanceOf(IllegalStateException.class);
        verify(users, never()).saveAndFlush(any(UserAccount.class));
    }
}
