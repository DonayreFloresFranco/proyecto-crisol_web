package pe.edu.utp.crisol.acceso.web.dto;

public record CsrfResponse(String headerName, String parameterName, String token) {
}
