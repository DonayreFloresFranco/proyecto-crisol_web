package pe.edu.utp.crisol.acceso.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CorporateClientRequest(
        @NotBlank @Pattern(regexp = "\\d{11}") String ruc,
        @NotBlank @Size(max = 150) String razonSocial,
        @NotBlank @Size(max = 80) String sector,
        @NotBlank @Email @Size(max = 120) String correoContacto,
        @Size(max = 20) String telefono,
        @Size(max = 200) String direccion) {
}
