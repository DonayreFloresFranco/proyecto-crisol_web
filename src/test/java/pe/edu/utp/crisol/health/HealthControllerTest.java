package pe.edu.utp.crisol.health;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.edu.utp.crisol.config.SecurityConfig;

import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HealthController.class)
@Import(SecurityConfig.class)
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthService healthService;

    @Autowired
    private FilterChainProxy filterChainProxy;

    @Autowired
    private Environment environment;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void returnsHealthyStatusWhenDatabaseIsAvailable() throws Exception {
        when(healthService.check()).thenReturn(new HealthService.HealthStatus(true, true));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"status\":\"UP\",\"api\":\"UP\",\"database\":\"UP\"}"));
    }

    @Test
    void returnsServiceUnavailableWhenDatabaseIsDown() throws Exception {
        when(healthService.check()).thenReturn(new HealthService.HealthStatus(true, false));

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().json("{\"status\":\"DOWN\",\"api\":\"UP\",\"database\":\"DOWN\"}"));
    }

    @Test
    void deniesRoutesOutsideTheHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/private"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mockMvc.perform(get("/api/v1/private").with(user("authenticated")))
                .andExpect(status().isForbidden());
    }

    @Test
    void deniesAdminOperationsToNonAdministratorsAndUnknownAdminRoutes() throws Exception {
        mockMvc.perform(get("/api/v1/admin/clients").with(user("advisor").roles("ASESOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/not-implemented").with(user("admin").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
    }

    @Test
    void keepsCsrfEnabledForUnsafeMethods() throws Exception {
        mockMvc.perform(post("/api/v1/health"))
                .andExpect(status().isForbidden());
    }

    @Test
    void configuresCsrfHttpSessionsAndSafeCookieDefaults() {
        var filters = filterChainProxy.getFilters("/api/v1/health");

        assertThat(filters).anyMatch(CsrfFilter.class::isInstance);
        assertThat(filters).anyMatch(SecurityContextHolderFilter.class::isInstance);
        assertThat(filters).noneMatch(UsernamePasswordAuthenticationFilter.class::isInstance);
        assertThat(filters).noneMatch(BasicAuthenticationFilter.class::isInstance);
        assertThat(environment.getProperty("server.servlet.session.cookie.http-only", Boolean.class)).isTrue();
        assertThat(environment.getProperty("server.servlet.session.cookie.same-site")).isEqualTo("lax");
        assertThat(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class)).isFalse();
    }
}
