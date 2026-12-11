package pe.edu.utp.crisol.reportes.web;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;
import pe.edu.utp.crisol.reportes.service.ReportService;
import pe.edu.utp.crisol.reportes.web.dto.OrderReportResponse;
import pe.edu.utp.crisol.reportes.web.dto.QuoteReportResponse;
import pe.edu.utp.crisol.reportes.web.dto.RequestReportResponse;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('ASESOR', 'RESPONSABLE_PEDIDOS')")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/requests")
    public RequestReportResponse requests(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) RequestStatus estado,
            @AuthenticationPrincipal UserPrincipal principal) {
        return reports.requests(desde, hasta, estado, principal);
    }

    @GetMapping("/quotes")
    public QuoteReportResponse quotes(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) QuoteStatus estado,
            @AuthenticationPrincipal UserPrincipal principal) {
        return reports.quotes(desde, hasta, estado, principal);
    }

    @GetMapping("/orders")
    public OrderReportResponse orders(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(required = false) PedidoStatus estado,
            @AuthenticationPrincipal UserPrincipal principal) {
        return reports.orders(desde, hasta, estado, principal);
    }
}
