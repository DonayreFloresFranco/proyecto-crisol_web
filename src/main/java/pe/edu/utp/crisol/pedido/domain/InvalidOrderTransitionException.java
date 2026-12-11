package pe.edu.utp.crisol.pedido.domain;

public class InvalidOrderTransitionException extends RuntimeException {

    public InvalidOrderTransitionException(PedidoStatus current, PedidoStatus requested) {
        super("Transición de pedido no permitida: " + current + " → " + requested + ".");
    }

    public InvalidOrderTransitionException(String message) {
        super(message);
    }
}
