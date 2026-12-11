package pe.edu.utp.crisol.acceso;

import org.springframework.test.context.DynamicPropertyRegistry;

import java.net.URI;
import java.util.Locale;

/** Shared fail-closed configuration for destructive PostgreSQL integration tests. */
public final class PostgresTestDatabase {

    private static final String DATABASE = "crisol_empresas_test";
    private static final String ENABLE_VARIABLE = "ALLOW_DESTRUCTIVE_TEST_DB";

    private PostgresTestDatabase() {
    }

    public static void configure(DynamicPropertyRegistry registry) {
        String url = required("TEST_DB_URL");
        String username = required("TEST_DB_USER");
        String password = required("TEST_DB_PASSWORD");
        if (!"true".equalsIgnoreCase(System.getenv(ENABLE_VARIABLE))) {
            throw new IllegalStateException("Configura ALLOW_DESTRUCTIVE_TEST_DB=true para habilitar las pruebas PostgreSQL destructivas.");
        }
        URI uri;
        try {
            uri = URI.create(url.substring("jdbc:".length()));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("TEST_DB_URL no es una URL PostgreSQL válida.");
        }
        String host = uri.getHost();
        String path = uri.getPath();
        if (!"postgresql".equalsIgnoreCase(uri.getScheme())
                || host == null || !isLoopback(host)
                || path == null || !path.substring(1).equalsIgnoreCase(DATABASE)
                || uri.getUserInfo() != null) {
            throw new IllegalStateException("TEST_DB_URL debe usar PostgreSQL local (localhost/loopback), sin credenciales en URL, y la base crisol_empresas_test.");
        }
        if (!"crisol_test".equalsIgnoreCase(username)) {
            throw new IllegalStateException("TEST_DB_USER debe ser el rol local dedicado crisol_test.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> username);
        registry.add("spring.datasource.password", () -> password);
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Configura " + name + " para ejecutar las pruebas PostgreSQL.");
        }
        return value.trim();
    }

    private static boolean isLoopback(String host) {
        String normalized = host.toLowerCase(Locale.ROOT);
        return normalized.equals("localhost") || normalized.equals("127.0.0.1")
                || normalized.equals("::1") || normalized.equals("[::1]");
    }

    public static void truncateBusinessTables(org.springframework.jdbc.core.JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("TRUNCATE TABLE pedido_corporativo, respuesta_cotizacion, detalle_cotizacion, "
                + "cotizacion, historial_estado, detalle_solicitud, solicitud_cotizacion, producto, "
                + "usuario, cliente_corporativo RESTART IDENTITY");
    }
}
