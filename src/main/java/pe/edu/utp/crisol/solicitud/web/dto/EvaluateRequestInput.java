package pe.edu.utp.crisol.solicitud.web.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

public record EvaluateRequestInput(@NotNull Boolean viable, @Size(max = 500) String motivo) {
}
