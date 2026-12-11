package pe.edu.utp.crisol.cotizacion.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateQuoteInput(
        @NotNull @Positive Integer idSolicitud,
        @NotEmpty List<@Valid QuoteLineInput> lineas,
        @Size(max = 500) String condiciones,
        @NotNull LocalDate fechaVigencia,
        @NotNull @Positive Integer plazoEntregaDias) {
}
