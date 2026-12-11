package pe.edu.utp.crisol.cotizacion.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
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
import pe.edu.utp.crisol.cotizacion.domain.RespuestaCotizacion;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.cotizacion.web.dto.CotizacionNoViableInput;
import pe.edu.utp.crisol.cotizacion.web.dto.CreateQuoteInput;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteLineInput;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteSummaryResponse;
import pe.edu.utp.crisol.cotizacion.web.dto.RespondQuoteInput;
import pe.edu.utp.crisol.cotizacion.web.dto.UpdateQuoteInput;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.solicitud.domain.DetalleSolicitud;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;
import pe.edu.utp.crisol.solicitud.web.dto.RequestQueueItemResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.BORRADOR;
import static pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.CAMBIOS_SOLICITADOS;
import static pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.ENVIADA;
import static pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.REEMPLAZADA;
import static pe.edu.utp.crisol.cotizacion.domain.QuoteStatus.VENCIDA;

@Service
public class CotizacionService {

    private static final BigDecimal IGV_RATE = new BigDecimal("0.18");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");
    private static final List<QuoteStatus> CLIENT_VISIBLE_STATES = List.of(ENVIADA, QuoteStatus.ACEPTADA,
            QuoteStatus.RECHAZADA, CAMBIOS_SOLICITADOS, VENCIDA);

    private final CotizacionRepository quotes;
    private final SolicitudCotizacionRepository requests;
    private final UserAccountRepository users;
    private final HistorialEstadoService history;

    public CotizacionService(CotizacionRepository quotes, SolicitudCotizacionRepository requests,
                             UserAccountRepository users, HistorialEstadoService history) {
        this.quotes = quotes;
        this.requests = requests;
        this.users = users;
        this.history = history;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public List<RequestQueueItemResponse> listEvaluatedRequests(UserPrincipal principal) {
        requireActive(principal, RoleName.ASESOR);
        return requests.findByStatusInOrderByRegistrationDateAsc(List.of(RequestStatus.EVALUADA)).stream()
                .map(RequestQueueItemResponse::from).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse createDraft(Integer requestId, CreateQuoteInput input, UserPrincipal principal) {
        UserAccount advisor = requireActive(principal, RoleName.ASESOR);
        SolicitudCotizacion request = loadRequest(requestId);
        if (request.getStatus() != RequestStatus.EVALUADA) {
            throw new InvalidBusinessRequestException("La solicitud debe estar EVALUADA para cotizar.");
        }
        if (quotes.existsByRequestIdAndStatus(requestId, BORRADOR)
                || quotes.existsByRequestIdAndVersion(requestId, 1)) {
            throw new InvalidBusinessRequestException("Esta solicitud ya tiene una cotización inicial.");
        }

        Map<Integer, Product> allowedProducts = requestedProducts(request);
        Cotizacion quote = buildQuote(request, advisor, 1, input);
        applyLines(quote, input.lineas(), allowedProducts);
        quote.calculateTotals(IGV_RATE);

        Cotizacion saved = quotes.saveAndFlush(quote);
        history.recordStateChange(HistorialEstado.TIPO_COTIZACION, saved.getId(), null, BORRADOR.name(), advisor.getId());
        return QuoteResponse.from(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse updateDraft(Integer id, UpdateQuoteInput input, UserPrincipal principal) {
        UserAccount advisor = requireActive(principal, RoleName.ASESOR);
        Cotizacion quote = loadQuote(id);
        if (quote.getStatus() != BORRADOR) {
            throw new InvalidBusinessRequestException("Solo se puede editar una cotización en BORRADOR.");
        }
        Map<Integer, Product> allowedProducts = requestedProducts(quote.getRequest());
        quote.getDetails().clear();
        applyLines(quote, input.lineas(), allowedProducts);
        quote.calculateTotals(IGV_RATE);
        return QuoteResponse.from(quotes.saveAndFlush(quote));
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse send(Integer id, UserPrincipal principal) {
        UserAccount advisor = requireActive(principal, RoleName.ASESOR);
        Cotizacion quote = quotes.findByIdForUpdate(id).orElseThrow(() -> notFound());
        if (quote.getStatus() != BORRADOR) {
            throw new InvalidBusinessRequestException("Solo se puede enviar una cotización en BORRADOR.");
        }
        if (quote.getDetails().isEmpty() || quote.getSubtotal().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBusinessRequestException("No se puede enviar una cotización incompleta.");
        }
        QuoteStatus previous = quote.getStatus();
        quote.send();
        SolicitudCotizacion request = quote.getRequest();
        RequestStatus previousRequestStatus = request.getStatus();
        if (previousRequestStatus == RequestStatus.EVALUADA) {
            request.markQuoted();
        } else if (previousRequestStatus != RequestStatus.COTIZADA) {
            throw new InvalidBusinessRequestException(
                    "La solicitud debe estar EVALUADA o COTIZADA para enviar esta cotizaciÃ³n.");
        }
        history.recordStateChange(HistorialEstado.TIPO_COTIZACION, quote.getId(),
                previous.name(), ENVIADA.name(), advisor.getId());
        if (previousRequestStatus == RequestStatus.EVALUADA) {
            history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(),
                    previousRequestStatus.name(), RequestStatus.COTIZADA.name(), advisor.getId());
        }
        return QuoteResponse.from(quotes.saveAndFlush(quote));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public List<QuoteSummaryResponse> listAdvisorQuotes(UserPrincipal principal) {
        requireActive(principal, RoleName.ASESOR);
        return quotes.findAllByOrderByIssueDateDesc().stream().map(QuoteSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public List<QuoteSummaryResponse> listChangeRequests(UserPrincipal principal) {
        requireActive(principal, RoleName.ASESOR);
        return quotes.findByStatusInOrderByIssueDateAsc(List.of(CAMBIOS_SOLICITADOS)).stream()
                .map(QuoteSummaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse getForAdvisor(Integer id, UserPrincipal principal) {
        requireActive(principal, RoleName.ASESOR);
        return QuoteResponse.from(loadQuote(id));
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse createNewVersion(Integer id, CreateQuoteInput input, UserPrincipal principal) {
        UserAccount advisor = requireActive(principal, RoleName.ASESOR);
        Cotizacion previous = quotes.findByIdForUpdate(id).orElseThrow(() -> notFound());
        if (previous.getStatus() != CAMBIOS_SOLICITADOS) {
            throw new InvalidBusinessRequestException(
                    "Solo se puede crear una nueva versión desde CAMBIOS_SOLICITADOS.");
        }
        SolicitudCotizacion request = previous.getRequest();

        previous.replace();
        history.recordStateChange(HistorialEstado.TIPO_COTIZACION, previous.getId(),
                CAMBIOS_SOLICITADOS.name(), REEMPLAZADA.name(), advisor.getId());

        int nextVersion = previous.getVersion() + 1;
        Cotizacion fresh = buildQuote(request, advisor, nextVersion, input);
        applyLines(fresh, input.lineas(), requestedProducts(request));
        fresh.calculateTotals(IGV_RATE);
        Cotizacion saved = quotes.saveAndFlush(fresh);
        history.recordStateChange(HistorialEstado.TIPO_COTIZACION, saved.getId(),
                null, BORRADOR.name(), advisor.getId());
        return QuoteResponse.from(saved);
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse rejectChangesAsNotViable(Integer id, CotizacionNoViableInput input,
                                                  UserPrincipal principal) {
        UserAccount advisor = requireActive(principal, RoleName.ASESOR);
        Cotizacion quote = quotes.findByIdForUpdate(id).orElseThrow(() -> notFound());
        if (quote.getStatus() != CAMBIOS_SOLICITADOS) {
            throw new InvalidBusinessRequestException("La cotización no está en CAMBIOS_SOLICITADOS.");
        }
        SolicitudCotizacion request = quote.getRequest();
        RequestStatus previousStatus = request.getStatus();
        request.markInviableAfterReview();
        request.addNonViableReason(input.motivo());
        history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(),
                previousStatus.name(), RequestStatus.INVIABLE.name(), advisor.getId());
        quotes.saveAndFlush(quote);
        return QuoteResponse.from(quote);
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENTE')")
    public List<QuoteSummaryResponse> listMine(UserPrincipal principal) {
        UserAccount customer = requireActive(principal, RoleName.CLIENTE);
        return quotes.findByRequestClientIdOrderByIssueDateDesc(customer.getClient().getId()).stream()
                .filter(quote -> CLIENT_VISIBLE_STATES.contains(quote.getStatus()))
                .map(quote -> {
                    expireIfNeeded(quote, customer);
                    return QuoteSummaryResponse.from(quote);
                })
                .toList();
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENTE')")
    public QuoteResponse getMine(Integer id, UserPrincipal principal) {
        UserAccount customer = requireActive(principal, RoleName.CLIENTE);
        Cotizacion quote = loadQuoteOwnedBy(id, customer);
        expireIfNeeded(quote, customer);
        return QuoteResponse.from(quote);
    }

    @Transactional
    @PreAuthorize("hasRole('CLIENTE')")
    public QuoteResponse respond(Integer id, RespondQuoteInput input, UserPrincipal principal) {
        UserAccount customer = requireActive(principal, RoleName.CLIENTE);
        Cotizacion quote = quotes.findByIdForUpdate(id).orElseThrow(() -> notFound());
        requireOwnership(quote, customer);
        expireIfNeeded(quote, customer);

        if (quote.getStatus() != ENVIADA) {
            throw new InvalidBusinessRequestException(
                    "Esta cotización ya no puede ser respondida: " + quote.getStatus() + ".");
        }
        if (quote.getResponse() != null) {
            throw new InvalidBusinessRequestException("Esta versión ya tiene una respuesta registrada.");
        }

        ResponseType type = responseType(input.accion());
        if (type == ResponseType.SOLICITUD_CAMBIOS && (input.comentario() == null || input.comentario().isBlank())) {
            throw new InvalidBusinessRequestException("Indica los cambios solicitados.");
        }

        quote.setResponse(new RespuestaCotizacion(quote, type, LocalDateTime.now(BUSINESS_ZONE),
                input.comentario(), customer));
        SolicitudCotizacion request = quote.getRequest();
        RequestStatus previousRequestStatus = request.getStatus();

        switch (type) {
            case ACEPTACION -> {
                quote.markAccepted();
                history.recordStateChange(HistorialEstado.TIPO_COTIZACION, quote.getId(),
                        ENVIADA.name(), QuoteStatus.ACEPTADA.name(), customer.getId());
            }
            case RECHAZO -> {
                quote.markRejected();
                request.close();
                history.recordStateChange(HistorialEstado.TIPO_COTIZACION, quote.getId(),
                        ENVIADA.name(), QuoteStatus.RECHAZADA.name(), customer.getId());
                history.recordStateChange(HistorialEstado.TIPO_SOLICITUD, request.getId(),
                        previousRequestStatus.name(), RequestStatus.CERRADA.name(), customer.getId());
            }
            case SOLICITUD_CAMBIOS -> {
                quote.markChangesRequested();
                history.recordStateChange(HistorialEstado.TIPO_COTIZACION, quote.getId(),
                        ENVIADA.name(), CAMBIOS_SOLICITADOS.name(), customer.getId());
            }
        }
        return QuoteResponse.from(quotes.saveAndFlush(quote));
    }

    private Cotizacion buildQuote(SolicitudCotizacion request, UserAccount advisor, int version,
                                  CreateQuoteInput input) {
        return new Cotizacion(nextCode(), version, LocalDateTime.now(BUSINESS_ZONE), input.fechaVigencia(),
                input.condiciones(), input.plazoEntregaDias(), request, advisor);
    }

    private void applyLines(Cotizacion quote, List<QuoteLineInput> lines, Map<Integer, Product> allowedProducts) {
        if (lines == null || lines.isEmpty()) {
            throw new InvalidBusinessRequestException("La cotización debe tener al menos un producto.");
        }
        for (QuoteLineInput line : lines) {
            if (line.cantidad() == null || line.cantidad() <= 0
                    || line.precioUnitario() == null || line.precioUnitario().compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidBusinessRequestException("Cantidad y precio unitario deben ser mayores que cero.");
            }
            Product product = allowedProducts.get(line.idProducto());
            if (product == null) {
                throw new InvalidBusinessRequestException("El producto no pertenece a la solicitud.");
            }
            quote.addDetail(product, line.cantidad(), line.precioUnitario());
        }
    }

    private Map<Integer, Product> requestedProducts(SolicitudCotizacion request) {
        Map<Integer, Product> products = new HashMap<>();
        for (DetalleSolicitud detail : request.getDetails()) {
            products.put(detail.getProduct().getId(), detail.getProduct());
        }
        return products;
    }

    private ResponseType responseType(String action) {
        if (action == null) {
            throw new InvalidBusinessRequestException("Indica una acción de respuesta.");
        }
        return switch (action.trim().toUpperCase(Locale.ROOT)) {
            case "ACEPTAR" -> ResponseType.ACEPTACION;
            case "RECHAZAR" -> ResponseType.RECHAZO;
            case "SOLICITAR_CAMBIOS" -> ResponseType.SOLICITUD_CAMBIOS;
            default -> throw new InvalidBusinessRequestException("Acción de respuesta no válida.");
        };
    }

    private void expireIfNeeded(Cotizacion quote, UserAccount actor) {
        if (quote.getStatus() != ENVIADA) {
            return;
        }
        if (quote.getValidityDate().isBefore(LocalDate.now(BUSINESS_ZONE))) {
            quote.expire();
            history.recordStateChange(HistorialEstado.TIPO_COTIZACION, quote.getId(),
                    ENVIADA.name(), VENCIDA.name(), actor.getId());
        }
    }

    private Cotizacion loadQuote(Integer id) {
        return quotes.findWithDetailsById(id).orElseThrow(() -> notFound());
    }

    private Cotizacion loadQuoteOwnedBy(Integer id, UserAccount customer) {
        Cotizacion quote = loadQuote(id);
        requireOwnership(quote, customer);
        return quote;
    }

    private void requireOwnership(Cotizacion quote, UserAccount customer) {
        Integer companyId = customer.getClient() == null ? null : customer.getClient().getId();
        if (companyId == null || !companyId.equals(quote.getRequest().getClient().getId())
                || quote.getStatus() == BORRADOR || quote.getStatus() == REEMPLAZADA) {
            throw notFound();
        }
    }

    private SolicitudCotizacion loadRequest(Integer id) {
        return requests.findWithDetailsById(id).orElseThrow(() -> notFound());
    }

    private UserAccount requireActive(UserPrincipal principal, RoleName expected) {
        if (principal == null) {
            throw new AccessDeniedException("La sesión no contiene una identidad autenticada.");
        }
        UserAccount account = users.findById(principal.idUsuario())
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está disponible."));
        if (account.getStatus() != AccountStatus.ACTIVO || account.getRole().getName() != expected) {
            throw new AccessDeniedException("La cuenta no tiene acceso a esta operación.");
        }
        return account;
    }

    private String nextCode() {
        return "COT-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16).toUpperCase(Locale.ROOT);
    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("No se encontró el recurso solicitado.");
    }
}
