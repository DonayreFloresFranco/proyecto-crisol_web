package pe.edu.utp.crisol.catalog.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.DuplicateResourceException;
import pe.edu.utp.crisol.catalog.service.CatalogService;
import pe.edu.utp.crisol.catalog.web.dto.ProductRequest;
import pe.edu.utp.crisol.catalog.web.dto.ProductResponse;
import pe.edu.utp.crisol.config.SecurityConfig;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(SecurityConfig.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogService catalog;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void allowsAdvisorToConsultCatalog() throws Exception {
        when(catalog.list("libro")).thenReturn(List.of(new ProductResponse(
                1, "CR-1", "Libro", null, "Novela", new BigDecimal("15.00"), true)));

        mockMvc.perform(get("/api/v1/catalog/products?q=libro").with(user(principal(RoleName.ASESOR))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("CR-1"))
                .andExpect(jsonPath("$[0].disponible").value(true));
    }

    @Test
    void allowsClientOnlyTheReadOperationAndDeniesOtherRoles() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/products"))
                .andExpect(status().isUnauthorized());
        when(catalog.listAvailableForCustomer(isNull(), any(UserPrincipal.class))).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/catalog/products").with(user(principal(RoleName.CLIENTE))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalog/products").with(user("admin").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/catalog/products").with(user("responsable").roles("RESPONSABLE_PEDIDOS")))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesProductInputAndRequiresCsrfToCreate() throws Exception {
        mockMvc.perform(post("/api/v1/catalog/products")
                        .with(user("asesor").roles("ASESOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"\",\"titulo\":\"\",\"categoria\":\"\",\"precioReferencial\":0,\"disponible\":null}"))
                .andExpect(status().isForbidden());

        when(catalog.create(any(ProductRequest.class))).thenThrow(new DuplicateResourceException("Código duplicado."));
        mockMvc.perform(post("/api/v1/catalog/products")
                        .with(user("asesor").roles("ASESOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"CR-1\",\"titulo\":\"Libro\",\"categoria\":\"Novela\",\"precioReferencial\":12.5,\"disponible\":true}"))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsBlankFieldsAndNonPositiveReferencePrice() throws Exception {
        mockMvc.perform(post("/api/v1/catalog/products")
                        .with(user("asesor").roles("ASESOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"codigo\":\"CR-1\",\"titulo\":\"Libro\",\"categoria\":\"Novela\",\"precioReferencial\":0,\"disponible\":true}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void keepsUnimplementedCatalogRoutesDenied() throws Exception {
        mockMvc.perform(get("/api/v1/catalog/products/1").with(user("asesor").roles("ASESOR")))
                .andExpect(status().isForbidden());
    }

    private UserPrincipal principal(RoleName role) {
        return new UserPrincipal(17, "Usuario Prueba", "test@crisol.pe", "hash",
                role, AccountStatus.ACTIVO, role == RoleName.CLIENTE ? 12 : null,
                role == RoleName.CLIENTE ? "Empresa" : null);
    }
}
