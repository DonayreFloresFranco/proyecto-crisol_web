package pe.edu.utp.crisol.historial.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.config.SecurityConfig;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.historial.web.dto.HistorialEstadoResponse;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HistorialEstadoController.class)
@Import(SecurityConfig.class)
class HistorialEstadoControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean HistorialEstadoService history;
    @MockitoBean UserDetailsService userDetailsService;

    @Test
    void returnsChronologicalEventsForAllowedRoleAndPassesDateFilters() throws Exception {
        when(history.getHistory(eq("SOLICITUD"), eq(100), any(), any(), any())).thenReturn(List.of(
                new HistorialEstadoResponse("SOLICITUD", 100, null, "REGISTRADA",
                        LocalDateTime.parse("2026-11-01T10:00:00"), "Cliente Prueba"),
                new HistorialEstadoResponse("SOLICITUD", 100, "REGISTRADA", "EN_EVALUACION",
                        LocalDateTime.parse("2026-11-02T10:00:00"), "Asesor Prueba")));
        mockMvc.perform(get("/api/v1/history/SOLICITUD/100")
                        .param("desde", "2026-11-01T00:00:00")
                        .param("hasta", "2026-11-30T23:59:59")
                        .with(user(principal(RoleName.ASESOR, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].estadoNuevo").value("REGISTRADA"))
                .andExpect(jsonPath("$[1].responsable").value("Asesor Prueba"));
        verify(history).getHistory(eq("SOLICITUD"), eq(100),
                eq(LocalDateTime.parse("2026-11-01T00:00:00")),
                eq(LocalDateTime.parse("2026-11-30T23:59:59")), any());
    }

    @Test
    void supportsEmptyHistoryAndHidesEndpointFromAdministratorAndWrongStaffRole() throws Exception {
        when(history.getHistory(eq("PEDIDO"), eq(5), isNull(), isNull(), any())).thenReturn(List.of());
        mockMvc.perform(get("/api/v1/history/PEDIDO/5").with(user(principal(RoleName.RESPONSABLE_PEDIDOS, null))))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/v1/history/PEDIDO/5").with(user(principal(RoleName.ADMINISTRADOR, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/history/PEDIDO/5").with(user(principal(RoleName.ASESOR, null))))
                .andExpect(status().isOk());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/history/SOLICITUD/100")).andExpect(status().isUnauthorized());
    }

    private UserPrincipal principal(RoleName role, Integer clientId) {
        return new UserPrincipal(17, "Usuario Prueba", "test@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa Prueba");
    }
}
