package pe.edu.utp.crisol.cotizacion;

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
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.RoleRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"INITIAL_ADMIN_EMAIL=", "INITIAL_ADMIN_PASSWORD="})
class QuotesIntegrationIT {

    private static final String CLIENT_EMAIL = "p4.client@empresa.test";
    private static final String CLIENT_PASSWORD = "P4-client-Password-4815";
    private static final String OTHER_EMAIL = "p4.other@otraempresa.test";
    private static final String OTHER_PASSWORD = "P4-other-Password-4815";
    private static final String ADVISOR_EMAIL = "p4.advisor@crisol.test";
    private static final String ADVISOR_PASSWORD = "P4-advisor-Password-4815";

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
    private SolicitudCotizacionRepository requests;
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
        CorporateClient other = clients.saveAndFlush(new CorporateClient("20987654321", "Otra Empresa",
                "Educación", "contacto@otraempresa.test", null, null));
        UserAccount client = users.saveAndFlush(new UserAccount("Cliente P4", CLIENT_EMAIL,
                passwordEncoder.encode(CLIENT_PASSWORD), roles.findByName(RoleName.CLIENTE).orElseThrow(), company));
        users.saveAndFlush(new UserAccount("Otro Cliente", OTHER_EMAIL,
                passwordEncoder.encode(OTHER_PASSWORD), roles.findByName(RoleName.CLIENTE).orElseThrow(), other));
        users.saveAndFlush(new UserAccount("Asesora P4", ADVISOR_EMAIL,
                passwordEncoder.encode(ADVISOR_PASSWORD), roles.findByName(RoleName.ASESOR).orElseThrow(), null));

        Product product = products.saveAndFlush(new Product("LIB-P4-1", "Libro P4", null, "Literatura",
                new BigDecimal("50.00"), true));
        SolicitudCotizacion request = new SolicitudCotizacion("SOL-P4-0000000001", LocalDateTime.now(),
                LocalDate.now().plusDays(20), null, company, client);
        request.startEvaluation();
        request.evaluate(true);
        request.addDetail(product, 2);
        requests.saveAndFlush(request);
    }

    @Test
    void fullFlowFromEvaluatedRequestToAcceptedQuoteWorkingWithRealPostgres() throws Exception {
        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);
        JsonNode evaluated = objectMapper.readTree(get(advisor, "/api/v1/quotes/requests/evaluated").body());
        assertThat(evaluated).hasSize(1);
        int requestId = evaluated.get(0).path("idSolicitud").asInt();

        HttpResponse<String> createdResponse = post(advisor, "/api/v1/quotes", quoteBody(requestId, "50.00"));
        assertThat(createdResponse.statusCode()).isEqualTo(201);
        JsonNode draft = objectMapper.readTree(createdResponse.body());
        int quoteId = draft.path("idCotizacion").asInt();
        assertThat(draft.path("subtotal").decimalValue()).isEqualByComparingTo("100.00");
        assertThat(draft.path("igv").decimalValue()).isEqualByComparingTo("18.00");
        assertThat(draft.path("total").decimalValue()).isEqualByComparingTo("118.00");
        assertThat(draft.path("estado").asText()).isEqualTo("BORRADOR");

        HttpResponse<String> sentResponse = post(advisor, "/api/v1/quotes/" + quoteId + "/send", "{}");
        assertThat(sentResponse.statusCode()).as(sentResponse.body()).isEqualTo(200);
        assertThat(objectMapper.readTree(sentResponse.body()).path("estado").asText()).isEqualTo("ENVIADA");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado FROM solicitud_cotizacion WHERE id_solicitud = ?", String.class, requestId))
                .isEqualTo("COTIZADA");

        HttpClient customer = login(CLIENT_EMAIL, CLIENT_PASSWORD);
        JsonNode mine = objectMapper.readTree(get(customer, "/api/v1/quotes/mine").body());
        assertThat(mine).hasSize(1);
        assertThat(objectMapper.readTree(get(customer, "/api/v1/quotes/mine/" + quoteId).body())
                .path("total").decimalValue()).isEqualByComparingTo("118.00");

        HttpResponse<String> changes = post(customer, "/api/v1/quotes/" + quoteId + "/respond",
                "{\"accion\":\"SOLICITAR_CAMBIOS\",\"comentario\":\"Revisar el plazo\"}");
        assertThat(changes.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(changes.body()).path("estado").asText()).isEqualTo("CAMBIOS_SOLICITADOS");
        assertThat(post(customer, "/api/v1/quotes/" + quoteId + "/respond", "{\"accion\":\"ACEPTAR\"}")
                .statusCode()).isEqualTo(400);

        assertThat(objectMapper.readTree(get(advisor, "/api/v1/quotes/change-requests").body())).hasSize(1);
        HttpResponse<String> versionResponse = post(advisor, "/api/v1/quotes/" + quoteId + "/versions",
                quoteBody(requestId, "45.00"));
        assertThat(versionResponse.statusCode()).as(versionResponse.body()).isEqualTo(201);
        JsonNode newVersion = objectMapper.readTree(versionResponse.body());
        assertThat(newVersion.path("version").asInt()).isEqualTo(2);
        assertThat(newVersion.path("estado").asText()).isEqualTo("BORRADOR");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado FROM cotizacion WHERE id_cotizacion = ?", String.class, quoteId))
                .isEqualTo("REEMPLAZADA");

        int secondId = newVersion.path("idCotizacion").asInt();
        HttpResponse<String> resent = post(advisor, "/api/v1/quotes/" + secondId + "/send", "{}");
        assertThat(resent.statusCode()).as(resent.body()).isEqualTo(200);
        HttpResponse<String> accepted = post(customer, "/api/v1/quotes/" + secondId + "/respond",
                "{\"accion\":\"ACEPTAR\"}");
        assertThat(accepted.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(accepted.body()).path("estado").asText()).isEqualTo("ACEPTADA");

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM respuesta_cotizacion WHERE id_cotizacion = ? AND tipo = 'SOLICITUD_CAMBIOS'",
                Long.class, quoteId)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM respuesta_cotizacion WHERE id_cotizacion = ? AND tipo = 'ACEPTACION'",
                Long.class, secondId)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM respuesta_cotizacion", Long.class)).isEqualTo(2L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM historial_estado WHERE tipo_entidad = 'SOLICITUD' "
                        + "AND id_entidad = ? AND estado_anterior = 'EVALUADA' AND estado_nuevo = 'COTIZADA'",
                Long.class, requestId)).isEqualTo(1L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM historial_estado WHERE tipo_entidad = 'COTIZACION'", Long.class))
                .isEqualTo(7L);
    }

    @Test
    void rejectedQuoteClosesRequestAndExpiredOrForeignQuotesCannotBeAnswered() throws Exception {
        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);
        int requestId = objectMapper.readTree(get(advisor, "/api/v1/quotes/requests/evaluated").body())
                .get(0).path("idSolicitud").asInt();
        int quoteId = objectMapper.readTree(post(advisor, "/api/v1/quotes", quoteBody(requestId, "50.00")).body())
                .path("idCotizacion").asInt();
        post(advisor, "/api/v1/quotes/" + quoteId + "/send", "{}");

        HttpClient other = login(OTHER_EMAIL, OTHER_PASSWORD);
        assertThat(get(other, "/api/v1/quotes/mine/" + quoteId).statusCode()).isEqualTo(404);
        assertThat(post(other, "/api/v1/quotes/" + quoteId + "/respond", "{\"accion\":\"ACEPTAR\"}")
                .statusCode()).isEqualTo(404);

        HttpClient customer = login(CLIENT_EMAIL, CLIENT_PASSWORD);
        HttpResponse<String> rejected = post(customer, "/api/v1/quotes/" + quoteId + "/respond",
                "{\"accion\":\"RECHAZAR\",\"comentario\":\"Presupuesto excedido\"}");
        assertThat(rejected.statusCode()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT estado FROM solicitud_cotizacion WHERE id_solicitud = ?", String.class, requestId))
                .isEqualTo("CERRADA");

        jdbcTemplate.update("UPDATE cotizacion SET estado = 'ENVIADA', fecha_vigencia = ? WHERE id_cotizacion = ?",
                java.sql.Date.valueOf(LocalDate.now().minusDays(1)), quoteId);
        jdbcTemplate.update("DELETE FROM respuesta_cotizacion WHERE id_cotizacion = ?", quoteId);
        JsonNode expiredDetail = objectMapper.readTree(get(customer, "/api/v1/quotes/mine/" + quoteId).body());
        assertThat(expiredDetail.path("estado").asText()).isEqualTo("VENCIDA");
        assertThat(post(customer, "/api/v1/quotes/" + quoteId + "/respond", "{\"accion\":\"ACEPTAR\"}")
                .statusCode()).isEqualTo(400);
    }

    private HttpClient login(String email, String password) throws Exception {
        HttpClient client = httpClient();
        HttpResponse<String> response = post(client, "/api/v1/auth/login", objectMapper.writeValueAsString(
                Map.of("correo", email, "contrasena", password)));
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

    private String quoteBody(int requestId, String unitPrice) {
        return """
                {"idSolicitud":%d,
                 "lineas":[{"idProducto":1,"cantidad":2,"precioUnitario":%s}],
                 "condiciones":"Pago al contado","fechaVigencia":"%s","plazoEntregaDias":5}
                """.formatted(requestId, unitPrice, LocalDate.now().plusDays(10));
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
