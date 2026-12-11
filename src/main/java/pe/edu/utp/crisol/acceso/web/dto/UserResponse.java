package pe.edu.utp.crisol.acceso.web.dto;

import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.domain.UserAccount;

public record UserResponse(
        Integer idUsuario,
        String nombreCompleto,
        String correo,
        RoleName rol,
        Integer idCliente,
        String razonSocialCliente,
        AccountStatus estado) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole().getName(),
                user.getClient() == null ? null : user.getClient().getId(),
                user.getClient() == null ? null : user.getClient().getBusinessName(),
                user.getStatus());
    }
}
