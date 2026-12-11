package pe.edu.utp.crisol.cotizacion.service;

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
import pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.domain.ResponseType;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.cotizacion.web.dto.CreateQuoteInput;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteLineInput;
import pe.edu.utp.crisol.cotizacion.web.dto.RespondQuoteInput;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CotizacionServiceTest {

    private final CotizacionRepository quotes = mock(CotizacionRepository.class);
    private final SolicitudCotizacionRepository requests = mock(SolicitudCotizacionRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final HistorialEstadoService history = mock(HistorialEstadoService.class);
    private final CotizacionService service = new CotizacionService(quotes, requests, users, history);

    private UserAccount advisor;
    private UserAccount customer;
    private SolicitudCotizacion evaluatedRequest;
    private Product product;

    @BeforeEach
    void setUp() {
        reset(quotes, requests, users, history);
        CorporateClient client = new CorporateClient("20123456789", "Empresa Prueba", "Educación",
                "contacto@empresa.pe", null, null);
        ReflectionTestUtils.setField(client, "id", 7);
        advisor = user(22, RoleName.ASESOR, null);
        customer = user(11, RoleName.CLIENTE, client);
        evaluatedRequest = new SolicitudCotizacion("SOL-0000000000000001", LocalDateTime.now(),
                LocalDate.now().plusDays(15), null, client, customer);
        ReflectionTestUtils.setField(evaluatedRequest, "id", 100);
        evaluatedRequest.startEvaluation();
        evaluatedRequest.evaluate(true);
        product = new Product("LIB-1", "Libro", null, "Literatura", new BigDecimal("50.00"), true);
        ReflectionTestUtils.setField(product, "id", 19);
        evaluatedRequest.addDetail(product, 2);
        when(users.findById(22)).thenReturn(Optional.of(advisor));
        when(users.findById(11)).thenReturn(Optional.of(customer));
    }

    @Test
    void createsDraftFromEvaluatedRequestAndCalculatesTotalWithFixedIgv() {
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(evaluatedRequest));
        when(quotes.existsByRequestIdAndStatus(100, QuoteStatus.BORRADOR)).thenReturn(false);
        when(quotes.existsByRequestIdAndVersion(100, 1)).thenReturn(false);
        when(quotes.saveAndFlush(any(Cotizacion.class))).thenAnswer(invocation -> {
            Cotizacion saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 200);
            return saved;
        });

        var result = service.createDraft(100, quoteInput(new BigDecimal("50.00"), 2), advisorPrincipal());

        assertThat(result.codigo()).startsWith("COT-");
        assertThat(result.version()).isEqualTo(1);
        assertThat(result.estado()).isEqualTo(QuoteStatus.BORRADOR);
        assertThat(result.subtotal()).isEqualByComparingTo("100.00");
        assertThat(result.igv()).isEqualByComparingTo("18.00");
        assertThat(result.total()).isEqualByComparingTo("118.00");
        verify(history).recordStateChange("COTIZACION", 200, null, "BORRADOR", 22);
    }

    @Test
    void roundsMonetaryValuesWithTwoDecimals() {
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(evaluatedRequest));
        when(quotes.saveAndFlush(any(Cotizacion.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.createDraft(100, quoteInput(new BigDecimal("10.005"), 3), advisorPrincipal());

        assertThat(result.lineas().getFirst().precioUnitario()).isEqualByComparingTo("10.01");
        assertThat(result.subtotal()).isEqualByComparingTo("30.03");
        assertThat(result.igv()).isEqualByComparingTo("5.41");
        assertThat(result.total()).isEqualByComparingTo("35.44");
    }

    @Test
    void rejectsNonPositivePricesQuantitiesAndOtherRequestProducts() {
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(evaluatedRequest));

        assertThatThrownBy(() -> service.createDraft(100,
                quoteInput(BigDecimal.ZERO, 2), advisorPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class);
        assertThatThrownBy(() -> service.createDraft(100,
                new CreateQuoteInput(100, List.of(new QuoteLineInput(19, 0, BigDecimal.ONE)), null,
                        LocalDate.now(), 5), advisorPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class);
        assertThatThrownBy(() -> service.createDraft(100,
                new CreateQuoteInput(100, List.of(new QuoteLineInput(999, 2, BigDecimal.ONE)), null,
                        LocalDate.now(), 5), advisorPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class);
        verify(quotes, never()).saveAndFlush(any(Cotizacion.class));
    }

    @Test
    void sendingChangesBothRequestAndQuoteStatusesAndRecordsHistory() {
        Cotizacion quote = draft();
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(quote));
        when(quotes.saveAndFlush(quote)).thenReturn(quote);

        var result = service.send(200, advisorPrincipal());

        assertThat(result.estado()).isEqualTo(QuoteStatus.ENVIADA);
        assertThat(evaluatedRequest.getStatus()).isEqualTo(RequestStatus.COTIZADA);
        verify(history).recordStateChange("COTIZACION", 200, "BORRADOR", "ENVIADA", 22);
        verify(history).recordStateChange("SOLICITUD", 100, "EVALUADA", "COTIZADA", 22);
    }

    @Test
    void sendingReplacementQuoteKeepsRequestQuotedWithoutDuplicatingItsHistory() {
        evaluatedRequest.markQuoted();
        Cotizacion replacement = draft();
        ReflectionTestUtils.setField(replacement, "id", 202);
        when(quotes.findByIdForUpdate(202)).thenReturn(Optional.of(replacement));
        when(quotes.saveAndFlush(replacement)).thenReturn(replacement);

        var result = service.send(202, advisorPrincipal());

        assertThat(result.estado()).isEqualTo(QuoteStatus.ENVIADA);
        assertThat(evaluatedRequest.getStatus()).isEqualTo(RequestStatus.COTIZADA);
        verify(history).recordStateChange("COTIZACION", 202, "BORRADOR", "ENVIADA", 22);
        verify(history, never()).recordStateChange(eq("SOLICITUD"), any(), any(), any(), any());
    }

    @Test
    void clientCanAcceptRejectOrRequestChangesOnlyOnce() {
        Cotizacion quote = sentQuote();
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(quote));
        when(quotes.saveAndFlush(quote)).thenReturn(quote);

        var accepted = service.respond(200, new RespondQuoteInput("ACEPTAR", null), customerPrincipal());
        assertThat(accepted.estado()).isEqualTo(QuoteStatus.ACEPTADA);
        assertThat(accepted.tipoRespuesta()).isEqualTo(ResponseType.ACEPTACION);
        verify(history).recordStateChange("COTIZACION", 200, "ENVIADA", "ACEPTADA", 11);

        assertThatThrownBy(() -> service.respond(200, new RespondQuoteInput("RECHAZAR", null), customerPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class)
                .hasMessageContaining("ya no puede ser respondida");
    }

    @Test
    void rejectingAClosesRequestAndRequestingChangesOpensVersionFlow() {
        Cotizacion rejected = sentQuote();
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(rejected));
        when(quotes.saveAndFlush(rejected)).thenReturn(rejected);
        evaluatedRequest.markQuoted();

        var result = service.respond(200, new RespondQuoteInput("RECHAZAR", "Precio alto"), customerPrincipal());

        assertThat(result.estado()).isEqualTo(QuoteStatus.RECHAZADA);
        assertThat(evaluatedRequest.getStatus()).isEqualTo(RequestStatus.CERRADA);
        verify(history).recordStateChange("SOLICITUD", 100, "COTIZADA", "CERRADA", 11);

        Cotizacion changed = sentQuote();
        when(quotes.findByIdForUpdate(201)).thenReturn(Optional.of(changed));
        when(quotes.saveAndFlush(changed)).thenReturn(changed);
        var changing = service.respond(201, new RespondQuoteInput("SOLICITAR_CAMBIOS", "Revisar plazo"),
                customerPrincipal());
        assertThat(changing.estado()).isEqualTo(QuoteStatus.CAMBIOS_SOLICITADOS);
        assertThatThrownBy(() -> service.respond(201,
                new RespondQuoteInput("SOLICITAR_CAMBIOS", " "), customerPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class);
    }

    @Test
    void newVersionReplacesPreviousWithoutOverwritingIt() {
        Cotizacion previous = sentQuote();
        previous.markChangesRequested();
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(previous));
        when(quotes.saveAndFlush(any(Cotizacion.class))).thenAnswer(invocation -> {
            Cotizacion saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 201);
            return saved;
        });

        var result = service.createNewVersion(200, quoteInput(new BigDecimal("45.00"), 2), advisorPrincipal());

        assertThat(previous.getStatus()).isEqualTo(QuoteStatus.REEMPLAZADA);
        assertThat(result.version()).isEqualTo(2);
        assertThat(result.estado()).isEqualTo(QuoteStatus.BORRADOR);
        assertThat(result.subtotal()).isEqualByComparingTo("90.00");
        verify(history).recordStateChange("COTIZACION", 200, "CAMBIOS_SOLICITADOS", "REEMPLAZADA", 22);
        verify(history).recordStateChange("COTIZACION", 201, null, "BORRADOR", 22);
    }

    @Test
    void expiredSentQuoteCannotBeAnswered() {
        Cotizacion expired = sentQuote();
        ReflectionTestUtils.setField(expired, "validityDate", LocalDate.now().minusDays(1));
        when(quotes.findByIdForUpdate(200)).thenReturn(Optional.of(expired));
        when(quotes.saveAndFlush(expired)).thenReturn(expired);

        assertThatThrownBy(() -> service.respond(200, new RespondQuoteInput("ACEPTAR", null), customerPrincipal()))
                .isInstanceOf(InvalidBusinessRequestException.class);
        assertThat(expired.getStatus()).isEqualTo(QuoteStatus.VENCIDA);
        verify(history).recordStateChange("COTIZACION", 200, "ENVIADA", "VENCIDA", 11);
    }

    @Test
    void clientFromAnotherCompanyCannotSeeTheQuoteAndOtherRolesAreDenied() {
        Cotizacion quote = sentQuote();
        when(quotes.findWithDetailsById(200)).thenReturn(Optional.of(quote));
        CorporateClient other = new CorporateClient("20987654321", "Otra", "Educación",
                "otra@empresa.pe", null, null);
        ReflectionTestUtils.setField(other, "id", 8);
        UserAccount otherCustomer = user(12, RoleName.CLIENTE, other);
        when(users.findById(12)).thenReturn(Optional.of(otherCustomer));

        assertThatThrownBy(() -> service.getMine(200, principal(12, RoleName.CLIENTE)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.listEvaluatedRequests(principal(1, RoleName.ADMINISTRADOR)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    private CreateQuoteInput quoteInput(BigDecimal price, int quantity) {
        return new CreateQuoteInput(100, List.of(new QuoteLineInput(19, quantity, price)),
                "Pago al contado", LocalDate.now().plusDays(10), 5);
    }

    private Cotizacion draft() {
        Cotizacion quote = new Cotizacion("COT-0000000000000001", 1, LocalDateTime.now(),
                LocalDate.now().plusDays(10), "Condiciones", 5, evaluatedRequest, advisor);
        ReflectionTestUtils.setField(quote, "id", 200);
        quote.addDetail(product, 2, new BigDecimal("50.00"));
        quote.calculateTotals(new BigDecimal("0.18"));
        return quote;
    }

    private Cotizacion sentQuote() {
        Cotizacion quote = draft();
        quote.send();
        return quote;
    }

    private UserAccount user(Integer id, RoleName role, CorporateClient client) {
        UserAccount account = new UserAccount("Usuario Prueba", role.name().toLowerCase() + "@crisol.pe",
                "hash", new Role(role), client);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private UserPrincipal advisorPrincipal() {
        return principal(22, RoleName.ASESOR);
    }

    private UserPrincipal customerPrincipal() {
        return principal(11, RoleName.CLIENTE);
    }

    private UserPrincipal principal(Integer id, RoleName role) {
        return new UserPrincipal(id, "Usuario Prueba", "user@crisol.pe", "hash", role,
                AccountStatus.ACTIVO, role == RoleName.CLIENTE ? 7 : null, "Empresa Prueba");
    }
}
