package pe.edu.utp.crisol.historial.web.dto;

import java.time.LocalDateTime;

public record HistorialEstadoResponse(
        String tipoEntidad,
        Integer idEntidad,
        String estadoAnterior,
        String estadoNuevo,
        LocalDateTime fechaCambio,
        String responsable) {
}
