package pe.edu.utp.crisol.solicitud.web.dto;

import pe.edu.utp.crisol.solicitud.domain.DetalleSolicitud;
import pe.edu.utp.crisol.solicitud.domain.RequestStatus;
import pe.edu.utp.crisol.solicitud.domain.SolicitudCotizacion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record RequestDetailResponse(
        Integer idSolicitud,
        String codigo,
        LocalDateTime fechaRegistro,
        LocalDate plazoRequerido,
        String observaciones,
        RequestStatus estado,
        Integer idCliente,
        String razonSocial,
        String ruc,
        String nombreRegistrador,
        List<RequestLineResponse> productos) {

    public static RequestDetailResponse from(SolicitudCotizacion request) {
        List<RequestLineResponse> lines = request.getDetails().stream()
                .map(RequestDetailResponse::line)
                .toList();
        return new RequestDetailResponse(
                request.getId(), request.getCode(), request.getRegistrationDate(), request.getRequiredBy(),
                request.getObservations(), request.getStatus(), request.getClient().getId(),
                request.getClient().getBusinessName(), request.getClient().getTaxId(),
                request.getRegisteredBy().getFullName(), lines);
    }

    private static RequestLineResponse line(DetalleSolicitud detail) {
        return new RequestLineResponse(detail.getProduct().getId(), detail.getProduct().getCode(),
                detail.getProduct().getTitle(), detail.getProduct().getCategory(), detail.getQuantity(),
                detail.getObservation(), detail.getProduct().isAvailable());
    }
}
