package pe.edu.utp.crisol.cotizacion.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RespondQuoteInput(
        @NotBlank String accion,
        @Size(max = 500) String comentario) {
}
