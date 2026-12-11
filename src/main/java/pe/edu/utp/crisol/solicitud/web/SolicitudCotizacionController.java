package pe.edu.utp.crisol.solicitud.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.solicitud.service.SolicitudCotizacionService;
import pe.edu.utp.crisol.solicitud.web.dto.CreateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.EvaluateRequestInput;
import pe.edu.utp.crisol.solicitud.web.dto.ObservationInput;
import pe.edu.utp.crisol.solicitud.web.dto.RequestDetailResponse;
import pe.edu.utp.crisol.solicitud.web.dto.RequestQueueItemResponse;
import pe.edu.utp.crisol.solicitud.web.dto.RequestTrackingResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/requests")
public class SolicitudCotizacionController {

    private final SolicitudCotizacionService requests;

    public SolicitudCotizacionController(SolicitudCotizacionService requests) {
        this.requests = requests;
    }

    @PostMapping
    @PreAuthorize("hasRole('CLIENTE')")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestDetailResponse register(@Valid @RequestBody CreateRequestInput input,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return requests.register(input, principal);
    }

    @GetMapping
    @PreAuthorize("hasRole('ASESOR')")
    public List<RequestQueueItemResponse> listPending(@AuthenticationPrincipal UserPrincipal principal) {
        return requests.listPending(principal);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<RequestDetailResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return requests.listMine(principal);
    }

    @GetMapping("/mine/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public RequestDetailResponse mineDetail(@PathVariable Integer id,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return requests.getMine(id, principal);
    }

    @GetMapping("/mine/{id}/tracking")
    @PreAuthorize("hasRole('CLIENTE')")
    public RequestTrackingResponse tracking(@PathVariable Integer id,
                                            @AuthenticationPrincipal UserPrincipal principal) {
        return requests.getTracking(id, principal);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse detail(@PathVariable Integer id,
                                        @AuthenticationPrincipal UserPrincipal principal) {
        return requests.getForEvaluation(id, principal);
    }

    @PostMapping("/{id}/start-evaluation")
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse startEvaluation(@PathVariable Integer id,
                                                 @AuthenticationPrincipal UserPrincipal principal) {
        return requests.startEvaluation(id, principal);
    }

    @PostMapping("/{id}/evaluate")
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse evaluate(@PathVariable Integer id,
                                          @Valid @RequestBody EvaluateRequestInput input,
                                          @AuthenticationPrincipal UserPrincipal principal) {
        return requests.evaluate(id, input, principal);
    }

    @PostMapping("/{id}/observations")
    @PreAuthorize("hasRole('ASESOR')")
    public RequestDetailResponse addObservation(@PathVariable Integer id,
                                                @Valid @RequestBody ObservationInput input,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        return requests.addObservation(id, input.observacion(), principal);
    }
}
