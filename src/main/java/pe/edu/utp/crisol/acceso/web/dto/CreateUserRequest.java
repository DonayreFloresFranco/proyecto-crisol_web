package pe.edu.utp.crisol.acceso.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.acceso.domain.RoleName;

public record CreateUserRequest(
        @NotBlank @Size(max = 120) String nombreCompleto,
        @NotBlank @Email @Size(max = 120) String correo,
        @NotNull RoleName rol,
        Integer idCliente) {
}
