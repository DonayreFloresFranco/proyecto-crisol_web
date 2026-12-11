package pe.edu.utp.crisol.cotizacion.web.dto;

import java.math.BigDecimal;

public record QuoteLineResponse(
        Integer idProducto,
        String codigo,
        String titulo,
        int cantidad,
        BigDecimal precioUnitario,
        BigDecimal subtotal,
        boolean disponibleActual) {
}
