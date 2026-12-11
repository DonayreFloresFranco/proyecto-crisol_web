package pe.edu.utp.crisol.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.CurrentAccountSessionFilter;

import java.io.IOException;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        HttpSessionSecurityContextRepository repository = new HttpSessionSecurityContextRepository();
        repository.setDisableUrlRewriting(true);
        return repository;
    }

    @Bean
    SessionAuthenticationStrategy loginSessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            CsrfTokenRepository csrfTokenRepository,
                                            SecurityContextRepository securityContextRepository,
                                            ObjectProvider<UserAccountRepository> users) throws Exception {
        return http
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/api/v1/health", "/api/v1/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/logout").permitAll()
                        .requestMatchers("/api/v1/auth/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/v1/admin/clients", "/api/v1/admin/users")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/admin/clients", "/api/v1/admin/users")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/admin/clients/*", "/api/v1/admin/users/*")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/admin/clients/*/deactivate", "/api/v1/admin/users/*/deactivate")
                        .hasRole("ADMINISTRADOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/catalog/products")
                        .hasAnyRole("ASESOR", "CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/catalog/products/*").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/catalog/products").hasRole("ASESOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/catalog/products/*").hasRole("ASESOR")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/catalog/products/*/availability")
                        .hasRole("ASESOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/requests").hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/requests/mine/**").hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/requests", "/api/v1/requests/*")
                        .hasRole("ASESOR")
                        .requestMatchers(HttpMethod.POST,
                                "/api/v1/requests/*/start-evaluation",
                                "/api/v1/requests/*/evaluate",
                                "/api/v1/requests/*/observations")
                        .hasRole("ASESOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/quotes/mine", "/api/v1/quotes/mine/*")
                        .hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.POST, "/api/v1/quotes/*/respond").hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/quotes", "/api/v1/quotes/*",
                                "/api/v1/quotes/requests/evaluated", "/api/v1/quotes/change-requests")
                        .hasRole("ASESOR")
                        .requestMatchers(HttpMethod.POST, "/api/v1/quotes", "/api/v1/quotes/*/send",
                                "/api/v1/quotes/*/versions", "/api/v1/quotes/*/reject-changes")
                        .hasRole("ASESOR")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/quotes/*").hasRole("ASESOR")
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders/mine", "/api/v1/orders/mine/*")
                        .hasRole("CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/history/**")
                        .hasAnyRole("ASESOR", "RESPONSABLE_PEDIDOS", "CLIENTE")
                        .requestMatchers(HttpMethod.GET, "/api/v1/orders", "/api/v1/orders/*",
                                "/api/v1/orders/accepted-quotes", "/api/v1/orders/accepted-quotes/*")
                        .hasRole("RESPONSABLE_PEDIDOS")
                        .requestMatchers(HttpMethod.POST, "/api/v1/orders/from-quote/*")
                        .hasRole("RESPONSABLE_PEDIDOS")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/orders/*/status")
                        .hasRole("RESPONSABLE_PEDIDOS")
                        .requestMatchers(HttpMethod.GET, "/api/v1/reports/**")
                        .hasAnyRole("ASESOR", "RESPONSABLE_PEDIDOS")
                        .anyRequest().denyAll())
                .addFilterBefore(new CurrentAccountSessionFilter(users.getIfAvailable(), securityContextRepository), AuthorizationFilter.class)
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository))
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout
                        .logoutUrl("/api/v1/auth/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler(logoutSuccessHandler()))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint())
                        .accessDeniedHandler((request, response, exception) -> writeProblem(
                                response, HttpServletResponse.SC_FORBIDDEN,
                                "Acceso denegado", "No está autorizado para acceder a este recurso.")))
                .build();
    }

    private LogoutSuccessHandler logoutSuccessHandler() {
        return (request, response, authentication) -> response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    private AuthenticationEntryPoint authenticationEntryPoint() {
        return (request, response, exception) -> writeProblem(
                response, HttpServletResponse.SC_UNAUTHORIZED,
                "Autenticación requerida", "Inicia sesión para continuar.");
    }

    private void writeProblem(HttpServletResponse response, int status, String title, String detail)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + title
                + "\",\"status\":" + status + ",\"detail\":\"" + detail + "\"}");
    }
}
