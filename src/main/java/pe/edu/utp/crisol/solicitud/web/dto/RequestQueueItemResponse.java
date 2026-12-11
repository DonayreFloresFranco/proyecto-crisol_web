package pe.edu.utp.crisol.solicitud.web.dto;

import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record RequestQueueItemResponse(
        Integer idSolicitud,
        String codigo,
        String razonSocial,
        LocalDateTime fechaRegistro,
        LocalDate plazoRequerido,
        RequestStatus estado) {

    public static RequestQueueItemResponse from(SolicitudCotizacion request) {
        return new RequestQueueItemResponse(request.getId(), request.getCode(),
                request.getClient().getBusinessName(), request.getRegistrationDate(),
                request.getRequiredBy(), request.getStatus());
    }
}
