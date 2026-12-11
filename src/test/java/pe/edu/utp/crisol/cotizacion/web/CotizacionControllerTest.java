package pe.edu.utp.crisol.cotizacion.web;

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
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.service.CotizacionService;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteSummaryResponse;
import pe.edu.utp.crisol.config.SecurityConfig;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CotizacionController.class)
@Import(SecurityConfig.class)
class CotizacionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CotizacionService quotes;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void advisorCanConsultAndManageQuotes() throws Exception {
        UserPrincipal advisor = principal(RoleName.ASESOR, null);
        when(quotes.listEvaluatedRequests(any())).thenReturn(List.of(evaluatedRequest()));
        when(quotes.listAdvisorQuotes(any())).thenReturn(List.of(summary(QuoteStatus.BORRADOR)));
        when(quotes.listChangeRequests(any())).thenReturn(List.of(summary(QuoteStatus.CAMBIOS_SOLICITADOS)));
        when(quotes.getForAdvisor(any(), any())).thenReturn(response(QuoteStatus.BORRADOR));
        when(quotes.createDraft(any(), any(), any())).thenReturn(response(QuoteStatus.BORRADOR));
        when(quotes.updateDraft(any(), any(), any())).thenReturn(response(QuoteStatus.BORRADOR));
        when(quotes.send(any(), any())).thenReturn(response(QuoteStatus.ENVIADA));
        when(quotes.createNewVersion(any(), any(), any())).thenReturn(response(QuoteStatus.BORRADOR));
        when(quotes.rejectChangesAsNotViable(any(), any(), any())).thenReturn(response(QuoteStatus.CAMBIOS_SOLICITADOS));

        mockMvc.perform(get("/api/v1/quotes/requests/evaluated").with(user(advisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].codigo").value("SOL-1"));
        mockMvc.perform(get("/api/v1/quotes").with(user(advisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].estado").value("BORRADOR"));
        mockMvc.perform(get("/api/v1/quotes/change-requests").with(user(advisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].estado").value("CAMBIOS_SOLICITADOS"));
        mockMvc.perform(get("/api/v1/quotes/200").with(user(advisor)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subtotal").value(100.00));
        mockMvc.perform(post("/api/v1/quotes").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(quoteBody()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(put("/api/v1/quotes/200").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lineas\":[{\"idProducto\":19,\"cantidad\":2,\"precioUnitario\":50}]}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/quotes/200/send").with(user(advisor)).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ENVIADA"));
        mockMvc.perform(post("/api/v1/quotes/200/versions").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(quoteBody()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").value(1));
        mockMvc.perform(post("/api/v1/quotes/200/reject-changes").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\"No viable\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void clientCanListDetailAndRespondOnlyToOwnQuotes() throws Exception {
        UserPrincipal customer = principal(RoleName.CLIENTE, 7);
        when(quotes.listMine(any())).thenReturn(List.of(summary(QuoteStatus.ENVIADA)));
        when(quotes.getMine(any(), any())).thenReturn(response(QuoteStatus.ENVIADA));
        when(quotes.respond(any(), any(), any())).thenReturn(response(QuoteStatus.ACEPTADA));

        mockMvc.perform(get("/api/v1/quotes/mine").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].razonSocial").value("Empresa Prueba"));
        mockMvc.perform(get("/api/v1/quotes/mine/200").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ENVIADA"));
        mockMvc.perform(post("/api/v1/quotes/200/respond").with(user(customer)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accion\":\"ACEPTAR\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACEPTADA"));
    }

    @Test
    void deniesAnonymousAndRolesWithoutQuotePermissions() throws Exception {
        mockMvc.perform(get("/api/v1/quotes")).andExpect(status().isUnauthorized());
        for (RoleName role : List.of(RoleName.ADMINISTRADOR, RoleName.RESPONSABLE_PEDIDOS)) {
            UserPrincipal intruder = principal(role, null);
            mockMvc.perform(get("/api/v1/quotes").with(user(intruder))).andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/quotes/mine").with(user(intruder))).andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/quotes/1/respond").with(user(intruder)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"accion\":\"ACEPTAR\"}"))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/quotes/mine").with(user(principal(RoleName.ASESOR, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesQuotePayloads() throws Exception {
        UserPrincipal advisor = principal(RoleName.ASESOR, null);
        mockMvc.perform(post("/api/v1/quotes").with(user(advisor)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idSolicitud\":100,\"lineas\":[],\"fechaVigencia\":\"2026-12-31\",\"plazoEntregaDias\":5}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/quotes/200/respond")
                        .with(user(principal(RoleName.CLIENTE, 7))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"accion\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    private UserPrincipal principal(RoleName role, Integer clientId) {
        return new UserPrincipal(17, "Usuario Prueba", "test@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa Prueba");
    }

    private String quoteBody() {
        return """
                {"idSolicitud":100,
                 "lineas":[{"idProducto":19,"cantidad":2,"precioUnitario":50}],
                 "condiciones":"Pago al contado","fechaVigencia":"2026-12-31","plazoEntregaDias":5}
                """;
    }

    private RequestQueueItemResponse evaluatedRequest() {
        return new RequestQueueItemResponse(100, "SOL-1", "Empresa Prueba",
                LocalDateTime.now(), LocalDate.of(2026, 12, 31), pe.edu.utp.crisol.solicitud.domain.RequestStatus.EVALUADA);
    }

    private QuoteSummaryResponse summary(QuoteStatus status) {
        return new QuoteSummaryResponse(200, "COT-1", 1, 100, "SOL-1", "Empresa Prueba",
                LocalDateTime.now(), LocalDate.of(2026, 12, 31), status, new BigDecimal("118.00"));
    }

    private QuoteResponse response(QuoteStatus status) {
        return new QuoteResponse(200, "COT-1", 1, 100, "SOL-1", "Empresa Prueba", "20123456789",
                LocalDateTime.now(), LocalDate.of(2026, 12, 31), "Pago al contado", 5,
                new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"), status,
                null, null, List.of(
                new pe.edu.utp.crisol.cotizacion.web.dto.QuoteLineResponse(
                        19, "LIB-1", "Libro", 2, new BigDecimal("50.00"), new BigDecimal("100.00"), true)));
    }
}
