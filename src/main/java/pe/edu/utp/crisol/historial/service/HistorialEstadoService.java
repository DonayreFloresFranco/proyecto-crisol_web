package pe.edu.utp.crisol.historial.service;

import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;
import pe.edu.utp.crisol.acceso.repository.UserAccountRepository;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.historial.domain.HistorialEstado;
import pe.edu.utp.crisol.historial.repository.HistorialEstadoRepository;
import pe.edu.utp.crisol.historial.web.dto.HistorialEstadoResponse;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class HistorialEstadoService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");

    private final HistorialEstadoRepository history;
    private final SolicitudCotizacionRepository requests;
    private final CotizacionRepository quotes;
    private final PedidoRepository orders;
    private final UserAccountRepository users;

    public HistorialEstadoService(HistorialEstadoRepository history, SolicitudCotizacionRepository requests,
                                  CotizacionRepository quotes, PedidoRepository orders,
                                  UserAccountRepository users) {
        this.history = history;
        this.requests = requests;
        this.quotes = quotes;
        this.orders = orders;
        this.users = users;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordStateChange(String entityType, Integer entityId, String previousState,
                                  String nextState, Integer responsibleUserId) {
        history.save(new HistorialEstado(
                entityType,
                entityId,
                previousState,
                nextState,
                LocalDateTime.now(BUSINESS_ZONE),
                responsibleUserId));
    }

    @Transactional(readOnly = true)
    public List<HistorialEstadoResponse> getHistory(String entityType, Integer entityId,
                                                     LocalDateTime from, LocalDateTime to,
                                                     UserPrincipal principal) {
        String type = normalizeType(entityType);
        if (entityId == null || entityId <= 0) {
            throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException(
                    "La fecha desde no puede ser posterior a la fecha hasta.");
        }

        UserAccount account = activeAccount(principal);
        boolean exists = switch (type) {
            case HistorialEstado.TIPO_SOLICITUD -> requests.existsById(entityId);
            case HistorialEstado.TIPO_COTIZACION -> quotes.existsById(entityId);
            case HistorialEstado.TIPO_PEDIDO -> orders.existsById(entityId);
            default -> false;
        };
        if (!exists) {
            throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
        }

        if (account.getRole().getName() == RoleName.CLIENTE) {
            Integer companyId = account.getClient() == null ? null : account.getClient().getId();
            boolean owned = companyId != null && switch (type) {
                case HistorialEstado.TIPO_SOLICITUD -> requests.existsByIdAndClientId(entityId, companyId);
                case HistorialEstado.TIPO_COTIZACION -> quotes.existsByIdAndRequestClientId(entityId, companyId);
                case HistorialEstado.TIPO_PEDIDO -> orders.existsByIdAndQuoteRequestClientId(entityId, companyId);
                default -> false;
            };
            if (!owned) {
                throw new ResourceNotFoundException("No se encontró el recurso solicitado.");
            }
        } else if (!allowedForStaff(account.getRole().getName(), type)) {
            throw new AccessDeniedException("La cuenta no tiene acceso a este historial.");
        }

        List<HistorialEstado> events;
        if (from != null && to != null) {
            events = history.findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
                    type, entityId, from, to);
        } else if (from != null) {
            events = history.findByTipoEntidadAndIdEntidadAndFechaCambioGreaterThanEqualOrderByFechaCambioAscIdAsc(
                    type, entityId, from);
        } else if (to != null) {
            events = history.findByTipoEntidadAndIdEntidadAndFechaCambioLessThanEqualOrderByFechaCambioAscIdAsc(
                    type, entityId, to);
        } else {
            events = history.findByTipoEntidadAndIdEntidadOrderByFechaCambioAscIdAsc(type, entityId);
        }
        List<Integer> responsibleIds = events.stream().map(HistorialEstado::getUsuarioId).distinct().toList();
        java.util.Map<Integer, String> responsibleNames = users.findNamesByIds(responsibleIds).stream()
                .collect(java.util.stream.Collectors.toMap(row -> (Integer) row[0], row -> (String) row[1]));
        return events.stream().map(event -> new HistorialEstadoResponse(
                event.getTipoEntidad(), event.getIdEntidad(), event.getEstadoAnterior(), event.getEstadoNuevo(),
                event.getFechaCambio(), responsibleNames.getOrDefault(event.getUsuarioId(), "Usuario no disponible")))
                .toList();
    }

    private UserAccount activeAccount(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("La sesión no contiene una identidad autenticada.");
        }
        UserAccount account = users.findById(principal.idUsuario())
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está disponible."));
        if (account.getStatus() != AccountStatus.ACTIVO || account.getRole().getName() != principal.rol()) {
            throw new AccessDeniedException("La cuenta no tiene acceso a esta operación.");
        }
        return account;
    }

    private boolean allowedForStaff(RoleName role, String type) {
        return switch (role) {
            case ASESOR -> HistorialEstado.TIPO_SOLICITUD.equals(type)
                    || HistorialEstado.TIPO_COTIZACION.equals(type);
            case RESPONSABLE_PEDIDOS -> HistorialEstado.TIPO_PEDIDO.equals(type);
            case ADMINISTRADOR, CLIENTE -> false;
        };
    }

    private String normalizeType(String entityType) {
        if (entityType == null) {
            throw new pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException(
                    "El tipo de entidad no es válido.");
        }
        String normalized = entityType.trim().toUpperCase(java.util.Locale.ROOT);
        if (!List.of(HistorialEstado.TIPO_SOLICITUD, HistorialEstado.TIPO_COTIZACION,
                HistorialEstado.TIPO_PEDIDO).contains(normalized)) {
            throw new pe.edu.utp.crisol.acceso.service.InvalidBusinessRequestException(
                    "El tipo de entidad no es válido.");
        }
        return normalized;
    }
}
