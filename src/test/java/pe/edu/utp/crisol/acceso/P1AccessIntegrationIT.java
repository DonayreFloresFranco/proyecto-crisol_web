package pe.edu.utp.crisol.acceso;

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
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.RoleRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.service.UserAccountService;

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
class P1AccessIntegrationIT {

    private static final String ADMIN_EMAIL = "fase1.admin@crisol.test";
    private static final String ADMIN_PASSWORD = "Admin-integration-Password-4815";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserAccountService usersService;

    @Autowired
    private UserAccountRepository users;

    @Autowired
    private CorporateClientRepository clients;

    @Autowired
    private RoleRepository roles;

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
    void clearDedicatedP1TestData() {
        PostgresTestDatabase.truncateBusinessTables(jdbcTemplate);
    }

    @Test
    void initializesOnlyTheFirstAdministratorAndStoresBcrypt() {
        assertThat(usersService.initializeFirstAdministrator(ADMIN_EMAIL.toUpperCase(), ADMIN_PASSWORD)).isTrue();
        assertThat(usersService.initializeFirstAdministrator("second.admin@crisol.test", "Other-Admin-Password-4815"))
                .isFalse();

        UserAccount saved = users.findByEmail(ADMIN_EMAIL).orElseThrow();
        assertThat(saved.getRole().getName()).isEqualTo(RoleName.ADMINISTRADOR);
        assertThat(saved.getClient()).isNull();
        assertThat(saved.getEmail()).isEqualTo(ADMIN_EMAIL);
        assertThat(passwordEncoder.matches(ADMIN_PASSWORD, saved.getPasswordHash())).isTrue();
        assertThat(saved.getPasswordHash()).isNotEqualTo(ADMIN_PASSWORD);
    }

    @Test
    void authenticatesPersistsSessionRotatesItsIdAndInvalidatesItOnLogout() throws Exception {
        createFirstAdministrator();
        HttpClient client = httpClient();
        HttpResponse<String> csrfResponse = get(client, "/api/v1/auth/csrf");
        assertThat(csrfResponse.statusCode()).isEqualTo(200);
        String sessionBeforeLogin = sessionId(client);

        HttpResponse<String> login = post(client, "/api/v1/auth/login",
                "{\"correo\":\"" + ADMIN_EMAIL + "\",\"contrasena\":\"" + ADMIN_PASSWORD + "\"}");

        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(sessionId(client)).isNotEqualTo(sessionBeforeLogin);
        assertThat(login.headers().allValues("set-cookie").toString().toLowerCase())
                .contains("httponly", "samesite=lax");
        JsonNode identity = objectMapper.readTree(get(client, "/api/v1/auth/me").body());
        assertThat(identity.path("correo").asText()).isEqualTo(ADMIN_EMAIL);
        assertThat(identity.path("rol").asText()).isEqualTo("ADMINISTRADOR");
        assertThat(identity.path("permisos").toString()).contains("CU01", "CU02");
        assertThat(identity.has("contrasenaHash")).isFalse();

        HttpResponse<String> logout = post(client, "/api/v1/auth/logout", "{}");
        assertThat(logout.statusCode()).isEqualTo(204);
        assertThat(get(client, "/api/v1/auth/me").statusCode()).isEqualTo(401);
    }

    @Test
    void rejectsUnknownWrongPasswordAndInactiveAccountsWithGenericResponses() throws Exception {
        createFirstAdministrator();
        UserAccount inactive = createUser("Inactivo", "inactivo@crisol.test", RoleName.ASESOR, null,
                "Inactive-Password-4815");
        inactive.deactivate();
        users.saveAndFlush(inactive);

        HttpResponse<String> unknown = login(httpClient(), "missing@crisol.test", "Any-Password-4815");
        HttpResponse<String> wrongPassword = login(httpClient(), ADMIN_EMAIL, "incorrect-password");
        HttpResponse<String> inactiveAccount = login(httpClient(), "inactivo@crisol.test", "Inactive-Password-4815");

        assertThat(unknown.statusCode()).isEqualTo(401);
        assertThat(wrongPassword.statusCode()).isEqualTo(401);
        assertThat(inactiveAccount.statusCode()).isEqualTo(401);
        assertThat(objectMapper.readTree(unknown.body()).path("detail").asText())
                .isEqualTo(objectMapper.readTree(wrongPassword.body()).path("detail").asText())
                .isEqualTo(objectMapper.readTree(inactiveAccount.body()).path("detail").asText());
        assertThat(unknown.body()).doesNotContain("missing@crisol.test", "inactivo@crisol.test");
    }

    @Test
    void administratorCanManageCompaniesAndUsersAndClientRoleIsIsolated() throws Exception {
        createFirstAdministrator();
        HttpClient admin = loginClient(ADMIN_EMAIL, ADMIN_PASSWORD);
        String companyJson = """
                {"ruc":"20123456789","razonSocial":"Empresa P1","sector":"Educación",
                 "correoContacto":"CONTACTO@EMPRESA.TEST","telefono":"01-555-0101","direccion":"Lima"}
                """;

        HttpResponse<String> createdCompany = post(admin, "/api/v1/admin/clients", companyJson);
        assertThat(createdCompany.statusCode()).isEqualTo(201);
        int clientId = objectMapper.readTree(createdCompany.body()).path("idCliente").asInt();
        assertThat(objectMapper.readTree(createdCompany.body()).path("correoContacto").asText())
                .isEqualTo("contacto@empresa.test");

        HttpResponse<String> duplicateRuc = post(admin, "/api/v1/admin/clients", companyJson);
        assertThat(duplicateRuc.statusCode()).isEqualTo(409);

        HttpResponse<String> updatedCompany = put(admin, "/api/v1/admin/clients/" + clientId, """
                {"ruc":"20123456789","razonSocial":"Empresa P1 Actualizada","sector":"Educación",
                 "correoContacto":"CONTACTO@EMPRESA.TEST","telefono":"01-555-0102","direccion":"Lima"}
                """);
        assertThat(updatedCompany.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(updatedCompany.body()).path("razonSocial").asText())
                .isEqualTo("Empresa P1 Actualizada");

        HttpResponse<String> userCreation = post(admin, "/api/v1/admin/users", """
                {"nombreCompleto":"Cliente P1","correo":"CLIENTE@EMPRESA.TEST","rol":"CLIENTE","idCliente":%d}
                """.formatted(clientId));
        assertThat(userCreation.statusCode()).isEqualTo(201);
        JsonNode createBody = objectMapper.readTree(userCreation.body());
        String temporaryPassword = createBody.path("contrasenaTemporal").asText();
        String clientEmail = "cliente@empresa.test";
        assertThat(temporaryPassword).isNotBlank();
        assertThat(createBody.path("usuario").path("correo").asText()).isEqualTo(clientEmail);
        assertThat(createBody.has("contrasenaHash")).isFalse();

        UserAccount storedUser = users.findByEmail(clientEmail).orElseThrow();
        assertThat(storedUser.getPasswordHash()).isNotEqualTo(temporaryPassword);
        assertThat(passwordEncoder.matches(temporaryPassword, storedUser.getPasswordHash())).isTrue();

        HttpResponse<String> listUsers = get(admin, "/api/v1/admin/users");
        assertThat(listUsers.statusCode()).isEqualTo(200);
        assertThat(listUsers.body()).doesNotContain("contrasenaHash", "contrasenaTemporal", temporaryPassword);

        HttpResponse<String> updatedUser = put(admin, "/api/v1/admin/users/" + storedUser.getId(), """
                {"nombreCompleto":"Cliente P1 Actualizado","correo":"CLIENTE.ACTUALIZADO@EMPRESA.TEST",
                 "rol":"CLIENTE","idCliente":%d}
                """.formatted(clientId));
        assertThat(updatedUser.statusCode()).isEqualTo(200);
        JsonNode updateBody = objectMapper.readTree(updatedUser.body());
        assertThat(updateBody.path("nombreCompleto").asText()).isEqualTo("Cliente P1 Actualizado");
        assertThat(updateBody.path("correo").asText()).isEqualTo("cliente.actualizado@empresa.test");
        assertThat(updateBody.has("contrasenaHash")).isFalse();
        assertThat(users.findByEmail("cliente.actualizado@empresa.test").orElseThrow().getPasswordHash())
                .isEqualTo(storedUser.getPasswordHash());

        HttpClient client = loginClient("cliente.actualizado@empresa.test", temporaryPassword);
        JsonNode clientIdentity = objectMapper.readTree(get(client, "/api/v1/auth/me").body());
        assertThat(clientIdentity.path("idCliente").asInt()).isEqualTo(clientId);
        HttpResponse<String> roleChanged = put(admin, "/api/v1/admin/users/" + storedUser.getId(), """
                {"nombreCompleto":"Cliente P1 Actualizado","correo":"cliente.actualizado@empresa.test",
                 "rol":"ASESOR","idCliente":null}
                """);
        assertThat(roleChanged.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(get(client, "/api/v1/auth/me").body()).path("rol").asText())
                .isEqualTo("ASESOR");
        assertThat(get(client, "/api/v1/quotes/mine").statusCode()).isEqualTo(403);
        assertThat(get(client, "/api/v1/catalog/products").statusCode()).isEqualTo(200);
        HttpResponse<String> roleRestored = put(admin, "/api/v1/admin/users/" + storedUser.getId(), """
                {"nombreCompleto":"Cliente P1 Actualizado","correo":"cliente.actualizado@empresa.test",
                 "rol":"CLIENTE","idCliente":%d}
                """.formatted(clientId));
        assertThat(roleRestored.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(get(client, "/api/v1/auth/me").body()).path("rol").asText())
                .isEqualTo("CLIENTE");
        assertThat(get(client, "/api/v1/admin/clients").statusCode()).isEqualTo(403);
        assertThat(put(client, "/api/v1/admin/users/" + storedUser.getId(), "{} ").statusCode()).isEqualTo(403);

        HttpResponse<String> badAssignment = post(admin, "/api/v1/admin/users", """
                {"nombreCompleto":"Asesor","correo":"asesor@crisol.test","rol":"ASESOR","idCliente":%d}
                """.formatted(clientId));
        assertThat(badAssignment.statusCode()).isEqualTo(400);

        HttpResponse<String> deactivated = post(admin,
                "/api/v1/admin/users/" + storedUser.getId() + "/deactivate", "{}");
        assertThat(deactivated.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(deactivated.body()).path("estado").asText()).isEqualTo("INACTIVO");
        assertThat(get(client, "/api/v1/auth/me").statusCode()).isEqualTo(401);
        assertThat(login(httpClient(), clientEmail, temporaryPassword).statusCode()).isEqualTo(401);

        HttpResponse<String> deactivatedCompany = post(admin,
                "/api/v1/admin/clients/" + clientId + "/deactivate", "{}");
        assertThat(deactivatedCompany.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(deactivatedCompany.body()).path("estado").asText()).isEqualTo("INACTIVO");
    }

    private void createFirstAdministrator() {
        assertThat(usersService.initializeFirstAdministrator(ADMIN_EMAIL, ADMIN_PASSWORD)).isTrue();
    }

    private UserAccount createUser(String name, String email, RoleName roleName, Integer clientId, String password) {
        Role role = roles.findByName(roleName).orElseThrow();
        pe.edu.utp.crisol.acceso.domain.CorporateClient client = clientId == null
                ? null
                : clients.findById(clientId).orElseThrow();
        UserAccount account = new UserAccount(name, email, passwordEncoder.encode(password), role, client);
        return users.saveAndFlush(account);
    }

    private HttpClient httpClient() {
        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        return HttpClient.newBuilder().cookieHandler(cookies).build();
    }

    private HttpClient loginClient(String email, String password) throws Exception {
        HttpClient client = httpClient();
        HttpResponse<String> result = login(client, email, password);
        assertThat(result.statusCode()).isEqualTo(200);
        return client;
    }

    private HttpResponse<String> login(HttpClient client, String email, String password) throws Exception {
        return post(client, "/api/v1/auth/login", objectMapper.writeValueAsString(
                java.util.Map.of("correo", email, "contrasena", password)));
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path)).GET().header("Accept", "application/json").build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(HttpClient client, String path, String body) throws Exception {
        String csrfToken = csrfToken(client);
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("X-CSRF-TOKEN", csrfToken)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(HttpClient client, String path, String body) throws Exception {
        String csrfToken = csrfToken(client);
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("X-CSRF-TOKEN", csrfToken)
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String csrfToken(HttpClient client) throws Exception {
        HttpResponse<String> response = get(client, "/api/v1/auth/csrf");
        assertThat(response.statusCode()).isEqualTo(200);
        return objectMapper.readTree(response.body()).path("token").asText();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String sessionId(HttpClient client) {
        CookieManager cookieManager = (CookieManager) client.cookieHandler().orElseThrow();
        return cookieManager.getCookieStore().getCookies().stream()
                .filter(cookie -> "JSESSIONID".equals(cookie.getName()))
                .map(java.net.HttpCookie::getValue)
                .findFirst()
                .orElseThrow();
    }
}
