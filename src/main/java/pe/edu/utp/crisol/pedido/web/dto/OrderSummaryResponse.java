package pe.edu.utp.crisol.pedido.web.dto;

import pe.edu.utp.crisol.pedido.domain.Pedido;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderSummaryResponse(
        Integer idPedido,
        String codigo,
        String codigoCotizacion,
        String razonSocial,
        BigDecimal monto,
        LocalDateTime fechaGeneracion,
        PedidoStatus estado) {

    public static OrderSummaryResponse from(Pedido order) {
        return new OrderSummaryResponse(
                order.getId(), order.getCode(), order.getQuote().getCode(),
                order.getQuote().getRequest().getClient().getBusinessName(),
                order.getQuote().getTotal(), order.getGenerationDate(), order.getStatus());
    }
}
