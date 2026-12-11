package pe.edu.utp.crisol.solicitud.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.CorporateClientRepository;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.historial.web.dto.HistorialEstadoResponse;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.pedido.web.dto.OrderDetailResponse;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;
import pe.edu.utp.crisol.solicitud.web.dto.CreateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.EvaluateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.RequestDetailResponse;
import pe.edu.utp.crisol.solicitud.web.dto.RequestLineInput;
import pe.edu.utp.crisol.solicitud.web.dto.RequestQueueItemResponse;
import pe.edu.utp.crisol.solicitud.web.dto.RequestTrackingResponse;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static pe.edu.utp.crisol.solicitud.domain.RequestStatus.EN_EVALUACION;
import static pe.edu.utp.crisol.solicitud.domain.RequestStatus.EVALUADA;
import static pe.edu.utp.crisol.solicitud.domain.RequestStatus.INVIABLE;
import static pe.edu.utp.crisol.solicitud.domain.RequestStatus.REGISTRADA;

@Service
public class SolicitudCotizacionService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");
    private static final List<RequestStatus> PENDING_STATES = List.of(REGISTRADA, EN_EVALUACION);

    private final SolicitudCotizacionRepository requests;
    private final UserAccountRepository users;
    private final CorporateClientRepository clients;
    private final ProductRepository products;
    private final HistorialEstadoService history;
    private final CotizacionRepository quotes;
    private final PedidoRepository orders;

    public SolicitudCotizacionService(SolicitudCotizacionRepository requests,
                                      UserAccountRepository users,
                                      CorporateClientRepository clients,
                                      ProductRepository products,
                                      HistorialEstadoService history,
                                      CotizacionRepository quotes,
                                      PedidoRepository orders) {
        this.requests = requests;
        this.users = users;
        this.clients = clients;
        this.products = products;
        this.history = history;
        this.quotes = quotes;
        this.orders = orders;
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENTE')")
    public RequestDetailResponse register(CreateRequestInput input, UserPrincipal principal) {
        if (input.productos() == null || input.productos().isEmpty() || input.plazoRequerido() == null) {
            throw new InvalidBusinessRequestException("Selecciona al menos un producto e indica el plazo requerido.");
        }
        if (input.productos().stream().anyMatch(line -> line == null || line.idProducto() == null
                || line.idProducto() <= 0 || line.cantidad() == null || line.cantidad() <= 0)) {
            throw new InvalidBusinessRequestException("Cada producto debe existir y tener una cantidad mayor que cero.");
        }
        UserAccount customer = requireActiveAccount(principal, RoleName.CLIENTE);
        CorporateClient client = customer.getClient();
        if (client == null || principal.idCliente() == null
                || !client.getId().equals(principal.idCliente())) {
            throw new AccessDeniedException("La sesión no tiene una empresa cliente válida.");
        }
        client = clients.findById(client.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la empresa de la sesión."));
        if (client.getStatus() != AccountStatus.ACTIVO) {
            throw new InvalidBusinessRequestException("La empresa asociada no está activa.");
        }

        Map<Integer, Product> selectedProducts = resolveAvailableProducts(input.productos());
        SolicitudCotizacion request = new SolicitudCotizacion(
                nextRequestCode(), LocalDateTime.now(BUSINESS_ZONE), input.plazoRequerido(),
                input.observaciones(), client, customer);
        for (RequestLineInput line : input.productos()) {
            request.addDetail(selectedProducts.get(line.idProducto()), line.cantidad());
        }

        SolicitudCotizacion saved = requests.saveAndFlush(request);
        history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, saved.getId(), null,
                REGISTRADA.name(), customer.getId());
        return RequestDetailResponse.from(saved);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public List<RequestQueueItemResponse> listPending(UserPrincipal principal) {
        requireActiveAccount(principal, RoleName.ASESOR);
        return requests.findByStatusInOrderByRegistrationDateAsc(PENDING_STATES)
                .stream().map(RequestQueueItemResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse getForEvaluation(Integer id, UserPrincipal principal) {
        requireActiveAccount(principal, RoleName.ASESOR);
        SolicitudCotizacion request = requests.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la solicitud solicitada."));
        return RequestDetailResponse.from(request);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public List<RequestDetailResponse> listMine(UserPrincipal principal) {
        UserAccount customer = requireActiveAccount(principal, RoleName.CLIENTE);
        Integer clientId = requireCustomerClient(customer, principal);
        return requests.findByClientIdOrderByRegistrationDateDesc(clientId).stream()
                .map(RequestDetailResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public RequestDetailResponse getMine(Integer id, UserPrincipal principal) {
        UserAccount customer = requireActiveAccount(principal, RoleName.CLIENTE);
        Integer clientId = requireCustomerClient(customer, principal);
        return requests.findByIdAndClientId(id, clientId)
                .map(RequestDetailResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontr\u00f3 la solicitud solicitada."));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public RequestTrackingResponse getTracking(Integer id, UserPrincipal principal) {
        UserAccount customer = requireActiveAccount(principal, RoleName.CLIENTE);
        Integer clientId = requireCustomerClient(customer, principal);
        SolicitudCotizacion request = requests.findByIdAndClientId(id, clientId)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontr\u00f3 la solicitud solicitada."));

        List<QuoteResponse> quoteResponses = quotes.findByRequestIdAndStatusInOrderByVersionAsc(id,
                        List.of(QuoteStatus.ENVIADA, QuoteStatus.ACEPTADA, QuoteStatus.RECHAZADA,
                                QuoteStatus.CAMBIOS_SOLICITADOS, QuoteStatus.VENCIDA))
                .stream().map(QuoteResponse::from).toList();
        List<OrderDetailResponse> orderResponses = orders.findWithDetailsByQuoteRequestId(id).stream()
                .map(OrderDetailResponse::from).toList();
        List<HistorialEstadoResponse> requestHistory = history.getHistory(
                HistorialEstado.TIPO_SOLICITUD, id, null, null, principal);
        return new RequestTrackingResponse(RequestDetailResponse.from(request), quoteResponses,
                orderResponses, requestHistory);
    }

    private Integer requireCustomerClient(UserAccount customer, UserPrincipal principal) {
        CorporateClient client = customer.getClient();
        if (client == null || principal.idCliente() == null || !client.getId().equals(principal.idCliente())) {
            throw new AccessDeniedException("La sesi\u00f3n no tiene una empresa cliente v\u00e1lida.");
        }
        return client.getId();
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse startEvaluation(Integer id, UserPrincipal principal) {
        UserAccount advisor = requireActiveAccount(principal, RoleName.ASESOR);
        SolicitudCotizacion request = lockRequest(id);
        RequestStatus previous = request.getStatus();
        request.startEvaluation();
        history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(), previous.name(),
                EN_EVALUACION.name(), advisor.getId());
        return detailAfterChange(id);
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse evaluate(Integer id, EvaluateRequestInput input, UserPrincipal principal) {
        UserAccount advisor = requireActiveAccount(principal, RoleName.ASESOR);
        if (input.viable() == null) {
            throw new InvalidBusinessRequestException("Indica si la solicitud es viable.");
        }
        if (!input.viable() && (input.motivo() == null || input.motivo().isBlank())) {
            throw new InvalidBusinessRequestException("Indica el motivo de no viabilidad.");
        }

        SolicitudCotizacion request = lockRequest(id);
        RequestStatus previous = request.getStatus();
        RequestStatus next = input.viable() ? EVALUADA : INVIABLE;
        request.evaluate(input.viable());
        if (!input.viable()) {
            request.addNonViableReason(input.motivo());
        }
        history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(), previous.name(), next.name(),
                advisor.getId());
        return detailAfterChange(id);
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse addObservation(Integer id, String observation, UserPrincipal principal) {
        UserAccount advisor = requireActiveAccount(principal, RoleName.ASESOR);
        SolicitudCotizacion request = lockRequest(id);
        if (request.getStatus() != EN_EVALUACION) {
            throw new pe.edu.utp.crisol.solicitud.domain.InvalidStateTransitionException(
                    request.getStatus(), EN_EVALUACION);
        }
        request.addAdvisorObservation(observation);
        return detailAfterChange(id);
    }

    private UserAccount requireActiveAccount(UserPrincipal principal, RoleName expectedRole) {
        if (principal == null) {
            throw new AccessDeniedException("La sesión no contiene una identidad autenticada.");
        }
        UserAccount account = users.findById(principal.idUsuario())
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está disponible."));
        if (account.getStatus() != AccountStatus.ACTIVO || account.getRole().getName() != expectedRole) {
            throw new AccessDeniedException("La cuenta no tiene acceso a esta operación.");
        }
        return account;
    }

    private Map<Integer, Product> resolveAvailableProducts(Collection<RequestLineInput> lines) {
        List<Integer> ids = lines.stream().map(RequestLineInput::idProducto).distinct().toList();
        Map<Integer, Product> found = new HashMap<>();
        products.findAllById(ids).forEach(product -> found.put(product.getId(), product));
        if (found.size() != ids.size()) {
            throw new InvalidBusinessRequestException("Uno o más productos no existen en el catálogo.");
        }
        if (found.values().stream().anyMatch(product -> !product.isAvailable())) {
            throw new InvalidBusinessRequestException("Uno o más productos no están disponibles.");
        }
        return found;
    }

    private SolicitudCotizacion lockRequest(Integer id) {
        return requests.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la solicitud solicitada."));
    }

    private RequestDetailResponse detailAfterChange(Integer id) {
        SolicitudCotizacion current = requests.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la solicitud solicitada."));
        return RequestDetailResponse.from(current);
    }

    private String nextRequestCode() {
        return "SOL-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase(java.util.Locale.ROOT);
    }
}
