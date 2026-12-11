package pe.edu.utp.crisol.solicitud.domain;

public class InvalidStateTransitionException extends RuntimeException {

    public InvalidStateTransitionException(RequestStatus current, RequestStatus requested) {
        super("Transición de solicitud no permitida: " + current + " → " + requested + ".");
    }
}
