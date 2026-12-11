package pe.edu.utp.crisol.solicitud.web.dto;

import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.historial.web.dto.HistorialEstadoResponse;
import pe.edu.utp.crisol.pedido.web.dto.OrderDetailResponse;

import java.util.List;

public record RequestTrackingResponse(
        RequestDetailResponse solicitud,
        List<QuoteResponse> cotizaciones,
        List<OrderDetailResponse> pedidos,
        List<HistorialEstadoResponse> historial) {
}
