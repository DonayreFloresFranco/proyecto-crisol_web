package pe.edu.utp.crisol.reportes.web.dto;

import java.time.LocalDate;
import java.util.List;

public record RequestReportResponse(
        LocalDate desde,
        LocalDate hasta,
        String estadoFiltro,
        long total,
        List<ReportCountByStatus> porEstado,
        List<ReportPeriodPoint> porPeriodo) {
}
