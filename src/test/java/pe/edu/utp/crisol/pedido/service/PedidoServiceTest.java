package pe.edu.utp.crisol.pedido.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.DuplicateResourceException;
import pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.pedido.domain.InvalidOrderTransitionException;
import pe.edu.utp.crisol.pedido.domain.Pedido;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.pedido.web.dto.UpdateOrderStatusInput;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PedidoServiceTest {

    private final PedidoRepository orders = mock(PedidoRepository.class);
    private final CotizacionRepository quotes = mock(CotizacionRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final HistorialEstadoService history = mock(HistorialEstadoService.class);
    private final PedidoService service = new PedidoService(orders, quotes, users, history);

    private UserAccount responsible;
    private UserAccount customer;
    private SolicitudCotizacion request;
    private Cotizacion acceptedQuote;

    @BeforeEach
    void setUp() {
        reset(orders, quotes, users, history);
        CorporateClient client = new CorporateClient("20123456789", "Empresa Prueba", " Educación".trim(),
                "contacto@empresa.pe", null, null);
        ReflectionTestUtils.setField(client, "id", 7);
        responsible = user(22, RoleName.RESPONSABLE_PEDIDOS, null);
        customer = user(11, RoleName.CLIENTE, client);
        request = new SolicitudCotizacion("SOL-0000000000000001", LocalDateTime.now(),
                LocalDate.now().plusDays(10), null, client, customer);
        ReflectionTestUtils.setField(request, "id", 100);
        request.startEvaluation();
        request.evaluate(true);
        request.markQuoted();
        acceptedQuote = quote(QuoteStatus.ACEPTADA);
        when(users.findById(22)).thenReturn(Optional.of(responsible));
        when(users.findById(11)).thenReturn(Optional.of(customer));
    }

    @Test
    void createsOrderFromAcceptedQuoteClosesRequestAndRecordsBothHistoryEvents() {
        mockAcceptedQuoteReady();
        when(orders.saveAndFlush(any(Pedido.class))).thenAnswer(invocation -> {
            Pedido saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 300);
            return saved;
        });

        var result = service.createFromQuote(200, principal(22, RoleName.RESPONSABLE_PEDIDOS));

        assertThat(result.codigo()).startsWith("PED-");
        assertThat(result.estado()).isEqualTo(PedidoStatus.GENERADO);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.CERRADA);
        verify(history).recordStateChange("PEDIDO", 300, null, "GENERADO", 22);
        verify(history).recordStateChange("SOLICITUD", 100, "COTIZADA", "CERRADA", 22);
    }

    @Test
    void rejectsQuoteThatIsNotAccepted() {
        Cotizacion sent = quote(QuoteStatus.ENVIADA);
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(sent));

        assertThatThrownBy(() -> service.createFromQuote(200, principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(InvalidBusinessRequestException.class)
                .hasMessageContaining("ACEPTADA");
        verify(orders, never()).saveAndFlush(any(Pedido.class));
    }

    @Test
    void preventsDuplicateOrdersBeforeAndAtPersistenceLevel() {
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(acceptedQuote));
        when(orders.existsByQuoteId(200)).thenReturn(true);

        assertThatThrownBy(() -> service.createFromQuote(200, principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(orders, never()).saveAndFlush(any(Pedido.class));

        when(orders.existsByQuoteId(200)).thenReturn(false);
        when(orders.saveAndFlush(any(Pedido.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("unique violation"));
        assertThatThrownBy(() -> service.createFromQuote(200, principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void historyFailurePropagatesSoTransactionCanRollBack() {
        mockAcceptedQuoteReady();
        when(orders.saveAndFlush(any(Pedido.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new IllegalStateException("history failure"))
                .when(history).recordStateChange(any(), any(), any(), any(), any());

        assertThatThrownBy(() -> service.createFromQuote(200, principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(request.getStatus()).isEqualTo(RequestStatus.COTIZADA);
    }

    @Test
    void updatesStatusOnlyAlongOfficialTransitionsAndStoresOptionalObservations() {
        Pedido order = order(PedidoStatus.GENERADO);
        when(orders.findByIdForUpdate(300)).thenReturn(Optional.of(order));
        when(orders.saveAndFlush(order)).thenReturn(order);

        var attention = service.updateStatus(300,
                new UpdateOrderStatusInput(PedidoStatus.EN_ATENCION, "En revisión"),
                principal(22, RoleName.RESPONSABLE_PEDIDOS));
        assertThat(attention.estado()).isEqualTo(PedidoStatus.EN_ATENCION);
        assertThat(attention.observaciones()).contains("En revisión");
        verify(history).recordStateChange("PEDIDO", 300, "GENERADO", "EN_ATENCION", 22);

        when(orders.findByIdForUpdate(300)).thenReturn(Optional.of(order));
        var done = service.updateStatus(300,
                new UpdateOrderStatusInput(PedidoStatus.ATENDIDO, null),
                principal(22, RoleName.RESPONSABLE_PEDIDOS));
        assertThat(done.estado()).isEqualTo(PedidoStatus.ATENDIDO);
        verify(history).recordStateChange("PEDIDO", 300, "EN_ATENCION", "ATENDIDO", 22);
    }

    @Test
    void rejectsInvalidTransitionsAndUpdatesToFinishedOrders() {
        Pedido generated = order(PedidoStatus.GENERADO);
        when(orders.findByIdForUpdate(300)).thenReturn(Optional.of(generated));
        assertThatThrownBy(() -> service.updateStatus(300,
                new UpdateOrderStatusInput(PedidoStatus.ATENDIDO, null),
                principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(InvalidOrderTransitionException.class);

        Pedido finished = order(PedidoStatus.ATENDIDO);
        when(orders.findByIdForUpdate(301)).thenReturn(Optional.of(finished));
        ReflectionTestUtils.setField(finished, "id", 301);
        assertThatThrownBy(() -> service.updateStatus(301,
                new UpdateOrderStatusInput(PedidoStatus.EN_ATENCION, null),
                principal(22, RoleName.RESPONSABLE_PEDIDOS)))
                .isInstanceOf(InvalidOrderTransitionException.class)
                .hasMessageContaining("ATENDIDO");
    }

    @Test
    void clientCannotSeeOrderFromAnotherCompanyAndOtherRolesAreDenied() {
        Pedido order = order(PedidoStatus.GENERADO);
        when(orders.findWithDetailsById(300)).thenReturn(Optional.of(order));
        CorporateClient other = new CorporateClient("20987654321", "Otra Empresa", "Educación",
                "otra@empresa.pe", null, null);
        ReflectionTestUtils.setField(other, "id", 8);
        UserAccount otherCustomer = user(12, RoleName.CLIENTE, other);
        when(users.findById(12)).thenReturn(Optional.of(otherCustomer));

        assertThatThrownBy(() -> service.getMine(300, principal(12, RoleName.CLIENTE)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.listOrders(principal(3, RoleName.ASESOR)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    private void mockAcceptedQuoteReady() {
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(acceptedQuote));
        when(orders.existsByQuoteId(200)).thenReturn(false);
    }

    private Cotizacion quote(QuoteStatus status) {
        Cotizacion quote = new Cotizacion("COT-0000000000000001", 1, LocalDateTime.now(),
                LocalDate.now().plusDays(10), "Condiciones", 5, request,
                user(3, RoleName.ASESOR, null));
        ReflectionTestUtils.setField(quote, "id", 200);
        quote.addDetail(new pe.edu.utp.crisol.catalog.domain.Product(
                "LIB-1", "Libro", null, "Literatura", new BigDecimal("50.00"), true), 2, new BigDecimal("50.00"));
        quote.calculateTotals(new BigDecimal("0.18"));
        if (status == QuoteStatus.ACEPTADA) {
            quote.send();
            quote.markAccepted();
        } else if (status == QuoteStatus.ENVIADA) {
            quote.send();
        }
        return quote;
    }

    private Pedido order(PedidoStatus status) {
        Pedido order = new Pedido("PED-0000000000000001", LocalDateTime.now(), acceptedQuote, responsible);
        ReflectionTestUtils.setField(order, "id", 300);
        if (status == PedidoStatus.EN_ATENCION || status == PedidoStatus.ATENDIDO) {
            order.startAttention(null);
        }
        if (status == PedidoStatus.ATENDIDO) {
            order.finishAttention(null);
        }
        return order;
    }

    private UserAccount user(Integer id, RoleName role, CorporateClient client) {
        UserAccount account = new UserAccount("Usuario Prueba", role.name().toLowerCase() + "@crisol.pe",
                "hash", new Role(role), client);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private UserPrincipal principal(Integer id, RoleName role) {
        return new UserPrincipal(id, "Usuario Prueba", "user@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, role == RoleName.CLIENTE ? 7 : null, "Empresa Prueba");
    }
}
