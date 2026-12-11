package pe.edu.utp.crisol.acceso.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.regex.Pattern;

@Configuration
public class InitialAdministratorInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger(InitialAdministratorInitializer.class);

    // El motivo se registra, pero nunca se exponen credenciales, hashes ni correos.
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern BCRYPT_HASH = Pattern.compile("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");
    private static final int MAX_REASON_LENGTH = 400;

    @Bean
    ApplicationRunner initializeFirstAdministrator(
            UserAccountService userAccountService,
            @Value("${INITIAL_ADMIN_EMAIL:}") String email,
            @Value("${INITIAL_ADMIN_PASSWORD:}") String password) {
        return applicationArguments -> {
            if (userAccountService.hasAdministrator()) {
                return;
            }
            if (email.isBlank() || password.isBlank()) {
                LOGGER.warn("No existe una cuenta ADMINISTRADOR inicial. Configura INITIAL_ADMIN_EMAIL e "
                        + "INITIAL_ADMIN_PASSWORD; no se generaron credenciales predeterminadas.");
                return;
            }
            try {
                if (userAccountService.initializeFirstAdministrator(email, password)) {
                    LOGGER.info("Se inicializó la primera cuenta ADMINISTRADOR mediante variables de entorno.");
                }
            } catch (RuntimeException exception) {
                String reason = safeReason(exception, password);
                LOGGER.error("No se pudo inicializar la cuenta ADMINISTRADOR. Motivo: {}", reason);
                // Se relanza sin la causa original: su mensaje podría contener datos sensibles.
                throw new IllegalStateException(
                        "No se pudo inicializar la cuenta ADMINISTRADOR. Motivo: " + reason);
            }
        };
    }

    private static String safeReason(RuntimeException exception, String password) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            message = exception.getClass().getSimpleName();
        }
        if (password != null && !password.isBlank()) {
            message = message.replace(password, "***");
        }
        message = BCRYPT_HASH.matcher(message).replaceAll("***");
        message = EMAIL.matcher(message).replaceAll("***@***");
        if (message.length() > MAX_REASON_LENGTH) {
            message = message.substring(0, MAX_REASON_LENGTH) + "...";
        }
        return message;
    }
}
