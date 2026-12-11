package pe.edu.utp.crisol.pedido.web;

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
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.config.SecurityConfig;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.pedido.service.PedidoService;
import pe.edu.utp.crisol.pedido.web.dto.OrderDetailResponse;
import pe.edu.utp.crisol.pedido.web.dto.OrderSummaryResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PedidoController.class)
@Import(SecurityConfig.class)
class PedidoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PedidoService orders;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void responsibleCanListQuotesCreateOrdersAndUpdateStatus() throws Exception {
        UserPrincipal responsible = principal(RoleName.RESPONSABLE_PEDIDOS, null);
        when(orders.listAcceptedQuotes(any())).thenReturn(List.of(acceptedQuote()));
        when(orders.getAcceptedQuote(any(), any())).thenReturn(acceptedQuote());
        when(orders.createFromQuote(any(), any())).thenReturn(detail(PedidoStatus.GENERADO));
        when(orders.listOrders(any())).thenReturn(List.of(summary()));
        when(orders.getOrder(any(), any())).thenReturn(detail(PedidoStatus.GENERADO));
        when(orders.updateStatus(any(), any(), any())).thenReturn(detail(PedidoStatus.EN_ATENCION));

        mockMvc.perform(get("/api/v1/orders/accepted-quotes").with(user(responsible)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].codigo").value("COT-1"));
        mockMvc.perform(get("/api/v1/orders/accepted-quotes/200").with(user(responsible)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ACEPTADA"));
        mockMvc.perform(post("/api/v1/orders/from-quote/200").with(user(responsible)).with(csrf()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.codigo").value("PED-1"));
        mockMvc.perform(get("/api/v1/orders").with(user(responsible)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].estado").value("GENERADO"));
        mockMvc.perform(get("/api/v1/orders/300").with(user(responsible)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cotizacion.total").value(118.00));
        mockMvc.perform(patch("/api/v1/orders/300/status").with(user(responsible)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"EN_ATENCION\",\"observacion\":\"En revisión\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("EN_ATENCION"));
    }

    @Test
    void clientCanOnlyReadOwnOrders() throws Exception {
        UserPrincipal customer = principal(RoleName.CLIENTE, 7);
        when(orders.listMine(any())).thenReturn(List.of(summary()));
        when(orders.getMine(any(), any())).thenReturn(detail(PedidoStatus.EN_ATENCION));

        mockMvc.perform(get("/api/v1/orders/mine").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].razonSocial").value("Empresa Prueba"));
        mockMvc.perform(get("/api/v1/orders/mine/300").with(user(customer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.observaciones").value("En revisión"));
        mockMvc.perform(post("/api/v1/orders/from-quote/200").with(user(customer)).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void deniesAnonymousAndRolesWithoutOrderPermissions() throws Exception {
        mockMvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        for (RoleName role : List.of(RoleName.ASESOR, RoleName.ADMINISTRADOR)) {
            UserPrincipal intruder = principal(role, null);
            mockMvc.perform(get("/api/v1/orders").with(user(intruder))).andExpect(status().isForbidden());
            mockMvc.perform(get("/api/v1/orders/accepted-quotes").with(user(intruder)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/v1/orders/300/status").with(user(intruder)).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ATENDIDO\"}"))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/orders/mine").with(user(principal(RoleName.RESPONSABLE_PEDIDOS, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void validatesStatusInput() throws Exception {
        UserPrincipal responsible = principal(RoleName.RESPONSABLE_PEDIDOS, null);
        mockMvc.perform(patch("/api/v1/orders/300/status").with(user(responsible)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    private UserPrincipal principal(RoleName role, Integer clientId) {
        return new UserPrincipal(17, "Usuario Prueba", "test@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa Prueba");
    }

    private QuoteResponse acceptedQuote() {
        return new QuoteResponse(200, "COT-1", 1, 100, "SOL-1", "Empresa Prueba", "20123456789",
                LocalDateTime.now(), LocalDate.of(2026, 12, 31).plusDays(10), "Condiciones", 5,
                new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00"),
                pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.ACEPTADA,
                pe.edu.utp.crisol.cotizacion.domain.ResponseType.ACEPTACION, null, List.of());
    }

    private OrderSummaryResponse summary() {
        return new OrderSummaryResponse(300, "PED-1", "COT-1", "Empresa Prueba",
                new BigDecimal("118.00"), LocalDateTime.now(), PedidoStatus.GENERADO);
    }

    private OrderDetailResponse detail(PedidoStatus status) {
        return new OrderDetailResponse(300, "PED-1", status, LocalDateTime.now(), "En revisión",
                "Responsable Prueba", acceptedQuote());
    }
}
