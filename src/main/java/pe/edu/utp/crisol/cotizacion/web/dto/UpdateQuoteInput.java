package pe.edu.utp.crisol.cotizacion.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record UpdateQuoteInput(@NotEmpty List<@Valid QuoteLineInput> lineas) {
}
