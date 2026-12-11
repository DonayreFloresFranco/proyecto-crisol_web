package pe.edu.utp.crisol.acceso.service;

import org.springframework.stereotype.Component;
import pe.edu.utp.crisol.acceso.security.RoleUseCases;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.web.dto.SessionIdentity;

@Component
public class SessionIdentityMapper {

    public SessionIdentity from(UserPrincipal principal) {
        return new SessionIdentity(
                principal.idUsuario(),
                principal.nombreCompleto(),
                principal.correo(),
                principal.rol(),
                principal.idCliente(),
                principal.razonSocialCliente(),
                RoleUseCases.forRole(principal.rol()));
    }
}
