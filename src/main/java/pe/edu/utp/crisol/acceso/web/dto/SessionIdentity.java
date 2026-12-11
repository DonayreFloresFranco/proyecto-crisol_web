package pe.edu.utp.crisol.acceso.web.dto;

import pe.edu.utp.crisol.acceso.domain.RoleName;

import java.util.List;

public record SessionIdentity(
        Integer idUsuario,
        String nombreCompleto,
        String correo,
        RoleName rol,
        Integer idCliente,
        String razonSocialCliente,
        List<String> permisos) {
}
