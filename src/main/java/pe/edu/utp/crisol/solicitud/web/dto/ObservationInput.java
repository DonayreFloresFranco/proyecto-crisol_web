package pe.edu.utp.crisol.solicitud.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ObservationInput(@NotBlank @Size(max = 500) String observacion) {
}
