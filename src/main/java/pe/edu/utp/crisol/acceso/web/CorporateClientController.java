package pe.edu.utp.crisol.acceso.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.service.CorporateClientService;
import pe.edu.utp.crisol.acceso.web.dto.CorporateClientRequest;
import pe.edu.utp.crisol.acceso.web.dto.CorporateClientResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/clients")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class CorporateClientController {

    private final CorporateClientService service;

    public CorporateClientController(CorporateClientService service) {
        this.service = service;
    }

    @GetMapping
    public List<CorporateClientResponse> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CorporateClientResponse create(@Valid @RequestBody CorporateClientRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public CorporateClientResponse update(@PathVariable Integer id,
                                          @Valid @RequestBody CorporateClientRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/deactivate")
    public CorporateClientResponse deactivate(@PathVariable Integer id) {
        return service.deactivate(id);
    }
}
