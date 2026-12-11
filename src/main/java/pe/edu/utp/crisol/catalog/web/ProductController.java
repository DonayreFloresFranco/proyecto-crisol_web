package pe.edu.utp.crisol.catalog.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.catalog.service.CatalogService;
import pe.edu.utp.crisol.catalog.web.dto.AvailabilityRequest;
import pe.edu.utp.crisol.catalog.web.dto.ProductRequest;
import pe.edu.utp.crisol.catalog.web.dto.ProductResponse;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog/products")
public class ProductController {

    private final CatalogService catalog;

    public ProductController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ASESOR', 'CLIENTE')")
    public List<ProductResponse> list(@RequestParam(required = false) String q,
                                      @AuthenticationPrincipal UserPrincipal principal) {
        if (principal.rol() == RoleName.CLIENTE) {
            return catalog.listAvailableForCustomer(q, principal);
        }
        return catalog.list(q);
    }

    @PostMapping
    @PreAuthorize("hasRole('ASESOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return catalog.create(request);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ASESOR')")
    public ProductResponse update(@PathVariable Integer id, @Valid @RequestBody ProductRequest request) {
        return catalog.update(id, request);
    }

    @PatchMapping("/{id}/availability")
    @PreAuthorize("hasRole('ASESOR')")
    public ProductResponse setAvailability(@PathVariable Integer id,
                                          @Valid @RequestBody AvailabilityRequest request) {
        return catalog.setAvailability(id, request.disponible());
    }
}
