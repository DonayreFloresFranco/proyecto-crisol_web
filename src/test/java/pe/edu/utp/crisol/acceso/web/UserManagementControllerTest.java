package pe.edu.utp.crisol.acceso.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.service.UserAccountService;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.acceso.web.dto.UserResponse;
import pe.edu.utp.crisol.common.error.ApiExceptionHandler;
import pe.edu.utp.crisol.config.SecurityConfig;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserManagementController.class)
@Import({SecurityConfig.class, ApiExceptionHandler.class})
class UserManagementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAccountService service;

    @Test
    void administratorCanUpdateUser() throws Exception {
        when(service.update(eq(8), any())).thenReturn(new UserResponse(8, "Ana Asesora", "ana@crisol.pe",
                RoleName.ASESOR, null, null, AccountStatus.ACTIVO));

        mockMvc.perform(put("/api/v1/admin/users/8")
                        .with(user("admin").roles("ADMINISTRADOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombreCompleto":"Ana Asesora","correo":"ana@crisol.pe", "rol":"ASESOR", "idCliente":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreCompleto").value("Ana Asesora"))
                .andExpect(jsonPath("$.rol").value("ASESOR"))
                .andExpect(jsonPath("$.contrasenaHash").doesNotExist());

        verify(service).update(eq(8), any());
    }

    @Test
    void nonAdministratorCannotUpdateUser() throws Exception {
        mockMvc.perform(put("/api/v1/admin/users/8")
                        .with(user("advisor").roles("ASESOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombreCompleto":"Ana Asesora","correo":"ana@crisol.pe", "rol":"ASESOR", "idCliente":null}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidUpdateBodyIsRejected() throws Exception {
        mockMvc.perform(put("/api/v1/admin/users/8")
                        .with(user("admin").roles("ADMINISTRADOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombreCompleto":"","correo":"not-an-email","rol":"ASESOR","idCliente":3}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingUserReturnsNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("No se encontr\u00f3 el usuario solicitado."))
                .when(service).update(eq(999), any());

        mockMvc.perform(put("/api/v1/admin/users/999")
                        .with(user("admin").roles("ADMINISTRADOR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombreCompleto":"Ana","correo":"ana@crisol.pe", "rol":"ASESOR", "idCliente":null}
                                """))
                .andExpect(status().isNotFound());
    }
}
