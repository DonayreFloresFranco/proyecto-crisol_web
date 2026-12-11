package pe.edu.utp.crisol.pedido.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.edu.utp.crisol.pedido.domain.PedidoStatus;

public record UpdateOrderStatusInput(
        @NotNull PedidoStatus estado,
        @Size(max = 500) String observacion) {
}
