package pe.edu.utp.crisol.solicitud.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RequestLineInput(
        @NotNull @Positive Integer idProducto,
        @NotNull @Positive Integer cantidad) {
}
