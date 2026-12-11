package pe.edu.utp.crisol.solicitud.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreateRequestInput(
        @NotEmpty List<@Valid RequestLineInput> productos,
        @NotNull LocalDate plazoRequerido,
        @Size(max = 500) String observaciones) {
}
