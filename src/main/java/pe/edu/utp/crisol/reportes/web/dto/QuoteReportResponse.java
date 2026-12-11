package pe.edu.utp.crisol.reportes.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record QuoteReportResponse(
        LocalDate desde,
        LocalDate hasta,
        String estadoFiltro,
        long total,
        BigDecimal subtotalOfertado,
        BigDecimal igvOfertado,
        BigDecimal totalOfertado,
        List<ReportCountByStatus> porEstado,
        List<ReportPeriodPoint> porPeriodo) {
}
