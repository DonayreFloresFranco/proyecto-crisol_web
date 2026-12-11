package pe.edu.utp.crisol.solicitud;

import pe.edu.utp.crisol.acceso.PostgresTestDatabase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.RoleRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"INITIAL_ADMIN_EMAIL=", "INITIAL_ADMIN_PASSWORD="})
class RequestsIntegrationIT {

    private static final String CLIENT_EMAIL = "p3.client@empresa.test";
    private static final String CLIENT_PASSWORD = "P3-client-Password-4815";
    private static final String ADVISOR_EMAIL = "p3.advisor@crisol.test";
    private static final String ADVISOR_PASSWORD = "P3-advisor-Password-4815";
    private static final String OTHER_CLIENT_EMAIL = "p3.other@otraempresa.test";
    private static final String OTHER_CLIENT_PASSWORD = "P3-other-Password-4815";

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UserAccountRepository users;
    @Autowired
    private CorporateClientRepository clients;
    @Autowired
    private RoleRepository roles;
    @Autowired
    private ProductRepository products;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void configureDedicatedPostgresTestDatabase(DynamicPropertyRegistry registry) {
        PostgresTestDatabase.configure(registry);
    }

    @BeforeEach
    void resetDedicatedTestData() {
        PostgresTestDatabase.truncateBusinessTables(jdbcTemplate);
        CorporateClient company = clients.saveAndFlush(new CorporateClient("20123456789", "Empresa Cliente",
                "Educación", "contacto@empresa.test", null, null));
        CorporateClient otherCompany = clients.saveAndFlush(new CorporateClient("20987654321", "Otra Empresa",
                "Educación", "contacto@otraempresa.test", null, null));
        Role clientRole = roles.findByName(RoleName.CLIENTE).orElseThrow();
        Role advisorRole = roles.findByName(RoleName.ASESOR).orElseThrow();
        users.saveAndFlush(new UserAccount("Cliente P3", CLIENT_EMAIL, passwordEncoder.encode(CLIENT_PASSWORD),
                clientRole, company));
        users.saveAndFlush(new UserAccount("Otro Cliente", OTHER_CLIENT_EMAIL,
                passwordEncoder.encode(OTHER_CLIENT_PASSWORD), clientRole, otherCompany));
        users.saveAndFlush(new UserAccount("Asesora P3", ADVISOR_EMAIL, passwordEncoder.encode(ADVISOR_PASSWORD),
                advisorRole, null));
        products.saveAndFlush(new Product("LIB-P3-1", "Libro P3", null, "Literatura",
                new BigDecimal("25.00"), true));
        products.saveAndFlush(new Product("LIB-P3-2", "Libro sin disponibilidad", null, "Literatura",
                new BigDecimal("15.00"), false));
    }

    @Test
    void clientRegistersRequestForItsOwnCompanyAndHistoryRecordsInitialState() throws Exception {
        HttpClient client = login(CLIENT_EMAIL, CLIENT_PASSWORD);

        HttpResponse<String> created = post(client, "/api/v1/requests", """
                {"productos":[{"idProducto":1,"cantidad":2},{"idProducto":1,"cantidad":3}],
                 "plazoRequerido":"2026-12-31","observaciones":"Solicitud de prueba"}
                """);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode request = objectMapper.readTree(created.body());
        assertThat(request.path("codigo").asText()).startsWith("SOL-");
        assertThat(request.path("estado").asText()).isEqualTo("REGISTRADA");
        assertThat(request.path("idCliente").asInt()).isEqualTo(1);
        assertThat(request.path("productos")).hasSize(2);
        assertThat(request.has("id_cliente_enviado")).isFalse();

        Integer requestId = request.path("idSolicitud").asInt();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM detalle_solicitud WHERE id_solicitud = ?", Integer.class, requestId)).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado_nuevo FROM historial_estado WHERE tipo_entidad = 'SOLICITUD' AND id_entidad = ?",
                String.class, requestId)).isEqualTo("REGISTRADA");
    }

    @Test
    void rejectsUnavailableProductsAndNonPositiveQuantities() throws Exception {
        HttpClient client = login(CLIENT_EMAIL, CLIENT_PASSWORD);

        HttpResponse<String> unavailable = post(client, "/api/v1/requests", """
                {"productos":[{"idProducto":2,"cantidad":1}],"plazoRequerido":"2026-12-31"}
                """);
        HttpResponse<String> zeroQuantity = post(client, "/api/v1/requests", """
                {"productos":[{"idProducto":1,"cantidad":0}],"plazoRequerido":"2026-12-31"}
                """);
        assertThat(unavailable.statusCode()).isEqualTo(400);
        assertThat(zeroQuantity.statusCode()).isEqualTo(400);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM solicitud_cotizacion", Long.class)).isZero();
    }

    @Test
    void advisorCanRunTheWholeEvaluationFlowAndEventsArePersisted() throws Exception {
        HttpClient client = login(CLIENT_EMAIL, CLIENT_PASSWORD);
        JsonNode created = objectMapper.readTree(post(client, "/api/v1/requests", """
                {"productos":[{"idProducto":1,"cantidad":4}],"plazoRequerido":"2026-12-31"}
                """).body());
        int requestId = created.path("idSolicitud").asInt();

        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);
        assertThat(get(advisor, "/api/v1/requests").statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(get(advisor, "/api/v1/requests/" + requestId).body())
                .path("razonSocial").asText()).isEqualTo("Empresa Cliente");

        JsonNode evaluating = objectMapper.readTree(post(advisor,
                "/api/v1/requests/" + requestId + "/start-evaluation", "{}").body());
        assertThat(evaluating.path("estado").asText()).isEqualTo("EN_EVALUACION");

        HttpResponse<String> invalidObservationState = post(client,
                "/api/v1/requests/" + requestId + "/observations", "{\"observacion\":\"Intento del cliente\"}");
        assertThat(invalidObservationState.statusCode()).isEqualTo(403);

        JsonNode observed = objectMapper.readTree(post(advisor,
                "/api/v1/requests/" + requestId + "/observations", "{\"observacion\":\"Falta el plazo\"}").body());
        assertThat(observed.path("estado").asText()).isEqualTo("EN_EVALUACION");
        assertThat(observed.path("observaciones").asText()).contains("Falta el plazo");

        JsonNode evaluated = objectMapper.readTree(post(advisor,
                "/api/v1/requests/" + requestId + "/evaluate", "{\"viable\":true}").body());
        assertThat(evaluated.path("estado").asText()).isEqualTo("EVALUADA");

        assertThat(jdbcTemplate.queryForList(
                "SELECT estado_anterior, estado_nuevo FROM historial_estado "
                        + "WHERE id_entidad = ? ORDER BY id_historial", requestId))
                .hasSize(3)
                .extracting(row -> row.get("estado_nuevo"))
                .containsExactly("REGISTRADA", "EN_EVALUACION", "EVALUADA");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM historial_estado WHERE estado_anterior IS NULL",
                Long.class)).isEqualTo(1L);
    }

    @Test
    void crossCompanyReadIsDeniedAndRolesAreIsolated() throws Exception {
        HttpClient client = login(CLIENT_EMAIL, CLIENT_PASSWORD);
        HttpClient otherClient = login(OTHER_CLIENT_EMAIL, OTHER_CLIENT_PASSWORD);
        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);

        int requestId = objectMapper.readTree(post(client, "/api/v1/requests", """
                {"productos":[{"idProducto":1,"cantidad":1}],"plazoRequerido":"2026-12-31"}
                """).body()).path("idSolicitud").asInt();

        assertThat(get(otherClient, "/api/v1/requests").statusCode()).isEqualTo(403);
        assertThat(get(otherClient, "/api/v1/requests/" + requestId).statusCode()).isEqualTo(403);
        assertThat(post(otherClient, "/api/v1/requests/" + requestId + "/start-evaluation", "{}").statusCode())
                .isEqualTo(403);
        assertThat(get(httpClient(), "/api/v1/requests").statusCode()).isEqualTo(401);
        assertThat(get(advisor, "/api/v1/requests/" + requestId).statusCode()).isEqualTo(200);
    }

    private HttpClient login(String email, String password) throws Exception {
        HttpClient client = httpClient();
        HttpResponse<String> response = post(client, "/api/v1/auth/login",
                objectMapper.writeValueAsString(Map.of("correo", email, "contrasena", password)));
        assertThat(response.statusCode()).isEqualTo(200);
        return client;
    }

    private HttpClient httpClient() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).build();
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        return client.send(HttpRequest.newBuilder(uri(path)).GET().header("Accept", "application/json").build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(HttpClient client, String path, String body) throws Exception {
        JsonNode csrf = objectMapper.readTree(get(client, "/api/v1/auth/csrf").body());
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header(csrf.path("headerName").asText(), csrf.path("token").asText())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
