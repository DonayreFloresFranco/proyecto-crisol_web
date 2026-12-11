package pe.edu.utp.crisol.reportes.web;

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
import pe.edu.utp.crisol.reportes.service.ReportService;
import pe.edu.utp.crisol.reportes.web.dto.ReportCountByStatus;
import pe.edu.utp.crisol.reportes.web.dto.ReportPeriodPoint;
import pe.edu.utp.crisol.reportes.web.dto.RequestReportResponse;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReportController.class)
@Import(SecurityConfig.class)
class ReportControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean ReportService reports;
    @MockitoBean UserDetailsService userDetailsService;

    @Test
    void allowsAdvisorAndResponsibleToReadReportsWithFilters() throws Exception {
        when(reports.requests(any(), any(), any(), any())).thenReturn(new RequestReportResponse(
                LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"), "REGISTRADA", 2,
                List.of(new ReportCountByStatus("REGISTRADA", 2)),
                List.of(new ReportPeriodPoint(LocalDate.parse("2026-12-02"), 2, java.math.BigDecimal.ZERO))));
        mockMvc.perform(get("/api/v1/reports/requests").param("desde", "2026-12-01")
                        .param("hasta", "2026-12-31").param("estado", "REGISTRADA")
                        .with(user(principal(RoleName.ASESOR))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.porEstado[0].estado").value("REGISTRADA"));
        mockMvc.perform(get("/api/v1/reports/requests").param("desde", "2026-12-01")
                        .param("hasta", "2026-12-31").with(user(principal(RoleName.RESPONSABLE_PEDIDOS))))
                .andExpect(status().isOk());
    }

    @Test
    void deniesAnonymousCustomerAndAdministratorAndInvalidDateFormat() throws Exception {
        mockMvc.perform(get("/api/v1/reports/requests").param("desde", "2026-12-01").param("hasta", "2026-12-31"))
                .andExpect(status().isUnauthorized());
        for (RoleName role : List.of(RoleName.CLIENTE, RoleName.ADMINISTRADOR)) {
            mockMvc.perform(get("/api/v1/reports/requests").param("desde", "2026-12-01")
                            .param("hasta", "2026-12-31").with(user(principal(role))))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/reports/orders").param("desde", "yesterday")
                        .param("hasta", "2026-12-31").with(user(principal(RoleName.ASESOR))))
                .andExpect(status().isBadRequest());
    }

    private UserPrincipal principal(RoleName role) {
        return new UserPrincipal(17, "Usuario Reportes", "reportes@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, null, null);
    }
}
