package pe.edu.utp.crisol.solicitud.web;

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
import pe.edu.utp.crisol.config.SecurityConfig;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.service.SolicitudCotizacionService;
import pe.edu.utp.crisol.solicitud.web.dto.RequestDetailResponse;
import pe.edu.utp.crisol.solicitud.web.dto.RequestQueueItemResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SolicitudCotizacionController.class)
@Import(SecurityConfig.class)
class SolicitudCotizacionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SolicitudCotizacionService requests;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void allowsClientToRegisterARequest() throws Exception {
        when(requests.register(any(), any())).thenReturn(detail());

        mockMvc.perform(post("/api/v1/requests")
                        .with(user(principal(RoleName.CLIENTE, 12)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productos":[{"idProducto":19,"cantidad":2}],
                                 "plazoRequerido":"2026-12-31","observaciones":"Entrega en diciembre"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigo").value("SOL-1234567890123456"))
                .andExpect(jsonPath("$.estado").value("REGISTRADA"));
    }

    @Test
    void allowsAdvisorToConsultAndEvaluateRequests() throws Exception {
        when(requests.listPending(any())).thenReturn(List.of(queueItem()));
        when(requests.getForEvaluation(any(), any())).thenReturn(detail());
        when(requests.startEvaluation(any(), any())).thenReturn(detailWithState(RequestStatus.EN_EVALUACION));
        when(requests.evaluate(any(), any(), any())).thenReturn(detailWithState(RequestStatus.EVALUADA));
        UserPrincipal advisor = principal(RoleName.ASESOR, null);

        mockMvc.perform(get("/api/v1/requests").with(user(advisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].codigo").value("SOL-1234567890123456"));
        mockMvc.perform(get("/api/v1/requests/100").with(user(advisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productos[0].cantidad").value(2));
        mockMvc.perform(post("/api/v1/requests/100/start-evaluation").with(user(advisor)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_EVALUACION"));
        mockMvc.perform(post("/api/v1/requests/100/evaluate").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"viable\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EVALUADA"));
    }

    @Test
    void clientCanListOwnRequestsOpenOwnDetailAndTracking() throws Exception {
        UserPrincipal customer = principal(RoleName.CLIENTE, 12);
        when(requests.listMine(any())).thenReturn(List.of(detail()));
        when(requests.getMine(any(), any())).thenReturn(detail());
        when(requests.getTracking(any(), any())).thenReturn(new pe.edu.utp.crisol.solicitud.web.dto.RequestTrackingResponse(
                detail(), List.of(), List.of(), List.of()));

        mockMvc.perform(get("/api/v1/requests/mine").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].codigo").value("SOL-1234567890123456"));
        mockMvc.perform(get("/api/v1/requests/mine/100").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.productos[0].cantidad").value(2));
        mockMvc.perform(get("/api/v1/requests/mine/100/tracking").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cotizaciones").isEmpty());
    }

    @Test
    void deniesUnauthenticatedAndUnauthorizedRoles() throws Exception {
        mockMvc.perform(post("/api/v1/requests").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productos\":[],\"plazoRequerido\":\"2026-12-31\"}"))
                .andExpect(status().isUnauthorized());

        UserPrincipal advisor = principal(RoleName.ASESOR, null);
        mockMvc.perform(post("/api/v1/requests").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productos\":[],\"plazoRequerido\":\"2026-12-31\"}"))
                .andExpect(status().isForbidden());

        UserPrincipal customer = principal(RoleName.CLIENTE, 12);
        mockMvc.perform(get("/api/v1/requests").with(user(customer)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/100").with(user(principal(RoleName.ADMINISTRADOR, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/100").with(user(principal(RoleName.RESPONSABLE_PEDIDOS, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/mine").with(user(principal(RoleName.ASESOR, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/mine/100/tracking").with(user(principal(RoleName.RESPONSABLE_PEDIDOS, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/mine/100").with(user(principal(RoleName.ADMINISTRADOR, null))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/requests/mine/100/tracking"))
                .andExpect(status().isUnauthorized());
    }

    private UserPrincipal principal(RoleName role, Integer clientId) {
        return new UserPrincipal(17, "Usuario Prueba", "test@crisol.pe", "hash",
                role, AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa Prueba");
    }

    private RequestDetailResponse detail() {
        return detailWithState(RequestStatus.REGISTRADA);
    }

    private RequestDetailResponse detailWithState(RequestStatus status) {
        return new RequestDetailResponse(100, "SOL-1234567890123456", LocalDateTime.now(),
                LocalDate.of(2026, 12, 31), "Observaciones", status, 7, "Empresa Prueba",
                "20123456789", "Cliente Prueba",
                List.of(new pe.edu.utp.crisol.solicitud.web.dto.RequestLineResponse(
                        19, "LIB-19", "Libro 19", "Literatura", 2, null, true)));
    }

    private RequestQueueItemResponse queueItem() {
        return new RequestQueueItemResponse(100, "SOL-1234567890123456", "Empresa Prueba",
                LocalDateTime.now(), LocalDate.of(2026, 12, 31), RequestStatus.REGISTRADA);
    }
}
