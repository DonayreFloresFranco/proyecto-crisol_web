package pe.edu.utp.crisol.catalog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.edu.utp.crisol.acceso.service.DuplicateResourceException;
import pe.edu.utp.crisol.acceso.service.ResourceNotFoundException;
import pe.edu.utp.crisol.catalog.domain.Product;
import pe.edu.utp.crisol.catalog.repository.ProductRepository;
import pe.edu.utp.crisol.catalog.web.dto.ProductRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CatalogServiceTest {

    private final ProductRepository products = mock(ProductRepository.class);
    private final CatalogService service = new CatalogService(products);

    @BeforeEach
    void resetRepository() {
        reset(products);
    }

    @Test
    void createsProductWithBooleanAvailabilityAndPositiveReferencePrice() {
        when(products.existsByCode("CR-101")).thenReturn(false);
        when(products.saveAndFlush(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var saved = service.create(request(" CR-101 ", "Libro de prueba", true));

        assertThat(saved.codigo()).isEqualTo("CR-101");
        assertThat(saved.disponible()).isTrue();
        assertThat(saved.precioReferencial()).isEqualByComparingTo("12.50");
    }

    @Test
    void rejectsDuplicateProductCode() {
        when(products.existsByCode("CR-101")).thenReturn(true);

        assertThatThrownBy(() -> service.create(request("CR-101", "Libro", true)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(products, never()).saveAndFlush(any(Product.class));
    }

    @Test
    void searchesCodeOrTitleWithoutAddingOtherFilters() {
        when(products.findByCodeContainingIgnoreCaseOrTitleContainingIgnoreCaseOrderByTitleAsc("Harry", "Harry"))
                .thenReturn(List.of(new Product("LIB-1", "Harry Potter", null, "Novela",
                        new BigDecimal("20.00"), true)));

        var result = service.list(" Harry ");

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().titulo()).isEqualTo("Harry Potter");
    }

    @Test
    void updatesProductAndAvailabilitySeparately() {
        Product product = new Product("CR-101", "Libro", null, "Novela", new BigDecimal("10.00"), true);
        when(products.findById(3)).thenReturn(Optional.of(product));
        when(products.existsByCodeAndIdNot("CR-102", 3)).thenReturn(false);
        when(products.saveAndFlush(product)).thenReturn(product);

        var updated = service.update(3, request("CR-102", "Libro revisado", true));
        var unavailable = service.setAvailability(3, false);

        assertThat(updated.codigo()).isEqualTo("CR-102");
        assertThat(updated.disponible()).isTrue();
        assertThat(unavailable.disponible()).isFalse();
    }

    @Test
    void returnsNotFoundForUnknownProduct() {
        when(products.findById(404)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setAvailability(404, false))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private ProductRequest request(String code, String title, boolean available) {
        return new ProductRequest(code, title, "Descripción", "Categoría", new BigDecimal("12.50"), available);
    }

}
