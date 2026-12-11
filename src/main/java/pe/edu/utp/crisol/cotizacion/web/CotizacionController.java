package pe.edu.utp.crisol.cotizacion.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.cotizacion.service.CotizacionService;
import pe.edu.utp.crisol.cotizacion.web.dto.CotizacionNoViableInput;
import pe.edu.utp.crisol.cotizacion.web.dto.CreateQuoteInput;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteResponse;
import pe.edu.utp.crisol.cotizacion.web.dto.QuoteSummaryResponse;
import pe.edu.utp.crisol.cotizacion.web.dto.RespondQuoteInput;
import pe.edu.utp.crisol.cotizacion.web.dto.UpdateQuoteInput;
import pe.edu.utp.crisol.solicitud.web.dto.RequestQueueItemResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/quotes")
public class CotizacionController {

    private final CotizacionService quotes;

    public CotizacionController(CotizacionService quotes) {
        this.quotes = quotes;
    }

    @GetMapping("/requests/evaluated")
    @PreAuthorize("hasRole('ASESOR')")
    public List<RequestQueueItemResponse> evaluatedRequests(@AuthenticationPrincipal UserPrincipal principal) {
        return quotes.listEvaluatedRequests(principal);
    }

    @PostMapping
    @PreAuthorize("hasRole('ASESOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteResponse create(@Valid @RequestBody CreateQuoteInput input,
                                @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.createDraft(input.idSolicitud(), input, principal);
    }

    @GetMapping
    @PreAuthorize("hasRole('ASESOR')")
    public List<QuoteSummaryResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return quotes.listAdvisorQuotes(principal);
    }

    @GetMapping("/change-requests")
    @PreAuthorize("hasRole('ASESOR')")
    public List<QuoteSummaryResponse> changeRequests(@AuthenticationPrincipal UserPrincipal principal) {
        return quotes.listChangeRequests(principal);
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('CLIENTE')")
    public List<QuoteSummaryResponse> mine(@AuthenticationPrincipal UserPrincipal principal) {
        return quotes.listMine(principal);
    }

    @GetMapping("/mine/{id}")
    @PreAuthorize("hasRole('CLIENTE')")
    public QuoteResponse mineDetail(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.getMine(id, principal);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse detail(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.getForAdvisor(id, principal);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse update(@PathVariable Integer id, @Valid @RequestBody UpdateQuoteInput input,
                                @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.updateDraft(id, input, principal);
    }

    @PostMapping("/{id}/send")
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse send(@PathVariable Integer id, @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.send(id, principal);
    }

    @PostMapping("/{id}/versions")
    @PreAuthorize("hasRole('ASESOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteResponse newVersion(@PathVariable Integer id, @Valid @RequestBody CreateQuoteInput input,
                                    @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.createNewVersion(id, input, principal);
    }

    @PostMapping("/{id}/reject-changes")
    @PreAuthorize("hasRole('ASESOR')")
    public QuoteResponse rejectChanges(@PathVariable Integer id,
                                       @Valid @RequestBody CotizacionNoViableInput input,
                                       @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.rejectChangesAsNotViable(id, input, principal);
    }

    @PostMapping("/{id}/respond")
    @PreAuthorize("hasRole('CLIENTE')")
    public QuoteResponse respond(@PathVariable Integer id, @Valid @RequestBody RespondQuoteInput input,
                                 @AuthenticationPrincipal UserPrincipal principal) {
        return quotes.respond(id, input, principal);
    }
}
