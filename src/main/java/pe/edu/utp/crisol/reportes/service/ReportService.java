package pe.edu.utp.crisol.reportes.service;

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
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.repository.CotizacionRepository;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.pedido.repository.PedidoRepository;
import pe.edu.utp.crisol.reportes.web.dto.OrderReportResponse;
import pe.edu.utp.crisol.reportes.web.dto.QuoteReportResponse;
import pe.edu.utp.crisol.reportes.web.dto.ReportCountByStatus;
import pe.edu.utp.crisol.reportes.web.dto.ReportPeriodPoint;
import pe.edu.utp.crisol.reportes.web.dto.RequestReportResponse;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.repository.SolicitudCotizacionRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private static final List<QuoteStatus> NON_ISSUED_QUOTES = List.of(QuoteStatus.BORRADOR, QuoteStatus.REEMPLAZADA);
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final SolicitudCotizacionRepository requests;
    private final CotizacionRepository quotes;
    private final PedidoRepository orders;
    private final UserAccountRepository users;

    public ReportService(SolicitudCotizacionRepository requests, CotizacionRepository quotes,
                         PedidoRepository orders, UserAccountRepository users) {
        this.requests = requests;
        this.quotes = quotes;
        this.orders = orders;
        this.users = users;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ASESOR', 'RESPONSABLE_PEDIDOS')")
    public RequestReportResponse requests(LocalDate from, LocalDate to, RequestStatus status,
                                         UserPrincipal principal) {
        requireStaff(principal);
        validateDates(from, to);
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime until = to.plusDays(1).atStartOfDay();
        Map<String, Long> countByState = requests.countByStatusAndRegistrationPeriod(start, until, status)
                .stream().collect(Collectors.toMap(row -> ((RequestStatus) row[0]).name(), row -> ((Number) row[1]).longValue()));
        List<ReportCountByStatus> states = java.util.Arrays.stream(RequestStatus.values())
                .filter(value -> status == null || value == status)
                .map(value -> new ReportCountByStatus(value.name(), countByState.getOrDefault(value.name(), 0L)))
                .toList();
        List<ReportPeriodPoint> periods = requests.countByRegistrationDate(start, until, status).stream()
                .map(row -> new ReportPeriodPoint(toLocalDate(row[0]), ((Number) row[1]).longValue(), ZERO)).toList();
        return new RequestReportResponse(from, to, status == null ? null : status.name(),
                requests.countByRegistrationPeriod(start, until, status), states, periods);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ASESOR', 'RESPONSABLE_PEDIDOS')")
    public QuoteReportResponse quotes(LocalDate from, LocalDate to, QuoteStatus status,
                                      UserPrincipal principal) {
        requireStaff(principal);
        validateDates(from, to);
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime until = to.plusDays(1).atStartOfDay();
        List<Object[]> grouped = quotes.aggregateByStatusAndIssuePeriod(start, until, NON_ISSUED_QUOTES, status);
        Map<QuoteStatus, Object[]> byState = grouped.stream()
                .collect(Collectors.toMap(row -> (QuoteStatus) row[0], Function.identity()));
        List<ReportCountByStatus> states = java.util.Arrays.stream(QuoteStatus.values())
                .filter(value -> !NON_ISSUED_QUOTES.contains(value) && (status == null || value == status))
                .map(value -> new ReportCountByStatus(value.name(), number(byState.get(value), 1)))
                .toList();
        Object[] totals = quotes.aggregateIssuePeriod(start, until, NON_ISSUED_QUOTES, status);
        List<ReportPeriodPoint> periods = quotes.aggregateIssueDate(start, until, NON_ISSUED_QUOTES, status).stream()
                .map(row -> new ReportPeriodPoint(toLocalDate(row[0]), ((Number) row[1]).longValue(), decimal(row[2])))
                .toList();
        return new QuoteReportResponse(from, to, status == null ? null : status.name(), number(totals, 0),
                decimal(totals[1]), decimal(totals[2]), decimal(totals[3]), states, periods);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('ASESOR', 'RESPONSABLE_PEDIDOS')")
    public OrderReportResponse orders(LocalDate from, LocalDate to, PedidoStatus status,
                                      UserPrincipal principal) {
        requireStaff(principal);
        validateDates(from, to);
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime until = to.plusDays(1).atStartOfDay();
        List<Object[]> grouped = orders.aggregateByStatusAndGenerationPeriod(start, until, status);
        Map<PedidoStatus, Object[]> byState = grouped.stream()
                .collect(Collectors.toMap(row -> (PedidoStatus) row[0], Function.identity()));
        List<ReportCountByStatus> states = java.util.Arrays.stream(PedidoStatus.values())
                .filter(value -> status == null || value == status)
                .map(value -> new ReportCountByStatus(value.name(), number(byState.get(value), 1)))
                .toList();
        Object[] totals = orders.aggregateGenerationPeriod(start, until, status);
        List<ReportPeriodPoint> periods = orders.aggregateGenerationDate(start, until, status).stream()
                .map(row -> new ReportPeriodPoint(toLocalDate(row[0]), ((Number) row[1]).longValue(), decimal(row[2])))
                .toList();
        return new OrderReportResponse(from, to, status == null ? null : status.name(), number(totals, 0),
                decimal(totals[1]), states, periods);
    }

    private UserAccount requireStaff(UserPrincipal principal) {
        if (principal == null) throw new AccessDeniedException("La sesión no contiene una identidad autenticada.");
        UserAccount account = users.findById(principal.idUsuario())
                .orElseThrow(() -> new AccessDeniedException("La cuenta ya no está disponible."));
        RoleName role = account.getRole().getName();
        if (account.getStatus() != AccountStatus.ACTIVO || role != principal.rol()
                || (role != RoleName.ASESOR && role != RoleName.RESPONSABLE_PEDIDOS)) {
            throw new AccessDeniedException("La cuenta no tiene acceso a reportes.");
        }
        return account;
    }

    private void validateDates(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new InvalidBusinessRequestException("Indica las fechas desde y hasta.");
        }
        if (from.isAfter(to)) {
            throw new InvalidBusinessRequestException("La fecha desde no puede ser posterior a la fecha hasta.");
        }
        if (to.isAfter(LocalDate.now().plusYears(5))) {
            throw new InvalidBusinessRequestException("El rango de fechas no es válido.");
        }
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) return date;
        if (value instanceof java.sql.Date date) return date.toLocalDate();
        throw new IllegalStateException("La base de datos devolvió una fecha con formato no compatible.");
    }

    private BigDecimal decimal(Object value) {
        return value == null ? ZERO : ((BigDecimal) value).setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private long number(Object[] row, int index) {
        return row == null ? 0L : ((Number) row[index]).longValue();
    }
}
