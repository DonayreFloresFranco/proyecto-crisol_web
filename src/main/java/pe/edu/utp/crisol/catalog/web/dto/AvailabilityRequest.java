package pe.edu.utp.crisol.catalog.web.dto;

import jakarta.validation.constraints.NotNull;

public record AvailabilityRequest(@NotNull Boolean disponible) {
}
