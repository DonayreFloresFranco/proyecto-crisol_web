package pe.edu.utp.crisol.solicitud.web.dto;

public record RequestLineResponse(
        Integer idProducto,
        String codigo,
        String titulo,
        String categoria,
        int cantidad,
        String observacion,
        boolean disponible) {
}
