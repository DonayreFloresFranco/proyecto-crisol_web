package pe.edu.utp.crisol.solicitud.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.Role;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.solicitud.domain.InvalidStateTransitionException;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;
import pe.edu.utp.crisol.solicitud.web.dto.CreateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.EvaluateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.RequestLineInput;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SolicitudCotizacionServiceTest {

    private final SolicitudCotizacionRepository requests = mock(SolicitudCotizacionRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final CorporateClientRepository clients = mock(CorporateClientRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final HistorialEstadoService history = mock(HistorialEstadoService.class);
    private final CotizacionRepository quotes = mock(CotizacionRepository.class);
    private final PedidoRepository orders = mock(PedidoRepository.class);
    private final SolicitudCotizacionService service = new SolicitudCotizacionService(
            requests, users, clients, products, history, quotes, orders);

    @BeforeEach
    void resetMocks() {
        reset(requests, users, clients, products, history, quotes, orders);
    }

    @Test
    void registersRequestForTheAuthenticatedCompanyAndRecordsInitialHistory() {
        CorporateClient client = activeClient();
        UserAccount customer = user(11, RoleName.CLIENTE, client, AccountStatus.ACTIVO);
        Product available = product(19, true);
        when(users.findById(11)).thenReturn(Optional.of(customer));
        when(clients.findById(7)).thenReturn(Optional.of(client));
        when(products.findAllById(List.of(19))).thenReturn(List.of(available));
        when(requests.saveAndFlush(any(SolicitudCotizacion.class))).thenAnswer(invocation -> {
            SolicitudCotizacion saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 100);
            return saved;
        });

        var result = service.register(new CreateRequestInput(
                        List.of(new RequestLineInput(19, 3), new RequestLineInput(19, 2)),
                        LocalDate.of(2026, 12, 31), "Necesitamos entrega en diciembre."), principal(11, RoleName.CLIENTE, 7));

        assertThat(result.codigo()).startsWith("SOL-").hasSize(20);
        assertThat(result.estado()).isEqualTo(RequestStatus.REGISTRADA);
        assertThat(result.idCliente()).isEqualTo(7);
        assertThat(result.productos()).extracting("cantidad").containsExactly(3, 2);
        verify(history).recordStateChange("SOLICITUD", 100, null, "REGISTRADA", 11);
    }

    @Test
    void rejectsUnavailableOrUnknownProductsBeforePersistingRequest() {
        CorporateClient client = activeClient();
        UserAccount customer = user(11, RoleName.CLIENTE, client, AccountStatus.ACTIVO);
        when(users.findById(11)).thenReturn(Optional.of(customer));
        when(clients.findById(7)).thenReturn(Optional.of(client));
        when(products.findAllById(List.of(19))).thenReturn(List.of(product(19, false)));

        assertThatThrownBy(() -> service.register(new CreateRequestInput(
                        List.of(new RequestLineInput(19, 1)), LocalDate.of(2026, 12, 31), null),
                principal(11, RoleName.CLIENTE, 7)))
                .isInstanceOf(InvalidBusinessRequestException.class)
                .hasMessage("Uno o más productos no están disponibles.");

        verify(requests, never()).saveAndFlush(any(SolicitudCotizacion.class));
        verify(history, never()).recordStateChange(any(), any(), any(), any(), any());
    }

    @Test
    void customerListAndDetailAreScopedByTheAuthenticatedCompany() {
        CorporateClient client = activeClient();
        UserAccount customer = user(11, RoleName.CLIENTE, client, AccountStatus.ACTIVO);
        when(users.findById(11)).thenReturn(Optional.of(customer));
        when(requests.findByClientIdOrderByRegistrationDateDesc(7)).thenReturn(List.of());
        when(requests.findByIdAndClientId(100, 7)).thenReturn(Optional.empty());

        assertThat(service.listMine(principal(11, RoleName.CLIENTE, 7))).isEmpty();
        assertThatThrownBy(() -> service.getMine(100, principal(11, RoleName.CLIENTE, 7)))
                .isInstanceOf(pe.edu.utp.crisol.acceso.service.ResourceNotFoundException.class);
        verify(requests).findByIdAndClientId(100, 7);
    }

    @Test
    void rejectsInactiveCompanyAndDoesNotTrustAnotherCompanyIdFromInput() {
        CorporateClient inactiveClient = activeClient();
        inactiveClient.deactivate();
        UserAccount customer = user(11, RoleName.CLIENTE, inactiveClient, AccountStatus.ACTIVO);
        when(users.findById(11)).thenReturn(Optional.of(customer));
        when(clients.findById(7)).thenReturn(Optional.of(inactiveClient));

        assertThatThrownBy(() -> service.register(new CreateRequestInput(
                        List.of(new RequestLineInput(19, 1)), LocalDate.now(), null),
                principal(11, RoleName.CLIENTE, 7)))
                .isInstanceOf(InvalidBusinessRequestException.class)
                .hasMessage("La empresa asociada no está activa.");
        verify(products, never()).findAllById(any());
        verify(requests, never()).saveAndFlush(any(SolicitudCotizacion.class));
    }

    @Test
    void rejectsPrincipalCompanyMismatchEvenThoughTheRequestHasNoCompanyField() {
        CorporateClient client = activeClient();
        when(users.findById(11)).thenReturn(Optional.of(user(11, RoleName.CLIENTE, client, AccountStatus.ACTIVO)));

        assertThatThrownBy(() -> service.register(new CreateRequestInput(
                        List.of(new RequestLineInput(19, 1)), LocalDate.now(), null),
                principal(11, RoleName.CLIENTE, 99)))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verify(requests, never()).saveAndFlush(any(SolicitudCotizacion.class));
    }

    @Test
    void startsEvaluationAndRecordsTheStateTransition() {
        SolicitudCotizacion request = requestEntity(RequestStatus.REGISTRADA);
        UserAccount advisor = user(22, RoleName.ASESOR, null, AccountStatus.ACTIVO);
        when(users.findById(22)).thenReturn(Optional.of(advisor));
        when(requests.findByIdForUpdate(100)).thenReturn(Optional.of(request));
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(request));

        var updated = service.startEvaluation(100, principal(22, RoleName.ASESOR, null));

        assertThat(updated.estado()).isEqualTo(RequestStatus.EN_EVALUACION);
        verify(history).recordStateChange("SOLICITUD", 100, "REGISTRADA", "EN_EVALUACION", 22);
    }

    @Test
    void evaluatesViableOrNotViableAndRequiresAMotiveForInviable() {
        SolicitudCotizacion request = requestEntity(RequestStatus.EN_EVALUACION);
        UserAccount advisor = user(22, RoleName.ASESOR, null, AccountStatus.ACTIVO);
        when(users.findById(22)).thenReturn(Optional.of(advisor));
        when(requests.findByIdForUpdate(100)).thenReturn(Optional.of(request));
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.evaluate(100, new EvaluateRequestInput(false, " "),
                principal(22, RoleName.ASESOR, null)))
                .isInstanceOf(InvalidBusinessRequestException.class);

        var result = service.evaluate(100, new EvaluateRequestInput(false, "No se puede atender."),
                principal(22, RoleName.ASESOR, null));
        assertThat(result.estado()).isEqualTo(RequestStatus.INVIABLE);
        assertThat(result.observaciones()).contains("Motivo de inviabilidad: No se puede atender.");
        verify(history).recordStateChange("SOLICITUD", 100, "EN_EVALUACION", "INVIABLE", 22);
    }

    @Test
    void recordsAdvisorObservationWithoutChangingStateOrAddingHistory() {
        SolicitudCotizacion request = requestEntity(RequestStatus.EN_EVALUACION);
        UserAccount advisor = user(22, RoleName.ASESOR, null, AccountStatus.ACTIVO);
        when(users.findById(22)).thenReturn(Optional.of(advisor));
        when(requests.findByIdForUpdate(100)).thenReturn(Optional.of(request));
        when(requests.findWithDetailsById(100)).thenReturn(Optional.of(request));

        var result = service.addObservation(100, "Confirmar plazo", principal(22, RoleName.ASESOR, null));

        assertThat(result.estado()).isEqualTo(RequestStatus.EN_EVALUACION);
        assertThat(result.observaciones()).contains("Observación del asesor: Confirmar plazo");
        verify(history, never()).recordStateChange(any(), any(), any(), any(), any());
    }

    @Test
    void rejectsInvalidTransitionWithConflictException() {
        SolicitudCotizacion request = requestEntity(RequestStatus.REGISTRADA);
        request.startEvaluation();
        UserAccount advisor = user(22, RoleName.ASESOR, null, AccountStatus.ACTIVO);
        when(users.findById(22)).thenReturn(Optional.of(advisor));
        when(requests.findByIdForUpdate(100)).thenReturn(Optional.of(request));

        assertThatThrownBy(() -> service.startEvaluation(100, principal(22, RoleName.ASESOR, null)))
                .isInstanceOf(InvalidStateTransitionException.class);
    }

    private Product product(int id, boolean available) {
        Product product = new Product("LIB-" + id, "Libro " + id, null, "Literatura",
                new BigDecimal("10.00"), available);
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private CorporateClient activeClient() {
        CorporateClient client = new CorporateClient("20123456789", "Empresa Prueba", "Educación",
                "contacto@empresa.test", null, null);
        ReflectionTestUtils.setField(client, "id", 7);
        return client;
    }

    private UserAccount user(Integer id, RoleName role, CorporateClient client, AccountStatus status) {
        UserAccount account = new UserAccount("Usuario Prueba", "user@crisol.test", "hash",
                new Role(role), client);
        if (status == AccountStatus.INACTIVO) account.deactivate();
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }

    private UserPrincipal principal(Integer id, RoleName role, Integer clientId) {
        return new UserPrincipal(id, "Usuario Prueba", "user@crisol.test", "hash", role,
                AccountStatus.ACTIVO, clientId, clientId == null ? null : "Empresa Prueba");
    }

    private SolicitudCotizacion requestEntity(RequestStatus status) {
        SolicitudCotizacion request = new SolicitudCotizacion("SOL-1234567890123456",
                java.time.LocalDateTime.now(), LocalDate.of(2026, 12, 31), null,
                activeClient(), user(11, RoleName.CLIENTE, activeClient(), AccountStatus.ACTIVO));
        ReflectionTestUtils.setField(request, "id", 100);
        if (status == RequestStatus.EN_EVALUACION) request.startEvaluation();
        if (status == RequestStatus.EVALUADA) {
            request.startEvaluation();
            request.evaluate(true);
        }
        if (status == RequestStatus.INVIABLE) {
            request.startEvaluation();
            request.evaluate(false);
        }
        return request;
    }
}
