package pe.edu.utp.crisol.acceso.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatabaseUserDetailsServiceTest {

    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final DatabaseUserDetailsService service = new DatabaseUserDetailsService(users);

    @Test
    void normalizesEmailAndProvidesRoleAuthorityForActiveAccount() {
        UserAccount account = new UserAccount("Asesora", "ana@empresa.pe", "$2a$hash",
                new Role(RoleName.ASESOR), null);
        when(users.findByEmail("ana@empresa.pe")).thenReturn(Optional.of(account));

        UserPrincipal principal = (UserPrincipal) service.loadUserByUsername(" ANA@EMPRESA.PE ");

        verify(users).findByEmail("ana@empresa.pe");
        assertThat(principal.isEnabled()).isTrue();
        assertThat(principal.getAuthorities()).extracting("authority").containsExactly("ROLE_ASESOR");
    }

    @Test
    void marksDeactivatedAccountDisabled() {
        UserAccount account = new UserAccount("Asesor", "asesor@crisol.pe", "$2a$hash",
                new Role(RoleName.ASESOR), null);
        account.deactivate();
        when(users.findByEmail("asesor@crisol.pe")).thenReturn(Optional.of(account));

        UserPrincipal principal = (UserPrincipal) service.loadUserByUsername("asesor@crisol.pe");

        assertThat(principal.isEnabled()).isFalse();
        assertThat(principal.estado()).isEqualTo(AccountStatus.INACTIVO);
    }

    @Test
    void doesNotRevealWhetherAnEmailExists() {
        when(users.findByEmail("missing@crisol.pe")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("missing@crisol.pe"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessage("Credenciales no válidas.");
    }
}
