package pe.edu.utp.crisol.cotizacion.domain;

public class InvalidQuoteTransitionException extends RuntimeException {

    public InvalidQuoteTransitionException(Object current, Object requested) {
        super("Transición de cotización no permitida: " + current + " → " + requested + ".");
    }

    public InvalidQuoteTransitionException(String message) {
        super(message);
    }
}
