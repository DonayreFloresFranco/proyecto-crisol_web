package pe.edu.utp.crisol.acceso.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Email @Size(max = 120) String correo,
        @NotBlank @Size(max = 256) String contrasena) {
}
