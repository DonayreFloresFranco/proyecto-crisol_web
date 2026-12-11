package pe.edu.utp.crisol.catalog;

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
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.catalog.domain.Product;

import java.math.BigDecimal;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"INITIAL_ADMIN_EMAIL=", "INITIAL_ADMIN_PASSWORD="})
class CatalogIntegrationIT {

    private static final String ADVISOR_EMAIL = "catalog.advisor@crisol.test";
    private static final String ADVISOR_PASSWORD = "Catalog-advisor-Password-4815";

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
        UserAccount advisor = new UserAccount("Asesora Catálogo", ADVISOR_EMAIL,
                passwordEncoder.encode(ADVISOR_PASSWORD), roles.findByName(RoleName.ASESOR).orElseThrow(), null);
        users.saveAndFlush(advisor);
    }

    @Test
    void advisorCanCreateSearchUpdateAndChangeProductAvailabilityInPostgres() throws Exception {
        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);

        HttpResponse<String> created = post(advisor, "/api/v1/catalog/products", """
                {"codigo":"LIB-100","titulo":"Historia corporativa","descripcion":"Edición de prueba",
                 "categoria":"Literatura","precioReferencial":24.90,"disponible":true}
                """);
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode product = objectMapper.readTree(created.body());
        int productId = product.path("idProducto").asInt();
        assertThat(product.path("disponible").asBoolean()).isTrue();

        HttpResponse<String> duplicate = post(advisor, "/api/v1/catalog/products", """
                {"codigo":"LIB-100","titulo":"Duplicado","categoria":"Literatura",
                 "precioReferencial":10.00,"disponible":true}
                """);
        assertThat(duplicate.statusCode()).isEqualTo(409);

        HttpResponse<String> invalidPrice = post(advisor, "/api/v1/catalog/products", """
                {"codigo":"LIB-101","titulo":"Precio inválido","categoria":"Literatura",
                 "precioReferencial":0,"disponible":true}
                """);
        assertThat(invalidPrice.statusCode()).isEqualTo(400);

        JsonNode search = objectMapper.readTree(get(advisor, "/api/v1/catalog/products?q=corporativa").body());
        assertThat(search).hasSize(1);
        assertThat(search.get(0).path("codigo").asText()).isEqualTo("LIB-100");

        HttpResponse<String> updated = put(advisor, "/api/v1/catalog/products/" + productId, """
                {"codigo":"LIB-100","titulo":"Historia corporativa editada","descripcion":"Edición revisada",
                 "categoria":"Literatura","precioReferencial":29.50,"disponible":true}
                """);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(updated.body()).path("precioReferencial").decimalValue())
                .isEqualByComparingTo("29.50");

        HttpResponse<String> unavailable = patch(advisor,
                "/api/v1/catalog/products/" + productId + "/availability", "{\"disponible\":false}");
        assertThat(unavailable.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(unavailable.body()).path("disponible").asBoolean()).isFalse();
        assertThat(products.count()).isEqualTo(1);
    }

    @Test
    void clientsCanReadOnlyAvailableCatalogProductsAndUnknownCatalogRoutesStayDenied() throws Exception {
        HttpClient advisor = login(ADVISOR_EMAIL, ADVISOR_PASSWORD);
        products.saveAndFlush(new Product("AVAILABLE-1", "Available product", null, "Literatura",
                new BigDecimal("10.00"), true));
        products.saveAndFlush(new Product("UNAVAILABLE-1", "Unavailable product", null, "Literatura",
                new BigDecimal("12.00"), false));
        JsonNode advisorCatalog = objectMapper.readTree(get(advisor, "/api/v1/catalog/products").body());
        assertThat(advisorCatalog).hasSize(2);
        assertThat(get(advisor, "/api/v1/catalog/products/1").statusCode()).isEqualTo(403);

        CorporateClient client = clients.saveAndFlush(new CorporateClient(
                "20123456789", "Empresa Prueba", "Educación", "contacto@empresa.test", null, null));
        UserAccount customer = new UserAccount("Cliente Prueba", "catalog.client@empresa.test",
                passwordEncoder.encode("Catalog-client-Password-4815"),
                roles.findByName(RoleName.CLIENTE).orElseThrow(), client);
        users.saveAndFlush(customer);

        HttpClient clientSession = login("catalog.client@empresa.test", "Catalog-client-Password-4815");
        JsonNode clientCatalog = objectMapper.readTree(get(clientSession, "/api/v1/catalog/products").body());
        assertThat(clientCatalog).hasSize(1);
        assertThat(clientCatalog.get(0).path("disponible").asBoolean()).isTrue();
        assertThat(get(clientSession, "/api/v1/catalog/products/999999").statusCode()).isEqualTo(403);

        HttpClient anonymous = httpClient();
        assertThat(get(anonymous, "/api/v1/catalog/products").statusCode()).isEqualTo(401);
    }

    private HttpClient login(String email, String password) throws Exception {
        HttpClient client = httpClient();
        HttpResponse<String> response = post(client, "/api/v1/auth/login", objectMapper.writeValueAsString(
                java.util.Map.of("correo", email, "contrasena", password)));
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
        return sendWithCsrf(client, path, "POST", body);
    }

    private HttpResponse<String> put(HttpClient client, String path, String body) throws Exception {
        return sendWithCsrf(client, path, "PUT", body);
    }

    private HttpResponse<String> patch(HttpClient client, String path, String body) throws Exception {
        return sendWithCsrf(client, path, "PATCH", body);
    }

    private HttpResponse<String> sendWithCsrf(HttpClient client, String path, String method, String body)
            throws Exception {
        JsonNode csrf = objectMapper.readTree(get(client, "/api/v1/auth/csrf").body());
        HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header(csrf.path("headerName").asText(), csrf.path("token").asText());
        HttpRequest.BodyPublisher publisher = HttpRequest.BodyPublishers.ofString(body);
        switch (method) {
            case "POST" -> request.POST(publisher);
            case "PUT" -> request.PUT(publisher);
            case "PATCH" -> request.method("PATCH", publisher);
            default -> throw new IllegalArgumentException("Unsupported test method");
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
