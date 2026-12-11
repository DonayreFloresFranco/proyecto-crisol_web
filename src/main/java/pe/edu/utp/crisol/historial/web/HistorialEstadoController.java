package pe.edu.utp.crisol.historial.web;

import jakarta.validation.constraints.Positive;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.historial.service.HistorialEstadoService;
import pe.edu.utp.crisol.historial.web.dto.HistorialEstadoResponse;

import java.time.LocalDateTime;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/history")
public class HistorialEstadoController {

    private final HistorialEstadoService history;

    public HistorialEstadoController(HistorialEstadoService history) {
        this.history = history;
    }

    @GetMapping("/{tipoEntidad}/{idEntidad}")
    @PreAuthorize("hasAnyRole('ASESOR', 'RESPONSABLE_PEDIDOS', 'CLIENTE')")
    public List<HistorialEstadoResponse> getHistory(
            @PathVariable String tipoEntidad,
            @PathVariable @Positive Integer idEntidad,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @AuthenticationPrincipal UserPrincipal principal) {
        return history.getHistory(tipoEntidad, idEntidad, desde, hasta, principal);
    }
}
