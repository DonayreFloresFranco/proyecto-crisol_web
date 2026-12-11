package pe.edu.utp.crisol.pedido.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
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
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.pedido.domain.InvalidOrderTransitionException;
import pe.edu.utp.crisol.pedido.domain.Pedido;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.pedido.web.dto.OrderDetailResponse;
import pe.edu.utp.crisol.pedido.web.dto.OrderSummaryResponse;
import pe.edu.utp.crisol.pedido.web.dto.UpdateOrderStatusInput;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PedidoService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");

    private final PedidoRepository orders;
    private final CotizacionRepository quotes;
    private final UserAccountRepository users;
    private final HistorialEstadoService history;

    public PedidoService(PedidoRepository orders, CotizacionRepository quotes,
                         UserAccountRepository users, HistorialEstadoService history) {
        this.orders = orders;
        this.quotes = quotes;
        this.users = users;
        this.history = history;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public List<QuoteResponse> listAcceptedQuotes(UserPrincipal principal) {
        requireResponsible(principal);
        return quotes.findByStatusInOrderByIssueDateAsc(List.of(QuoteStatus.ACEPTADA)).stream()
                .filter(quote -> !orders.existsByQuoteId(quote.getId()))
                .map(QuoteResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public QuoteResponse getAcceptedQuote(Integer id, UserPrincipal principal) {
        requireResponsible(principal);
        Cotizacion quote = quotes.findWithDetailsById(id).orElseThrow(() -> notFound());
        if (quote.getStatus() != QuoteStatus.ACEPTADA || orders.existsByQuoteId(id)) {
            throw new InvalidBusinessRequestException("La cotización no está disponible para generar un pedido.");
        }
        return QuoteResponse.from(quote);
    }

    @Transactional
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public OrderDetailResponse createFromQuote(Integer idQuote, UserPrincipal principal) {
        UserAccount responsible = requireResponsible(principal);
        Cotizacion quote = quotes.findByIdForUpdate(idQuote).orElseThrow(() -> notFound());
        if (quote.getStatus() != QuoteStatus.ACEPTADA) {
            throw new InvalidBusinessRequestException("Solo se pueden generar pedidos desde cotizaciones ACEPTADA.");
        }
        if (orders.existsByQuoteId(idQuote)) {
            throw new DuplicateResourceException("Ya existe un pedido para esta cotización.");
        }

        Pedido order = new Pedido(nextCode(), LocalDateTime.now(BUSINESS_ZONE), quote, responsible);
        Pedido saved;
        try {
            saved = orders.saveAndFlush(order);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException("Ya existe un pedido para esta cotización.");
        }

        history.recordStateChange(HistorialEstado.TIPO_PEDIDO, saved.getId(), null,
                PedidoStatus.GENERADO.name(), responsible.getId());

        SolicitudCotizacion request = quote.getRequest();
        RequestStatus previousStatus = request.getStatus();
        request.close();
        history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(),
                previousStatus.name(), RequestStatus.CERRADA.name(), responsible.getId());

        return OrderDetailResponse.from(saved);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public List<OrderSummaryResponse> listOrders(UserPrincipal principal) {
        requireResponsible(principal);
        return orders.findAllByOrderByGenerationDateDesc().stream().map(OrderSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public OrderDetailResponse getOrder(Integer id, UserPrincipal principal) {
        requireResponsible(principal);
        return OrderDetailResponse.from(loadOrder(id));
    }

    @Transactional
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public OrderDetailResponse updateStatus(Integer id, UpdateOrderStatusInput input, UserPrincipal principal) {
        UserAccount responsible = requireResponsible(principal);
        if (input.estado() == null) {
            throw new InvalidBusinessRequestException("Indica el nuevo estado del pedido.");
        }
        Pedido order = orders.findByIdForUpdate(id).orElseThrow(() -> notFound());
        if (order.getStatus() == PedidoStatus.ATENDIDO) {
            throw new InvalidOrderTransitionException("No se puede modificar un pedido ATENDIDO.");
        }

        PedidoStatus previous = order.getStatus();
        switch (input.estado()) {
            case EN_ATENCION -> order.startAttention(input.observacion());
            case ATENDIDO -> order.finishAttention(input.observacion());
            case GENERADO -> throw new InvalidOrderTransitionException(previous, input.estado());
        }
        history.recordStateChange(HistorialEstado.TIPO_PEDIDO, order.getId(),
                previous.name(), input.estado().name(), responsible.getId());
        orders.saveAndFlush(order);
        return OrderDetailResponse.from(order);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public List<OrderSummaryResponse> listMine(UserPrincipal principal) {
        UserAccount customer = requireCustomer(principal);
        return orders.findByQuoteRequestClientIdOrderByGenerationDateDesc(customer.getClient().getId()).stream()
                .map(OrderSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public OrderDetailResponse getMine(Integer id, UserPrincipal principal) {
        UserAccount customer = requireCustomer(principal);
        Pedido order = loadOrder(id);
        Integer companyId = customer.getClient() == null ? null : customer.getClient().getId();
        if (companyId == null || !companyId.equals(order.getQuote().getRequest().getClient().getId())) {
            throw notFound();
        }
        return OrderDetailResponse.from(order);
    }

    private Pedido loadOrder(Integer id) {
        return orders.findWithDetailsById(id).orElseThrow(() -> notFound());
    }

    private UserAccount requireResponsible(UserPrincipal principal) {
        return requireRole(principal, RoleName.RESPONSABLE_PEDIDOS);
    }

    private UserAccount requireCustomer(UserPrincipal principal) {
        return requireRole(principal, RoleName.CLIENTE);
    }

    private UserAccount requireRole(UserPrincipal principal, RoleName role) {
        if (principal == null) {
            throw new AccessDeniedException("La sesión no contiene una identidad autenticada.");
        }
        UserAccount account = users.findById(principal.idUsuario())
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está disponible."));
        if (account.getStatus() != AccountStatus.ACTIVO || account.getRole().getName() != role) {
            throw new AccessDeniedException("La cuenta no tiene acceso a esta operación.");
        }
        return account;
    }

    private String nextCode() {
        return "PED-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase(Locale.ROOT);
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("No se encontró el pedido solicitado.");
    }
}
