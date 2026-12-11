package pe.edu.utp.crisol.acceso.service;

public class InvalidBusinessRequestException extends RuntimeException {

    public InvalidBusinessRequestException(String message) {
        super(message);
    }
}
