package pe.edu.utp.crisol.historial.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;
import pe.edu.utp.crisol.historial.repository.HistorialEstadoRepository;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class HistorialEstadoServiceTest {

    private HistorialEstadoRepository history;
    private SolicitudCotizacionRepository requests;
    private CotizacionRepository quotes;
    private PedidoRepository orders;
    private UserAccountRepository users;
    private HistorialEstadoService service;
    private CorporateClient client;

    @BeforeEach
    void setUp() {
        history = mock(HistorialEstadoRepository.class);
        requests = mock(SolicitudCotizacionRepository.class);
        quotes = mock(CotizacionRepository.class);
        orders = mock(PedidoRepository.class);
        users = mock(UserAccountRepository.class);
        service = new HistorialEstadoService(history, requests, quotes, orders, users);
        client = mock(CorporateClient.class);
        when(client.getId()).thenReturn(7);
    }

    @Test
    void readsChronologicalHistoryForAnExistingRequestAndMapsResponsible() {
        UserAccount account = account(RoleName.ASESOR, null);
        when(users.findNamesByIds(List.of(17))).thenReturn(List.<Object[]>of(new Object[]{17, "Nombre Usuario"}));
        when(requests.existsById(100)).thenReturn(true);
        when(history.findByTipoEntidadAndIdEntidadOrderByFechaCambioAscIdAsc("SOLICITUD", 100))
                .thenReturn(List.of(event(null, "REGISTRADA", 17), event("REGISTRADA", "EVALUADA", 17)));
        when(users.findById(17)).thenReturn(Optional.of(account));

        var result = service.getHistory("solicitud", 100, null, null, principal(RoleName.ASESOR, null));

        assertThat(result).extracting("estadoNuevo").containsExactly("REGISTRADA", "EVALUADA");
        assertThat(result).allMatch(item -> item.responsable().equals("Nombre Usuario"));
    }

    @Test
    void returnsEmptyHistoryForExistingEntity() {
        UserAccount responsible = account(RoleName.RESPONSABLE_PEDIDOS, null);
        when(users.findById(17)).thenReturn(Optional.of(responsible));
        when(orders.existsById(3)).thenReturn(true);
        when(history.findByTipoEntidadAndIdEntidadOrderByFechaCambioAscIdAsc("PEDIDO", 3)).thenReturn(List.of());

        assertThat(service.getHistory("PEDIDO", 3, null, null,
                principal(RoleName.RESPONSABLE_PEDIDOS, null))).isEmpty();
    }

    @Test
    void hidesMissingAndForeignCustomerResourcesAndDoesNotReadEvents() {
        UserAccount customer = account(RoleName.CLIENTE, client);
        when(users.findById(17)).thenReturn(Optional.of(customer));
        when(requests.existsById(100)).thenReturn(true);
        when(requests.existsByIdAndClientId(100, 7)).thenReturn(false);

        assertThatThrownBy(() -> service.getHistory("SOLICITUD", 100, null, null,
                principal(RoleName.CLIENTE, 7))).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(history);

        when(requests.existsById(101)).thenReturn(false);
        assertThatThrownBy(() -> service.getHistory("SOLICITUD", 101, null, null,
                principal(RoleName.CLIENTE, 7))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rejectsUnauthorizedStaffTypeAndSupportsInclusiveDateFilters() {
        UserAccount advisor = account(RoleName.ASESOR, null);
        when(users.findById(17)).thenReturn(Optional.of(advisor));
        when(orders.existsById(3)).thenReturn(true);
        assertThatThrownBy(() -> service.getHistory("PEDIDO", 3, null, null,
                principal(RoleName.ASESOR, null))).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(history);

        when(requests.existsById(100)).thenReturn(true);
        LocalDateTime from = LocalDateTime.parse("2026-11-01T00:00:00");
        LocalDateTime to = LocalDateTime.parse("2026-11-30T23:59:59");
        when(history.findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
                "SOLICITUD", 100, from, to)).thenReturn(List.of());

        assertThat(service.getHistory("SOLICITUD", 100, from, to,
                principal(RoleName.ASESOR, null))).isEmpty();
        verify(history).findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
                "SOLICITUD", 100, from, to);
    }

    private HistorialEstado event(String before, String after, int userId) {
        return new HistorialEstado("SOLICITUD", 100, before, after,
                LocalDateTime.parse("2026-11-01T10:00:00"), userId);
    }

    private UserAccount account(RoleName roleName, CorporateClient company) {
        Role role = mock(Role.class);
        when(role.getName()).thenReturn(roleName);
        UserAccount account = mock(UserAccount.class);
        when(account.getRole()).thenReturn(role);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVO);
        when(account.getClient()).thenReturn(company);
        when(account.getFullName()).thenReturn("Nombre Usuario");
        return account;
    }

    private UserPrincipal principal(RoleName role, Integer clientId) {
        return new UserPrincipal(17, "Nombre Usuario", "test@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa");
    }
}
