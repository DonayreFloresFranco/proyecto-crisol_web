package pe.edu.utp.crisol.cotizacion.web.dto;

import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record QuoteSummaryResponse(
        Integer idCotizacion,
        String codigo,
        int version,
        Integer idSolicitud,
        String codigoSolicitud,
        String razonSocial,
        LocalDateTime fechaEmision,
        LocalDate fechaVigencia,
        QuoteStatus estado,
        BigDecimal total) {

    public static QuoteSummaryResponse from(Cotizacion quote) {
        return new QuoteSummaryResponse(
                quote.getId(), quote.getCode(), quote.getVersion(), quote.getRequest().getId(),
                quote.getRequest().getCode(), quote.getRequest().getClient().getBusinessName(),
                quote.getIssueDate(), quote.getValidityDate(), quote.getStatus(), quote.getTotal());
    }
}
