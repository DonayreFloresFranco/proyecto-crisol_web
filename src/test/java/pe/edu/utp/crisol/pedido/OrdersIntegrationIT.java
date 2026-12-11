package pe.edu.utp.crisol.pedido;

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
import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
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
class OrdersIntegrationIT {

    private static final String CLIENT_EMAIL = "p5.client@empresa.test";
    private static final String CLIENT_PASSWORD = "P5-client-Password-4815";
    private static final String OTHER_EMAIL = "p5.other@otraempresa.test";
    private static final String OTHER_PASSWORD = "P5-other-Password-4815";
    private static final String MANAGER_EMAIL = "p5.manager@crisol.test";
    private static final String MANAGER_PASSWORD = "P5-manager-Password-4815";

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
    private CotizacionRepository quotes;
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
                "Educación", "contacto@empresa.pe", null, null));
        CorporateClient other = clients.saveAndFlush(new CorporateClient("20987654321", "Otra Empresa",
                "Educación", "contacto@otraempresa.pe", null, null));
        UserAccount client = users.saveAndFlush(new UserAccount("Cliente P5", CLIENT_EMAIL,
                passwordEncoder.encode(CLIENT_PASSWORD), roles.findByName(RoleName.CLIENTE).orElseThrow(), company));
        users.saveAndFlush(new UserAccount("Otro Cliente", OTHER_EMAIL,
                passwordEncoder.encode(OTHER_PASSWORD), roles.findByName(RoleName.CLIENTE).orElseThrow(), other));
        users.saveAndFlush(new UserAccount("Responsable P5", MANAGER_EMAIL,
                passwordEncoder.encode(MANAGER_PASSWORD),
                roles.findByName(RoleName.RESPONSABLE_PEDIDOS).orElseThrow(), null));

        Product product = products.saveAndFlush(new Product("LIB-P5-1", "Libro P5", null, "Literatura",
                new BigDecimal("50.00"), true));
        SolicitudCotizacion request = new SolicitudCotizacion("SOL-P5-0000000001", LocalDateTime.now(),
                LocalDate.now().plusDays(20), null, company, client);
        request.startEvaluation();
        request.evaluate(true);
        request.addDetail(product, 2);
        requests.saveAndFlush(request);
        request.markQuoted();
        requests.saveAndFlush(request);

        Cotizacion quote = new Cotizacion("COT-P5-000000001", 1, LocalDateTime.now(),
                LocalDate.now().plusDays(15), "Pago al contado", 5, request,
                users.findByEmail("p5.manager@crisol.test").orElseThrow());
        quote.addDetail(product, 2, new BigDecimal("50.00"));
        quote.calculateTotals(new BigDecimal("0.18"));
        quote.send();
        quote.markAccepted();
        quotes.saveAndFlush(quote);
    }

    @Test
    void managerGeneratesOrderClosesRequestAndUpdatesStatusWithRealPostgres() throws Exception {
        HttpClient manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        JsonNode accepted = objectMapper.readTree(get(manager, "/api/v1/orders/accepted-quotes").body());
        assertThat(accepted).hasSize(1);
        int quoteId = accepted.get(0).path("idCotizacion").asInt();
        assertThat(get(manager, "/api/v1/orders/accepted-quotes/" + quoteId).statusCode()).isEqualTo(200);

        HttpResponse<String> created = post(manager, "/api/v1/orders/from-quote/" + quoteId, "{}");
        assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
        JsonNode order = objectMapper.readTree(created.body());
        int orderId = order.path("idPedido").asInt();
        assertThat(order.path("codigo").asText()).startsWith("PED-");
        assertThat(order.path("estado").asText()).isEqualTo("GENERADO");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT solicitud.estado FROM solicitud_cotizacion solicitud "
                        + "JOIN cotizacion cotizacion ON cotizacion.id_solicitud = solicitud.id_solicitud "
                        + "JOIN pedido_corporativo pedido ON pedido.id_cotizacion = cotizacion.id_cotizacion "
                        + "WHERE pedido.id_pedido = ?",
                String.class, orderId)).isEqualTo("CERRADA");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM historial_estado WHERE tipo_entidad = 'PEDIDO'", Long.class)).isEqualTo(1L);

        assertThat(post(manager, "/api/v1/orders/from-quote/" + quoteId, "{}").statusCode()).isEqualTo(409);
        assertThat(patch(manager, "/api/v1/orders/" + orderId + "/status",
                "{\"estado\":\"ATENDIDO\"}").statusCode()).isEqualTo(409);

        HttpResponse<String> attention = patch(manager, "/api/v1/orders/" + orderId + "/status",
                "{\"estado\":\"EN_ATENCION\",\"observacion\":\"En revisión\"}");
        assertThat(attention.statusCode()).isEqualTo(200);
        HttpResponse<String> done = patch(manager, "/api/v1/orders/" + orderId + "/status",
                "{\"estado\":\"ATENDIDO\",\"observacion\":\"Entregado\"}");
        assertThat(done.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(done.body()).path("observaciones").asText()).contains("En revisión", "Entregado");
        assertThat(patch(manager, "/api/v1/orders/" + orderId + "/status",
                "{\"estado\":\"EN_ATENCION\"}").statusCode()).isEqualTo(409);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM historial_estado WHERE tipo_entidad = 'PEDIDO'", Long.class)).isEqualTo(3L);
    }

    @Test
    void clientSeesOnlyOwnOrdersAndOtherRolesAreDenied() throws Exception {
        HttpClient manager = login(MANAGER_EMAIL, MANAGER_PASSWORD);
        int quoteId = objectMapper.readTree(get(manager, "/api/v1/orders/accepted-quotes").body())
                .get(0).path("idCotizacion").asInt();
        HttpResponse<String> creation = post(manager, "/api/v1/orders/from-quote/" + quoteId, "{}");
        assertThat(creation.statusCode()).as(creation.body()).isEqualTo(201);
        int orderId = objectMapper.readTree(creation.body()).path("idPedido").asInt();

        HttpClient client = login(CLIENT_EMAIL, CLIENT_PASSWORD);
        JsonNode mine = objectMapper.readTree(get(client, "/api/v1/orders/mine").body());
        assertThat(mine).hasSize(1);
        assertThat(objectMapper.readTree(get(client, "/api/v1/orders/mine/" + orderId).body())
                .path("cotizacion").path("total").decimalValue()).isEqualByComparingTo("118.00");

        HttpClient other = login(OTHER_EMAIL, OTHER_PASSWORD);
        assertThat(get(other, "/api/v1/orders/mine").body()).contains("[]");
        assertThat(get(other, "/api/v1/orders/mine/" + orderId).statusCode()).isEqualTo(404);
        assertThat(get(httpClient(), "/api/v1/orders").statusCode()).isEqualTo(401);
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
        return send(client, path, "POST", body);
    }

    private HttpResponse<String> patch(HttpClient client, String path, String body) throws Exception {
        return send(client, path, "PATCH", body);
    }

    private HttpResponse<String> send(HttpClient client, String path, String method, String body) throws Exception {
        JsonNode csrf = objectMapper.readTree(get(client, "/api/v1/auth/csrf").body());
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header(csrf.path("headerName").asText(), csrf.path("token").asText());
        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.ofString(body);
        switch (method) {
            case "POST" -> request.POST(publisher);
            case "PATCH" -> request.method("PATCH", publisher);
            default -> throw new IllegalArgumentException("Unsupported method");
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
