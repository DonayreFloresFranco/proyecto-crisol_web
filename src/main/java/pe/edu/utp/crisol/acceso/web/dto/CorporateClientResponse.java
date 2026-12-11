package pe.edu.utp.crisol.acceso.web.dto;

import pe.edu.utp.crisol.acceso.domain.AccountStatus;
import pe.edu.utp.crisol.acceso.domain.CorporateClient;

public record CorporateClientResponse(
        Integer idCliente,
        String ruc,
        String razonSocial,
        String sector,
        String correoContacto,
        String telefono,
        String direccion,
        AccountStatus estado) {

    public static CorporateClientResponse from(CorporateClient client) {
        return new CorporateClientResponse(
                client.getId(), client.getTaxId(), client.getBusinessName(), client.getSector(),
                client.getContactEmail(), client.getPhone(), client.getAddress(), client.getStatus());
    }
}
