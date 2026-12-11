package pe.edu.utp.crisol.pedido.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.pedido.service.PedidoService;
import pe.edu.utp.crisol.pedido.web.dto.OrderDetailResponse;
import pe.edu.utp.crisol.pedido.web.dto.OrderSummaryResponse;
import pe.edu.utp.crisol.pedido.web.dto.UpdateOrderStatusInput;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class PedidoController {

    private final PedidoService orders;

    public PedidoController(PedidoService orders) {
        this.orders = orders;
    }

    @GetMapping("/accepted-quotes")
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public List<QuoteResponse> acceptedQuotes(@AuthenticationPrincipal UserPrincipal principal) {
        return orders.listAcceptedQuotes(principal);
    }

    @GetMapping("/accepted-quotes/{id}")
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public QuoteResponse acceptedQuote(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return orders.getAcceptedQuote(id, principal);
    }

    @PostMapping("/from-quote/{idQuote}")
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDetailResponse create(@PathVariable Integer idQuote,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        return orders.createFromQuote(idQuote, principal);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<OrderSummaryResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return orders.listMine(principal);
    }

    @GetMapping("/mine/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public OrderDetailResponse mineDetail(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return orders.getMine(id, principal);
    }

    @GetMapping
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public List<OrderSummaryResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return orders.listOrders(principal);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public OrderDetailResponse detail(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return orders.getOrder(id, principal);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('RESPONSABLE_PEDIDOS')")
    public OrderDetailResponse updateStatus(@PathVariable Integer id,
                                            @Valid @RequestBody UpdateOrderStatusInput input,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return orders.updateStatus(id, input, principal);
    }
}
