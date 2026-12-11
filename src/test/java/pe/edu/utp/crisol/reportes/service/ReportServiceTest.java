package pe.edu.utp.crisol.reportes.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.reportes.web.dto.ReportPeriodPoint;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReportServiceTest {

    private SolicitudCotizacionRepository requests;
    private CotizacionRepository quotes;
    private PedidoRepository orders;
    private UserAccountRepository users;
    private ReportService service;

    @BeforeEach
    void setUp() {
        requests = mock(SolicitudCotizacionRepository.class);
        quotes = mock(CotizacionRepository.class);
        orders = mock(PedidoRepository.class);
        users = mock(UserAccountRepository.class);
        service = new ReportService(requests, quotes, orders, users);
    }

    @Test
    void aggregatesRequestStatusAndDatesFromRepositoryAndFiltersByState() {
        authorize(RoleName.ASESOR);
        when(requests.countByStatusAndRegistrationPeriod(any(), any(), eq(RequestStatus.REGISTRADA)))
                .thenReturn(List.<Object[]>of(new Object[]{RequestStatus.REGISTRADA, 3L}));
        when(requests.countByRegistrationDate(any(), any(), eq(RequestStatus.REGISTRADA)))
                .thenReturn(List.<Object[]>of(new Object[]{java.sql.Date.valueOf("2026-12-03"), 3L}));
        when(requests.countByRegistrationPeriod(any(), any(), eq(RequestStatus.REGISTRADA))).thenReturn(3L);

        var result = service.requests(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"),
                RequestStatus.REGISTRADA, principal(RoleName.ASESOR));

        assertThat(result.total()).isEqualTo(3);
        assertThat(result.porEstado()).containsExactly(new pe.edu.utp.crisol.reportes.web.dto.ReportCountByStatus("REGISTRADA", 3));
        assertThat(result.porPeriodo()).containsExactly(new ReportPeriodPoint(LocalDate.parse("2026-12-03"), 3, BigDecimal.ZERO.setScale(2)));
    }

    @Test
    void aggregatesQuotePersistedTotalsAndExcludesDraftAndReplacedStates() {
        authorize(RoleName.ASESOR);
        when(quotes.aggregateByStatusAndIssuePeriod(any(), any(), anyCollection(), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{QuoteStatus.ACEPTADA, 2L,
                        new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00")}));
        when(quotes.aggregateIssuePeriod(any(), any(), anyCollection(), isNull())).thenReturn(new Object[]{2L,
                new BigDecimal("100.00"), new BigDecimal("18.00"), new BigDecimal("118.00")});
        when(quotes.aggregateIssueDate(any(), any(), anyCollection(), isNull())).thenReturn(List.<Object[]>of(
                new Object[]{java.sql.Date.valueOf("2026-12-04"), 2L, new BigDecimal("118.00")}));

        var result = service.quotes(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"),
                null, principal(RoleName.ASESOR));

        assertThat(result.total()).isEqualTo(2);
        assertThat(result.totalOfertado()).isEqualByComparingTo("118.00");
        verify(quotes).aggregateByStatusAndIssuePeriod(any(), any(),
                eq(List.of(QuoteStatus.BORRADOR, QuoteStatus.REEMPLAZADA)), isNull());
    }

    @Test
    void aggregatesOrderAmountsAndRejectsInvalidDatesAndUnauthorizedRoles() {
        authorize(RoleName.RESPONSABLE_PEDIDOS);
        when(orders.aggregateByStatusAndGenerationPeriod(any(), any(), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{PedidoStatus.ATENDIDO, 1L, new BigDecimal("118.00")}));
        when(orders.aggregateGenerationPeriod(any(), any(), isNull()))
                .thenReturn(new Object[]{1L, new BigDecimal("118.00")});
        when(orders.aggregateGenerationDate(any(), any(), isNull())).thenReturn(List.of());
        var result = service.orders(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"),
                null, principal(RoleName.RESPONSABLE_PEDIDOS));
        assertThat(result.montoTotal()).isEqualByComparingTo("118.00");

        assertThatThrownBy(() -> service.requests(LocalDate.parse("2026-12-31"), LocalDate.parse("2026-12-01"),
                null, principal(RoleName.RESPONSABLE_PEDIDOS))).isInstanceOf(InvalidBusinessRequestException.class);
        UserAccount customer = account(RoleName.CLIENTE);
        when(users.findById(17)).thenReturn(Optional.of(customer));
        assertThatThrownBy(() -> service.requests(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"),
                null, principal(RoleName.CLIENTE))).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(requests);
    }

    private void authorize(RoleName role) {
        UserAccount user = account(role);
        when(users.findById(17)).thenReturn(Optional.of(user));
    }
    private UserAccount account(RoleName roleName) {
        Role role = mock(Role.class); when(role.getName()).thenReturn(roleName);
        UserAccount account = mock(UserAccount.class);
        when(account.getRole()).thenReturn(role); when(account.getStatus()).thenReturn(AccountStatus.ACTIVO);
        return account;
    }
    private UserPrincipal principal(RoleName role) {
        return new UserPrincipal(17, "Usuario", "user@crisol.pe", "hash", role, AccountStatus.ACTIVO, null, null);
    }
}
