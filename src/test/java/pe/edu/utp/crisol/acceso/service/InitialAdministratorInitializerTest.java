package pe.edu.utp.crisol.acceso.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InitialAdministratorInitializerTest {

    private static final String EMAIL = "admin@crisol.pe";
    private static final String PASSWORD = "Initial-Password-12345";

    private final UserAccountService service = mock(UserAccountService.class);

    @Test
    void reportsTheRealValidationReasonInsteadOfHidingIt() {
        when(service.hasAdministrator()).thenReturn(false);
        when(service.initializeFirstAdministrator(anyString(), anyString()))
                .thenThrow(new IllegalStateException("INITIAL_ADMIN_EMAIL no tiene un formato válido."));

        ApplicationRunner runner = runner(EMAIL, PASSWORD);

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INITIAL_ADMIN_EMAIL no tiene un formato válido.");
    }

    @Test
    void redactsPasswordsHashesAndEmailsFromUnexpectedFailures() {
        String hash = "$2a$10$" + "a".repeat(53);
        when(service.hasAdministrator()).thenReturn(false);
        when(service.initializeFirstAdministrator(anyString(), anyString()))
                .thenThrow(new IllegalStateException(
                        "Fallo al guardar " + EMAIL + " con " + PASSWORD + " y hash " + hash));

        ApplicationRunner runner = runner(EMAIL, PASSWORD);

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("***")
                .hasMessageNotContaining(PASSWORD)
                .hasMessageNotContaining(hash)
                .hasMessageNotContaining(EMAIL);
    }

    @Test
    void doesNothingWhenAnAdministratorAlreadyExists() {
        when(service.hasAdministrator()).thenReturn(true);

        assertThatCode(() -> runner(EMAIL, PASSWORD).run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
        verify(service, never()).initializeFirstAdministrator(anyString(), anyString());
    }

    @Test
    void doesNothingWhenEnvironmentValuesAreMissing() {
        when(service.hasAdministrator()).thenReturn(false);

        assertThatCode(() -> runner("", "").run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
        verify(service, never()).initializeFirstAdministrator(anyString(), anyString());
    }

    private ApplicationRunner runner(String email, String password) {
        return new InitialAdministratorInitializer().initializeFirstAdministrator(service, email, password);
    }
}
