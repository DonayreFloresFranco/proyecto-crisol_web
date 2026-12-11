package pe.edu.utp.crisol.reportes.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record OrderReportResponse(
        LocalDate desde,
        LocalDate hasta,
        String estadoFiltro,
        long total,
        BigDecimal montoTotal,
        List<ReportCountByStatus> porEstado,
        List<ReportPeriodPoint> porPeriodo) {
}
