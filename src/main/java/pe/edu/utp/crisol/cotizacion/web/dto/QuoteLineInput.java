package pe.edu.utp.crisol.cotizacion.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record QuoteLineInput(
        @NotNull @Positive Integer idProducto,
        @NotNull @Positive Integer cantidad,
        @NotNull @Positive BigDecimal precioUnitario) {
}
