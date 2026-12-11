package pe.edu.utp.crisol.catalog.web.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Size(max = 20) String codigo,
        @NotBlank @Size(max = 200) String titulo,
        @Size(max = 500) String descripcion,
        @NotBlank @Size(max = 60) String categoria,
        @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal precioReferencial,
        @NotNull Boolean disponible) {
}
