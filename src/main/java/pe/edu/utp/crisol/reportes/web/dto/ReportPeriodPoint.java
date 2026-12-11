package pe.edu.utp.crisol.reportes.web.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReportPeriodPoint(LocalDate fecha, long cantidad, BigDecimal montoTotal) {
}
