package pe.edu.utp.crisol.cotizacion.web.dto;

import pe.edu.utp.crisol.cotizacion.domain.Cotizacion;
import pe.edu.utp.crisol.cotizacion.domain.QuoteStatus;
import pe.edu.utp.crisol.cotizacion.domain.ResponseType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record QuoteResponse(
        Integer idCotizacion,
        String codigo,
        int version,
        Integer idSolicitud,
        String codigoSolicitud,
        String razonSocial,
        String ruc,
        LocalDateTime fechaEmision,
        LocalDate fechaVigencia,
        String condiciones,
        int plazoEntregaDias,
        BigDecimal subtotal,
        BigDecimal igv,
        BigDecimal total,
        QuoteStatus estado,
        ResponseType tipoRespuesta,
        String comentarioRespuesta,
        List<QuoteLineResponse> lineas) {

    public static QuoteResponse from(Cotizacion quote) {
        List<QuoteLineResponse> lines = quote.getDetails().stream().map(detail -> new QuoteLineResponse(
                detail.getProduct().getId(), detail.getProduct().getCode(), detail.getProduct().getTitle(),
                detail.getQuantity(), detail.getUnitPrice(), detail.getLineTotal(), detail.getProduct().isAvailable()))
                .toList();
        return new QuoteResponse(
                quote.getId(), quote.getCode(), quote.getVersion(), quote.getRequest().getId(),
                quote.getRequest().getCode(), quote.getRequest().getClient().getBusinessName(),
                quote.getRequest().getClient().getTaxId(), quote.getIssueDate(), quote.getValidityDate(),
                quote.getConditions(), quote.getDeliveryTermDays(), quote.getSubtotal(), quote.getIgv(),
                quote.getTotal(), quote.getStatus(),
                quote.getResponse() == null ? null : quote.getResponse().getType(),
                quote.getResponse() == null ? null : quote.getResponse().getComment(), lines);
    }
}
