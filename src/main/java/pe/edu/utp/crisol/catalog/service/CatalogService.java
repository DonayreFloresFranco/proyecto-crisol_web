package pe.edu.utp.crisol.catalog.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.utp.crisol.acceso.domain.RoleName;
import pe.edu.utp.crisol.acceso.security.UserPrincipal;
import pe.edu.utp.crisol.acceso.service.DuplicateResourceException;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.catalog.web.dto.ProductRequest;
import pe.edu.utp.crisol.catalog.web.dto.ProductResponse;

import java.util.List;

@Service
public class CatalogService {

    private final ProductRepository products;

    public CatalogService(ProductRepository products) {
        this.products = products;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ASESOR')")
    public List<ProductResponse> list(String query) {
        List<Product> result;
        if (query == null || query.isBlank()) {
            result = products.findAllByOrderByTitleAsc();
        } else {
            String value = query.trim();
            result = products.findByCodeContainingIgnoreCaseOrTitleContainingIgnoreCaseOrderByTitleAsc(value, value);
        }
        return result.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('CLIENTE')")
    public List<ProductResponse> listAvailableForCustomer(String query, UserPrincipal principal) {
        if (principal == null || principal.idCliente() == null) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "La sesión no tiene una empresa cliente asociada.");
        }
        String value = query == null ? "" : query.trim();
        List<Product> result = value.isEmpty()
                ? products.findAllByAvailableTrueOrderByTitleAsc()
                : products.searchAvailableByCodeOrTitle(value);
        return result.stream().map(ProductResponse::from).toList();
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public ProductResponse create(ProductRequest request) {
        String code = request.codigo().trim();
        if (products.existsByCode(code)) {
            throw duplicateCode();
        }
        Product product = new Product(code, request.titulo(), request.descripcion(), request.categoria(),
                request.precioReferencial(), request.disponible());
        return ProductResponse.from(save(product));
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public ProductResponse update(Integer id, ProductRequest request) {
        Product product = products.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el producto solicitado."));
        String code = request.codigo().trim();
        if (products.existsByCodeAndIdNot(code, id)) {
            throw duplicateCode();
        }
        product.updateDetails(code, request.titulo(), request.descripcion(), request.categoria(),
                request.precioReferencial());
        product.setAvailable(request.disponible());
        return ProductResponse.from(save(product));
    }

    @Transactional
    @PreAuthorize("hasRole('ASESOR')")
    public ProductResponse setAvailability(Integer id, boolean available) {
        Product product = products.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el producto solicitado."));
        product.setAvailable(available);
        return ProductResponse.from(save(product));
    }

    private Product save(Product product) {
        try {
            return products.saveAndFlush(product);
        } catch (DataIntegrityViolationException exception) {
            throw duplicateCode();
        }
    }

    private DuplicateResourceException duplicateCode() {
        return new DuplicateResourceException("Ya existe un producto con ese código.");
    }
}
