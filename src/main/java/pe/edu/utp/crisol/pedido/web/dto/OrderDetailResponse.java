package pe.edu.utp.crisol.pedido.web.dto;

import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.pedido.domain.Pedido;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;

import java.time.LocalDateTime;

public record OrderDetailResponse(
        Integer idPedido,
        String codigo,
        PedidoStatus estado,
        LocalDateTime fechaGeneracion,
        String observaciones,
        String nombreResponsable,
        QuoteResponse cotizacion) {

    public static OrderDetailResponse from(Pedido order) {
        return new OrderDetailResponse(
                order.getId(), order.getCode(), order.getStatus(), order.getGenerationDate(),
                order.getObservations(), order.getResponsible().getFullName(),
                QuoteResponse.from(order.getQuote()));
    }
}
